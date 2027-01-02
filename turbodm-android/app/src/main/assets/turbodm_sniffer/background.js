(function () {
  "use strict";

  const NATIVE_APP = "turbodm";
  const MIN_DIRECT_BYTES = 200 * 1024; // Skip tiny preview blips / ad pixels
  const MIN_TS_STANDALONE_BYTES = 5 * 1024 * 1024; // Skip HLS .ts segments unless huge standalone video
  const MAX_HEADER_CACHE = 200;
  const MAX_SENT_CACHE = 250;
  const DEDUPE_MS = 4500;
  const MAX_MESSAGES_PER_SEC = 6;
  let windowStartMs = 0;
  let windowCount = 0;

  const IGNORED_EXTENSIONS = new Set([
    "js", "mjs", "css", "html", "htm", "php", "asp", "aspx", "jsp",
    "png", "jpg", "jpeg", "gif", "webp", "svg", "ico", "bmp", "avif",
    "woff", "woff2", "ttf", "otf", "eot", "map", "vtt", "srt", "ass", "json", "xml",
    "m4s", "cmfv", "cmfa"
  ]);

  const VIDEO_EXTENSIONS = new Set([
    "mp4", "webm", "mkv", "mov", "m4v", "avi", "flv", "3gp"
  ]);

  const STREAM_EXTENSIONS = new Set(["m3u8", "mpd"]);

  const requestHeadersById = new Map();
  const recentSentByUrl = new Map();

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

  function getHeader(headers, name) {
    if (!headers || !headers.length) return "";
    const target = name.toLowerCase();
    for (let i = 0; i < headers.length; i += 1) {
      const h = headers[i];
      if (h && h.name && h.name.toLowerCase() === target) {
        return typeof h.value === "string" ? h.value : "";
      }
    }
    return "";
  }

  function isHttpUrl(url) {
    if (!url || typeof url !== "string") return false;
    return url.startsWith("http://") || url.startsWith("https://");
  }

  function parseExtension(url) {
    try {
      const parsed = new URL(url);
      const segments = parsed.pathname.split("/").filter(Boolean);
      const last = (segments[segments.length - 1] || "").toLowerCase();
      const dot = last.lastIndexOf(".");
      return dot >= 0 ? last.slice(dot + 1) : "";
    } catch (_) {
      return "";
    }
  }

  function parseContentRangeTotal(contentRange) {
    if (!contentRange) return -1;
    // Example: "bytes 0-1048575/48123456"
    const match = /\/(\d+)\s*$/.exec(contentRange.trim());
    if (!match) return -1;
    const value = Number(match[1]);
    return Number.isFinite(value) && value > 0 ? value : -1;
  }

  function parseContentDispositionFilename(disposition) {
    if (!disposition) return "";
    const utfMatch = /filename\*\s*=\s*UTF-8''([^;]+)/i.exec(disposition);
    if (utfMatch && utfMatch[1]) {
      try {
        return decodeURIComponent(utfMatch[1].trim().replace(/^["']|["']$/g, ""));
      } catch (_) {
        return utfMatch[1].trim().replace(/^["']|["']$/g, "");
      }
    }
    const basicMatch = /filename\s*=\s*("?)([^";]+)\1/i.exec(disposition);
    return basicMatch && basicMatch[2] ? basicMatch[2].trim() : "";
  }

  function stripQueryKeyForDedupe(url) {
    return url.split("#")[0];
  }

  async function readCookiesForUrl(url, storeId) {
    try {
      const query = storeId ? { url, storeId } : { url };
      const cookies = await browser.cookies.getAll(query);
      if (!cookies || !cookies.length) return "";
      return cookies.map((c) => `${c.name}=${c.value}`).join("; ");
    } catch (_) {
      if (storeId) {
        try {
          const fallback = await browser.cookies.getAll({ url });
          if (fallback && fallback.length) {
            return fallback.map((c) => `${c.name}=${c.value}`).join("; ");
          }
        } catch (__) {
          // Ignore cookie access failures gracefully
        }
      }
      return "";
    }
  }

  function allowRate() {
    const now = Date.now();
    if (now - windowStartMs >= 1000) {
      windowStartMs = now;
      windowCount = 0;
    }
    if (windowCount >= MAX_MESSAGES_PER_SEC) return false;
    windowCount += 1;
    return true;
  }

  function shouldSkipByThrottle(url, sizeBytes) {
    const key = stripQueryKeyForDedupe(url);
    const now = Date.now();
    const prev = recentSentByUrl.get(key);
    if (prev && now - prev.at < DEDUPE_MS && sizeBytes <= prev.sizeBytes) {
      return true;
    }
    if (!allowRate()) return true;
    recentSentByUrl.set(key, { at: now, sizeBytes });
    pruneMap(recentSentByUrl, MAX_SENT_CACHE);
    return false;
  }

  function sendDirectNative(payload) {
    try {
      browser.runtime.sendNativeMessage(NATIVE_APP, payload).catch(() => {});
    } catch (_) {
      // Ignore if native listener not ready yet
    }
  }

  browser.webRequest.onBeforeSendHeaders.addListener(
    (details) => {
      if (!isHttpUrl(details.url)) return;
      const ext = parseExtension(details.url);
      if (ext && IGNORED_EXTENSIONS.has(ext)) return;
      const referer = getHeader(details.requestHeaders, "referer");
      const userAgent = getHeader(details.requestHeaders, "user-agent");
      requestHeadersById.set(details.requestId, { referer, userAgent });
      pruneMap(requestHeadersById, MAX_HEADER_CACHE);
    },
    { urls: ["<all_urls>"], types: ["media", "xmlhttprequest", "object"] },
    ["requestHeaders"]
  );

  browser.webRequest.onHeadersReceived.addListener(
    (details) => {
      const url = details.url;
      if (!isHttpUrl(url)) return;
      if (details.statusCode && details.statusCode >= 400) return;

      const lowerUrl = url.toLowerCase();
      const ext = parseExtension(url);
      if (ext && IGNORED_EXTENSIONS.has(ext)) return;

      const rawMime = getHeader(details.responseHeaders, "content-type");
      const mimeType = rawMime.split(";")[0].trim().toLowerCase();
      const contentRange = getHeader(details.responseHeaders, "content-range");
      const contentLengthHeader = getHeader(details.responseHeaders, "content-length");
      const disposition = getHeader(details.responseHeaders, "content-disposition");

      let sizeBytes = parseContentRangeTotal(contentRange);
      if (sizeBytes <= 0 && contentLengthHeader) {
        const parsedLen = Number(contentLengthHeader.trim());
        if (Number.isFinite(parsedLen) && parsedLen > 0) {
          sizeBytes = parsedLen;
        }
      }

      const isHls =
        ext === "m3u8" ||
        lowerUrl.includes(".m3u8?") ||
        mimeType === "application/vnd.apple.mpegurl" ||
        mimeType === "application/x-mpegurl" ||
        mimeType === "audio/mpegurl";

      const isDash =
        ext === "mpd" ||
        lowerUrl.includes(".mpd?") ||
        mimeType === "application/dash+xml";

      const isStreamPlaylist = isHls || isDash;

      // Ignore DASH/HLS tiny transport segments
      if (
        !isStreamPlaylist &&
        (ext === "m4s" ||
          ext === "cmfv" ||
          ext === "cmfa" ||
          ((ext === "ts" || mimeType === "video/mp2t") &&
            (sizeBytes <= 0 || sizeBytes < MIN_TS_STANDALONE_BYTES)))
      ) {
        return;
      }

      const isDirectVideo =
        !isStreamPlaylist &&
        (mimeType.startsWith("video/") ||
          VIDEO_EXTENSIONS.has(ext) ||
          lowerUrl.includes("mime=video%2f") ||
          lowerUrl.includes("mime=video/"));

      if (!isStreamPlaylist && !isDirectVideo) return;

      // Drop tiny non-playlist responses (beacons, tiny GIF-like MP4 loops, ad bumpers)
      if (!isStreamPlaylist && sizeBytes > 0 && sizeBytes < MIN_DIRECT_BYTES) return;

      // Skip HTML masquerading with a video extension
      if (!isStreamPlaylist && (mimeType === "text/html" || mimeType === "application/xhtml+xml")) {
        return;
      }

      if (shouldSkipByThrottle(url, sizeBytes)) return;

      const reqMeta = requestHeadersById.get(details.requestId) || {};
      const referer = reqMeta.referer || details.documentUrl || details.originUrl || "";
      const userAgent = reqMeta.userAgent || navigator.userAgent || "";
      const pageUrl = details.documentUrl || details.originUrl || referer || "";
      const fileName = parseContentDispositionFilename(disposition);

      readCookiesForUrl(url, details.cookieStoreId).then((cookies) => {
        const payload = {
          type: "media",
          source: "network",
          url,
          mimeType: mimeType || "",
          sizeBytes: sizeBytes > 0 ? sizeBytes : -1,
          width: 0,
          height: 0,
          durationSec: 0,
          referer,
          userAgent,
          cookies,
          pageUrl,
          title: "",
          isStreamPlaylist,
          fileName
        };

        // Route via content.js inside the exact tab so GeckoView sets sender.session reliably.
        if (typeof details.tabId === "number" && details.tabId >= 0) {
          browser.tabs.sendMessage(details.tabId, payload).catch(() => {
            sendDirectNative(payload);
          });
        } else {
          sendDirectNative(payload);
        }
      });
    },
    { urls: ["<all_urls>"], types: ["media", "xmlhttprequest", "other", "object"] },
    ["responseHeaders"]
  );

  function cleanupRequest(details) {
    if (details && details.requestId) {
      requestHeadersById.delete(details.requestId);
    }
  }

  browser.webRequest.onCompleted.addListener(cleanupRequest, { urls: ["<all_urls>"] });
  browser.webRequest.onErrorOccurred.addListener(cleanupRequest, { urls: ["<all_urls>"] });

  browser.runtime.onMessage.addListener((message, sender) => {
    if (!message || message.type !== "enrich_dom_media" || !isHttpUrl(message.url)) {
      return undefined;
    }
    const storeId = sender && sender.tab ? sender.tab.cookieStoreId : undefined;
    return readCookiesForUrl(message.url, storeId).then((cookies) => ({
      cookies,
      userAgent: navigator.userAgent || ""
    }));
  });
})();
