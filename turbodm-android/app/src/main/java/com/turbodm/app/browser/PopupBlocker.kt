package com.turbodm.app.browser

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

object PopupBlocker {

    // Main-frame popup/popunder/malvertising domains blocked even on direct navigation
    private val mainFrameBlockedHosts = setOf(
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "exoclick.com",
        "exosrv.com",
        "juicyads.com",
        "trafficjunky.com",
        "trafficjunky.net",
        "clickadu.com",
        "hilltopads.com",
        "monetag.com",
        "onclickalgo.com",
        "onclickmega.com",
        "onclickmax.com",
        "onclickperformance.com",
        "onclkds.com",
        "onclicksuper.com",
        "acint.net",
        "bet365affiliates.com",
        "ad-maven.com",
        "admaven.com",
        "linkvertise.net",
        "popmyads.com",
        "popunder.net",
        "popundertotal.com",
        "syndication.exoclick.com",
        "syndication.realsrv.com",
        "realsrv.com",
        "magsrv.com",
        "a-ads.com",
        "a.ads",
        "revenuehits.com",
        "ero-advertising.com",
        "eroadvertising.com",
        "bidvertiser.com",
        "trafficfactory.biz",
        "plugrush.com",
        "yadro.ru",
        "doublepimp.com",
        "highperformanceformat.com",
        "effectivegatecpm.com",
        "topcreativeformat.com",
        "highcpmrevenuegate.com",
        "profitableratecpm.com",
        "bauction.com",
        "pushame.com",
        "pushance.com",
        "pushno.com",
        "notifpush.com",
        "deloplen.com",
        "dolohen.com",
        "alwingulla.com",
        "go.oclasrv.com",
        "oclasrv.com",
        "pemsrv.com",
        "s.optnx.com",
        "tzegilo.com",
        "uod2quk646.com",
        "wistful-growth.com",
        "glizauvo.net",
        "stoampaliy.net",
        "vix1.com",
        "coinhive.com",
        "coin-hive.com",
        "cryptoloot.pro",
        "crypto-loot.com",
        "jsecoin.com",
        "minero.cc"
    )

