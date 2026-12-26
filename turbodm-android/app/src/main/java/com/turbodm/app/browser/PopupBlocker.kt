package com.turbodm.app.browser

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

object PopupBlocker {

    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.com",
        "clickadu.com",
        "hilltopads.com",
        "monetag.com",
        "outbrain.com",
        "taboola.com",
        "mgid.com",
        "revcontent.com",
        "zedo.com",
        "adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "criteo.com",
        "openx.net",
        "pushwoosh.com",
        "onclickalgo.com",
        "onclkds.com",
        "acint.net",
        "bet365affiliates.com"
    )

    private val suspiciousRedirectKeywords = listOf(
        "/popunder",
        "/pop_under",
        "/clickunder",
        "/adclick",
        "/redirect/ad",
        "zoneid=",
        "popunder="
    )

    fun isBlockedDomain(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false

        val domainMatch = blockedHosts.any { blocked ->
            host == blocked || host.endsWith(".$blocked")
        }
        if (domainMatch) return true

        val lowerUrl = url.lowercase()
        return suspiciousRedirectKeywords.any { keyword -> lowerUrl.contains(keyword) }
    }

    fun shouldBlockPopup(targetUrl: String?, currentPageUrl: String?): Boolean {
        if (targetUrl.isNullOrBlank()) return true
        val lower = targetUrl.lowercase()
        if (lower.startsWith("javascript:") || lower == "about:blank") return true
        if (isBlockedDomain(targetUrl)) return true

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
            ByteArrayInputStream(ByteArray(0))
        )
    }

    const val ANTI_POPUP_JS = """
        (function() {
            if (window.__turbodmPopupGuardInstalled) return;
            window.__turbodmPopupGuardInstalled = true;
            window.open = function(url) {
                try {
                    if (url && typeof url === 'string' && /^https?:\/\//i.test(url)) {
                        var ext = /\.(apk|xapk|zip|rar|7z|tar|gz|mp4|mkv|webm|mp3|flac|m4a|pdf|iso|exe|dmg)(\?|#|$)/i;
                        if (ext.test(url)) {
                            window.location.href = url;
                        }
                    }
                } catch (e) {}
                return null;
            };
        })();
    """
}
