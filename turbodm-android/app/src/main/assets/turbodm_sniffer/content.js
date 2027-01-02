(function () {
  "use strict";

  const NATIVE_APP = "turbodm";
  const DEDUPE_MS = 3000;
  const domMetaByUrl = new Map();
  const lastSentByUrl = new Map();
  let scanTimer = null;

  function isHttpUrl(url) {
    if (!url || typeof url !== "string") return false;
    return url.startsWith("http://") || url.startsWith("https://");
  }

  function cleanTitle(video) {
    const raw =
      (video && (video.getAttribute("aria-label") || video.getAttribute("title"))) ||
      document.title ||
      "";
    return raw.trim().slice(0, 140);
  }

  function isJunkVideo(video) {
    if (!video) return true;
    const w = video.videoWidth || 0;
    const h = video.videoHeight || 0;
    if (w > 0 && h > 0 && w < 120 && h < 120) return true;
    const duration = video.duration;
    if (Number.isFinite(duration) && duration > 0 && duration < 3 && video.muted && video.loop) {
      return true;
    }
    return false;
  }

  function extractVideoMeta(video) {
    const width = Number.isFinite(video.videoWidth) && video.videoWidth > 0 ? video.videoWidth : 0;
    const height = Number.isFinite(video.videoHeight) && video.videoHeight > 0 ? video.videoHeight : 0;
    const durationSec =
      Number.isFinite(video.duration) && video.duration > 0 && video.duration < 86400
        ? Math.round(video.duration)
        : 0;
    return {
      width,
      height,
      durationSec,
      title: cleanTitle(video)
    };
  }

  function collectUrlsFromVideo(video) {
    const found = [];
    const pushUrl = (url, mime) => {
      if (!isHttpUrl(url)) return;
      found.push({ url, mime: (mime || "").toLowerCase() });
    };
    if (video.currentSrc) pushUrl(video.currentSrc, "");
    if (video.src) pushUrl(video.src, "");
    const sources = video.querySelectorAll("source");
    for (let i = 0; i < sources.length; i += 1) {
      const s = sources[i];
      pushUrl(s.src || s.getAttribute("src") || "", s.type || s.getAttribute("type") || "");
    }
    return found;
  }

  function getActiveBlobVideoMeta() {
    const videos = document.querySelectorAll("video");
    let best = null;
    for (let i = 0; i < videos.length; i += 1) {
      const v = videos[i];
      if (isJunkVideo(v)) continue;
      const src = v.currentSrc || v.src || "";
      if (!src || src.startsWith("blob:") || src.startsWith("mediasource:")) {
        const meta = extractVideoMeta(v);
        if (!best || meta.height > best.height || meta.durationSec > best.durationSec) {
          best = meta;
        }
      }
    }
    return best;
  }

  function sendNative(payload) {
    try {
      browser.runtime.sendNativeMessage(NATIVE_APP, payload).catch(() => {});
    } catch (_) {
      // Ignore if native delegate isn't attached yet
    }
  }

  function reportDomCandidate(url, mime, meta) {
    const now = Date.now();
    const key = url.split("#")[0];
    const prev = lastSentByUrl.get(key);
    const metaScore = (meta.height || 0) * 10 + (meta.durationSec || 0);
    if (prev && now - prev.at < DEDUPE_MS && metaScore <= prev.score) {
      return;
    }
    lastSentByUrl.set(key, { at: now, score: metaScore });

    const lower = url.toLowerCase();
    const isStreamPlaylist =
      lower.includes(".m3u8") ||
      lower.includes(".mpd") ||
      mime.includes("mpegurl") ||
      mime.includes("dash+xml");

    const buildPayload = (cookies, userAgent) => ({
      type: "media",
      source: "dom",
      url,
      mimeType: mime || "",
      sizeBytes: -1,
      width: meta.width || 0,
      height: meta.height || 0,
      durationSec: meta.durationSec || 0,
      referer: window.location.href || "",
      userAgent: userAgent || navigator.userAgent || "",
      cookies: cookies || "",
      pageUrl: window.location.href || "",
      title: meta.title || document.title || "",
      isStreamPlaylist,
      fileName: ""
    });

    browser.runtime
      .sendMessage({ type: "enrich_dom_media", url })
      .then((info) => {
        sendNative(buildPayload(info && info.cookies, info && info.userAgent));
      })
      .catch(() => {
        sendNative(buildPayload("", navigator.userAgent || ""));
      });
  }

  function pruneMap(map, maxSize) {
    if (map.size <= maxSize) return;
    const drop = map.size - Math.floor(maxSize * 0.75);
    let count = 0;
    for (const key of map.keys()) {
      map.delete(key);
      count += 1;
      if (count >= drop) break;
    }
  }

  function scanVideos() {
    const videos = document.querySelectorAll("video");
    for (let i = 0; i < videos.length; i += 1) {
      const video = videos[i];
      if (isJunkVideo(video)) continue;
      const meta = extractVideoMeta(video);
      const urls = collectUrlsFromVideo(video);
      for (let j = 0; j < urls.length; j += 1) {
        const item = urls[j];
        domMetaByUrl.set(item.url.split("#")[0], meta);
        pruneMap(domMetaByUrl, 120);
        reportDomCandidate(item.url, item.mime, meta);
      }
    }
    pruneMap(lastSentByUrl, 120);
  }

  function scheduleScan() {
    if (scanTimer) clearTimeout(scanTimer);
    scanTimer = setTimeout(() => {
      scanTimer = null;
      scanVideos();
    }, 600);
  }

  // Forward network-captured media from background.js through content.js so GeckoView
  // always attaches sender.session directly to this exact tab.
  browser.runtime.onMessage.addListener((message) => {
    if (!message || message.type !== "media" || !isHttpUrl(message.url)) return undefined;
    const key = message.url.split("#")[0];
    const domMeta = domMetaByUrl.get(key) || (message.isStreamPlaylist ? getActiveBlobVideoMeta() : null);

    const enriched = {
      type: "media",
      source: message.source || "network",
      url: message.url,
      mimeType: message.mimeType || "",
      sizeBytes: typeof message.sizeBytes === "number" ? message.sizeBytes : -1,
      width: message.width || (domMeta ? domMeta.width : 0) || 0,
      height: message.height || (domMeta ? domMeta.height : 0) || 0,
      durationSec: message.durationSec || (domMeta ? domMeta.durationSec : 0) || 0,
      referer: message.referer || window.location.href || "",
      userAgent: message.userAgent || navigator.userAgent || "",
      cookies: message.cookies || "",
      pageUrl: message.pageUrl || window.location.href || "",
      title: message.title || (domMeta ? domMeta.title : "") || document.title || "",
      isStreamPlaylist: Boolean(message.isStreamPlaylist),
      fileName: message.fileName || ""
    };
    sendNative(enriched);
    return undefined;
  });

  // Listen to playback lifecycle events so lazy-loaded videos get caught the moment Play is tapped.
  const mediaEvents = ["play", "playing", "loadedmetadata", "loadeddata", "canplay", "resize"];
  for (let i = 0; i < mediaEvents.length; i += 1) {
    document.addEventListener(
      mediaEvents[i],
      (evt) => {
        const target = evt && evt.target;
        if (target && target.tagName === "VIDEO") {
          scheduleScan();
        }
      },
      true
    );
  }

  // Watch dynamic SPAs that inject <video> elements after initial load.
  try {
    const observer = new MutationObserver((mutations) => {
      for (let i = 0; i < mutations.length; i += 1) {
        const added = mutations[i].addedNodes;
        for (let j = 0; j < added.length; j += 1) {
          const node = added[j];
          if (node && node.nodeType === 1) {
            if (node.tagName === "VIDEO" || node.tagName === "SOURCE") {
              scheduleScan();
              return;
            }
            if (node.querySelector && node.querySelector("video")) {
              scheduleScan();
              return;
            }
          }
        }
      }
    });
    if (document.documentElement) {
      observer.observe(document.documentElement, { childList: true, subtree: true });
    }
  } catch (_) {
    // Ignore mutation observer edge cases
  }

  scheduleScan();
})();