    // Subresource ad networks, programmatic bidders, and invasive trackers
    private val blockedAdAndTrackerHosts = mainFrameBlockedHosts + setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "securepubads.g.doubleclick.net",
        "tpc.googlesyndication.com",
        "googletagservices.com",
        "googletagmanager.com",
        "google-analytics.com",
        "analytics.google.com",
        "region1.google-analytics.com",
        "ssl.google-analytics.com",
        "fundingchoicesmessages.google.com",
        "outbrain.com",
        "taboola.com",
        "mgid.com",
        "revcontent.com",
        "zedo.com",
        "adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "criteo.com",
        "criteo.net",
        "openx.net",
        "pushwoosh.com",
        "onesignal.com",
        "scorecardresearch.com",
        "quantserve.com",
        "quantcount.com",
        "moatads.com",
        "adsafeprotected.com",
        "doubleverify.com",
        "amazon-adsystem.com",
        "aax.amazon-adsystem.com",
        "media.net",
        "contextual.media.net",
        "adroll.com",
        "smartadserver.com",
        "casalemedia.com",
        "indexww.com",
        "3lift.com",
        "sharethrough.com",
        "yieldmo.com",
        "sovrn.com",
        "lijit.com",
        "triplelift.com",
        "appnexus.com",
        "advertising.com",
        "adform.net",
        "adcolony.com",
        "applovin.com",
        "chartboost.com",
        "vungle.com",
        "unityads.unity3d.com",
        "inmobi.com",
        "mopub.com",
        "ironsrc.com",
        "supersonicads.com",
        "tapjoy.com",
        "fyber.com",
        "smaato.net",
        "startappservice.com",
        "leadbolt.net",
        "flurry.com",
        "adjust.com",
        "appsflyer.com",
        "branch.io",
        "kochava.com",
        "mixpanel.com",
        "amplitude.com",
        "segment.io",
        "segment.com",
        "hotjar.com",
        "fullstory.com",
        "clarity.ms",
        "mouseflow.com",
        "crazyegg.com",
        "luckyorange.com",
        "inspectlet.com",
        "newrelic.com",
        "nr-data.net",
        "bugsnag.com",
        "statcounter.com",
        "histats.com",
        "clicky.com",
        "getclicky.com",
        "matomo.org",
        "piwik.pro",
        "connect.facebook.net",
        "pixel.facebook.com",
        "an.facebook.com",
        "analytics.tiktok.com",
        "ads-api.tiktok.com",
        "ads.tiktok.com",
        "ads-twitter.com",
        "analytics.twitter.com",
        "ads.linkedin.com",
        "snap.licdn.com",
        "px.ads.linkedin.com",
        "bat.bing.com",
        "ads.yahoo.com",
        "gemini.yahoo.com",
        "analytics.yahoo.com",
        "advertising.apple.com",
        "metrics.icloud.com",
        "ads.pinterest.com",
        "ct.pinterest.com",
        "tr.snapchat.com",
        "sc-static.net",
        "teads.tv",
        "connatix.com",
        "spotxchange.com",
        "springserve.com",
        "jwpltx.com",
        "imasdk.googleapis.com",
        "bidswitch.net",
        "turn.com",
        "mathtag.com",
        "bluekai.com",
        "demdex.net",
        "krxd.net",
        "rlcdn.com",
        "tapad.com",
        "agkn.com",
        "exelator.com",
        "eyeota.net",
        "crwdcntrl.net",
        "lotame.com",
        "addthis.com",
        "sharethis.com",
        "buysellads.com",
        "carbonads.net",
        "carbonads.com",
        "ethicalads.io",
        "adtechus.com",
        "adblade.com",
        "adcash.com",
        "adnium.com",
        "adxpansion.com",
        "chaturbate.com",
        "traffichaus.com",
        "juicyads.net",
        "trafficstars.com",
        "adspyglass.com",
        "tsyndicate.com",
        "syndication.traffichaus.com",
        "exdynsrv.com",
        "a.magsrv.com",
        "a.pemsrv.com",
        "a.realsrv.com",
        "mc.yandex.ru",
        "an.yandex.ru",
        "metrika.yandex.ru",
        "ad.mail.ru",
        "top-fwz1.mail.ru",
        "cpro.baidu.com",
        "pos.baidu.com",
        "hm.baidu.com"
    )

    private val mainFrameRedirectKeywords = listOf(
        "/popunder",
        "/pop_under",
        "/clickunder",
        "/adclick",
        "/redirect/ad",
        "/ad/redirect",
        "zoneid=",
        "popunder=",
        "clickunder="
    )

    private val subresourceAdPathPatterns = listOf(
        "/pagead/",
        "/adserver/",
        "/adsbygoogle",
        "/prebid",
        "/ima3.js",
        "/gpt.js",
        "/pubads",
        "/fbevents.js",
        "/gtm.js",
        "/analytics.js",
        "/popunder",
        "/pop_under",
        "/clickunder",
        "/adclick",
        "/bannerad",
        "/nativead",
        "/interstitial",
        "/adframe",
        "/adunit",
        "/ads/track",
        "/tracking/pixel",
        "zoneid=",
        "popunder=",
        "ad_slot=",
        "adclient="
    )

    private val externalAppSchemes = setOf(
        "intent",
        "market",
        "tg",
        "telegram",
        "whatsapp",
        "fb",
        "fb-messenger",
        "instagram",
        "twitter",
        "x",
        "snapchat",
        "tiktok",
        "snssdk1233",
        "mailto",
        "tel",
        "sms",
        "smsto",
        "mms",
        "geo",
        "upi",
        "paytm",
        "phonepe",
        "gpay",
        "discord",
        "youtube",
        "vnd.youtube",
        "itms",
        "itms-apps",
        "spotify",
        "reddit",
        "pinterest",
        "linkedin",
        "slack",
        "zoomus",
        "sgnl",
        "viber",
        "line"
    )

    // 1x1 transparent PNG bytes so blocked image beacons don't render broken image icons
    private val transparentPng1x1 = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(),
        0x89.toByte(), 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
        0x54, 0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00,
        0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, 0xB4.toByte(), 0x00,
        0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(),
        0x42, 0x60, 0x82.toByte()
    )

    private fun hostMatches(host: String, domainSet: Set<String>): Boolean {
        if (host in domainSet) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex + 1 < host.length) {
            val parent = host.substring(dotIndex + 1)
            if (parent in domainSet) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }

    fun isBlockedDomain(url: String?): Boolean {
        return isAdOrTrackerUrl(url, isMainFrame = false)
    }

    fun isAdOrTrackerUrl(url: String?, isMainFrame: Boolean): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false

        // Never block legitimate direct download files by path pattern
        if (DownloadInterceptor.looksLikeDownloadUrl(url)) {
            return if (isMainFrame) hostMatches(host, mainFrameBlockedHosts) else false
        }

        val lowerUrl = url.lowercase()
        if (isMainFrame) {
            if (hostMatches(host, mainFrameBlockedHosts)) return true
            return mainFrameRedirectKeywords.any { keyword -> lowerUrl.contains(keyword) }
        }

        if (hostMatches(host, blockedAdAndTrackerHosts)) return true
        return subresourceAdPathPatterns.any { pattern -> lowerUrl.contains(pattern) }
    }

    fun isExternalAppScheme(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull() ?: return false
        if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "blob" || scheme == "data" || scheme == "javascript") {
            return false
        }
        return scheme in externalAppSchemes || scheme.isNotBlank()
    }

    fun shouldBlockPopup(targetUrl: String?, currentPageUrl: String?): Boolean {
        if (targetUrl.isNullOrBlank()) return true
        val lower = targetUrl.lowercase()
        if (lower.startsWith("javascript:") || lower == "about:blank") return true
        if (isExternalAppScheme(targetUrl)) return true
        if (isAdOrTrackerUrl(targetUrl, isMainFrame = true)) return true

        // Allow direct downloadable links even if opened in a new tab
        if (DownloadInterceptor.looksLikeDownloadUrl(targetUrl)) {
            return false
        }

        // Allow same-origin popups for OAuth/logins or pagination
        val targetHost = runCatching { Uri.parse(targetUrl).host?.lowercase() }.getOrNull()
        val currentHost = runCatching { Uri.parse(currentPageUrl).host?.lowercase() }.getOrNull()
        if (targetHost != null && currentHost != null && targetHost == currentHost) {
            return false
        }

        return true
    }

    fun emptyBlockedResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            204,
            "No Content",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    fun emptyBlockedResponseForUrl(url: String?): WebResourceResponse {
        val path = runCatching { Uri.parse(url).path?.lowercase().orEmpty() }.getOrDefault("")
        return when {
            path.endsWith(".js") || path.endsWith(".mjs") -> WebResourceResponse(
                "text/javascript",
                "UTF-8",
                ByteArrayInputStream("/* blocked by TurboDM Shield */".toByteArray(Charsets.UTF_8))
            )
            path.endsWith(".css") -> WebResourceResponse(
                "text/css",
                "UTF-8",
                ByteArrayInputStream(ByteArray(0))
            )
            path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                path.endsWith(".webp") || path.endsWith(".gif") -> WebResourceResponse(
                "image/png",
                null,
                ByteArrayInputStream(transparentPng1x1)
            )
            path.endsWith(".json") -> WebResourceResponse(
                "application/json",
                "UTF-8",
                ByteArrayInputStream("{}".toByteArray(Charsets.UTF_8))
            )
            else -> emptyBlockedResponse()
        }
    }

    const val ANTI_POPUP_JS = """
        (function() {
            if (window.__turbodmPopupGuardInstalled) return;
            window.__turbodmPopupGuardInstalled = true;
            window.open = function(url) {
                try {
                    if (url && typeof url === 'string' && /^https?:\/\//i.test(url)) {
                        var ext = /\.(apk|xapk|apks|zip|rar|7z|tar|gz|mp4|mkv|webm|mp3|flac|m4a|pdf|iso|exe|dmg)(\?|#|$)/i;
                        if (ext.test(url)) {
                            window.location.href = url;
                        }
                    }
                } catch (e) {}
                return null;
            };
            if (window.Notification && typeof window.Notification.requestPermission === 'function') {
                window.Notification.requestPermission = function() {
                    return Promise.resolve('denied');
                };
            }
        })();
    """

    const val AD_SHIELD_JS = """
        (function() {
            if (window.__turbodmAdShieldInstalled) return;
            window.__turbodmAdShieldInstalled = true;

            var cosmeticCss = [
                'ins.adsbygoogle',
                '[id^="google_ads_iframe"]',
                '[id^="div-gpt-ad"]',
                '[data-ad-slot]',
                '[data-ad-client]',
                '[data-adunit]',
                '.adsbygoogle',
                '.ad-banner',
                '.ad-container',
                '.ad-wrapper',
                '.ad-slot',
                '.adsbox',
                '.advertisement',
                '.taboola-widget',
                '.OUTBRAIN',
                '[id^="taboola-"]',
                '[id^="outbrain_widget_"]',
                '.mgid-widget',
                '[id^="ScriptRoot"]',
                '[class*="revcontent"]',
                'iframe[src*="doubleclick.net"]',
                'iframe[src*="googlesyndication.com"]',
                'iframe[src*="adsterra"]',
                'iframe[src*="exoclick"]',
                'iframe[src*="propellerads"]',
                'iframe[src*="popads"]',
                'a[href*="popads.net"]',
                'a[href*="adsterra.com"]',
                'a[href*="propellerads.com"]',
                '.sticky-ad',
                '.floating-ad',
                '.bottom-ad-banner'
            ].join(',') + ' { display: none !important; visibility: hidden !important; height: 0 !important; max-height: 0 !important; pointer-events: none !important; }';

            function injectStyle() {
                if (document.getElementById('__turbodm_cosmetic_css')) return;
                var target = document.head || document.documentElement;
                if (!target) return;
                var style = document.createElement('style');
                style.id = '__turbodm_cosmetic_css';
                style.type = 'text/css';
                style.appendChild(document.createTextNode(cosmeticCss));
                target.appendChild(style);
            }

            function removeClickHijackOverlays() {
                var vw = window.innerWidth || document.documentElement.clientWidth || 360;
                var vh = window.innerHeight || document.documentElement.clientHeight || 640;
                var nodes = document.querySelectorAll('div, a, section');
                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el.id === '__turbodm_cosmetic_css') continue;
                    var style = window.getComputedStyle(el);
                    if (!style) continue;
                    var pos = style.position;
                    if (pos !== 'fixed' && pos !== 'absolute') continue;
                    var z = parseInt(style.zIndex || '0', 10);
                    if (isNaN(z) || z < 9999) continue;
                    var rect = el.getBoundingClientRect();
                    if (rect.width < vw * 0.75 || rect.height < vh * 0.75) continue;
                    var opacity = parseFloat(style.opacity || '1');
                    var bg = (style.backgroundColor || '').replace(/\s+/g, '').toLowerCase();
                    var isTransparent = opacity <= 0.05 || bg === 'transparent' || bg === 'rgba(0,0,0,0)';
                    if (isTransparent && el.querySelectorAll('video, input, textarea, form').length === 0) {
                        el.style.setProperty('display', 'none', 'important');
                        el.style.setProperty('pointer-events', 'none', 'important');
                    }
                }
            }

            injectStyle();
            if (document.readyState !== 'loading') {
                removeClickHijackOverlays();
            } else {
                document.addEventListener('DOMContentLoaded', function() {
                    injectStyle();
                    removeClickHijackOverlays();
                }, { once: true });
            }

            var timer = null;
            if (window.MutationObserver) {
                var observer = new MutationObserver(function() {
                    if (timer) return;
                    timer = setTimeout(function() {
                        timer = null;
                        injectStyle();
                        removeClickHijackOverlays();
                    }, 600);
                });
                var root = document.documentElement;
                if (root) {
                    observer.observe(root, { childList: true, subtree: true });
                }
            }
        })();
    """
}
