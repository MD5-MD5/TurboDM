package com.turbodm.app.browser

import android.os.Handler
import android.os.Looper
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.engine.FilenameUtils
import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import java.util.WeakHashMap

/**
 * Installs and bridges TurboDM's built-in GeckoView WebExtension (`sniffer@turbodm.app`)
 * into per-tab [GeckoTabState.sniffedMedia] lists for the IDM-style video download pill.
 */
object GeckoMediaSnifferBridge {

    private const val EXTENSION_ID = "sniffer@turbodm.app"
    private const val EXTENSION_URI = "resource://android/assets/turbodm_sniffer/"
    private const val NATIVE_APP = "turbodm"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingSessions = WeakHashMap<GeckoSession, Boolean>()
    private val attachedSessions = WeakHashMap<GeckoSession, WebExtension>()

    @Volatile
    private var installedExtension: WebExtension? = null

    @Volatile
    private var isInstalling: Boolean = false

    private val messageDelegate = object : WebExtension.MessageDelegate {
        override fun onMessage(
            nativeApp: String,
            message: Any,
            sender: WebExtension.MessageSender
        ): GeckoResult<Any>? {
            try {
                if (nativeApp != NATIVE_APP) return null
                val json = message as? JSONObject ?: return null
                if (json.optString("type") != "media") return null

                val url = json.optString("url").trim()
                if (!DownloadInterceptor.isHttpUrl(url)) return null
                if (PopupBlocker.isAdOrTrackerUrl(url, isMainFrame = false)) return null

                val mimeType = json.optString("mimeType").trim().takeIf { it.isNotBlank() }
                val sizeBytes = json.optLong("sizeBytes", -1L).takeIf { it > 0L } ?: -1L
                val width = json.optInt("width", 0).coerceAtLeast(0)
                val height = json.optInt("height", 0).coerceAtLeast(0)
                val durationSec = json.optInt("durationSec", 0).coerceAtLeast(0)
                val referer = json.optString("referer").trim().takeIf { it.isNotBlank() }
                val userAgent = json.optString("userAgent").trim().takeIf { it.isNotBlank() }
                val cookies = json.optString("cookies").trim().takeIf { it.isNotBlank() }
                val pageUrl = json.optString("pageUrl").trim().takeIf { it.isNotBlank() }
                val rawTitle = json.optString("title").trim().takeIf { it.isNotBlank() }
                val fileNameHint = json.optString("fileName").trim().takeIf { it.isNotBlank() }
                val isStreamPlaylist = json.optBoolean("isStreamPlaylist", false) ||
                    isPlaylistCandidate(url, mimeType)

                val format = MediaSniffer.detectFormatLabel(
                    url = url,
                    fileName = fileNameHint.orEmpty(),
                    mimeType = mimeType
                )
                val defaultExt = format.lowercase().takeIf { it != "video" } ?: "mp4"
                val derivedFromUrl = FilenameUtils.deriveFileName(
                    url = url,
                    contentDisposition = fileNameHint?.let { "attachment; filename=\"$it\"" },
                    mimeType = mimeType
                )
                val finalFileName = buildCleanFileName(
                    derived = derivedFromUrl,
                    title = rawTitle,
                    defaultExt = defaultExt,
                    isStreamPlaylist = isStreamPlaylist
                )

                val resource = SniffedResource(
                    url = url,
                    fileName = finalFileName,
                    category = DownloadCategory.VIDEOS,
                    referer = referer ?: pageUrl,
                    isStreamPlaylist = isStreamPlaylist,
                    sizeBytes = sizeBytes,
                    width = width,
                    height = height,
                    durationSec = durationSec,
                    mimeType = mimeType,
                    cookies = cookies,
                    userAgent = userAgent,
                    title = rawTitle,
                    isDirectVideo = !isStreamPlaylist
                )

                mainHandler.post {
                    runCatching {
                        val targetTab = resolveTargetTab(
                            senderSession = sender.session,
                            pageUrl = pageUrl,
                            referer = referer
                        ) ?: return@runCatching
                        if (!targetTab.isStartPage) {
                            targetTab.recordSniffedMedia(resource)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Never let a malformed WebExtension payload crash the app
            }
            return null
        }
    }

    fun ensureInstalled(runtime: GeckoRuntime) {
        if (installedExtension != null || isInstalling) return
        isInstalling = true
        runCatching {
            runtime.webExtensionController
                .ensureBuiltIn(EXTENSION_URI, EXTENSION_ID)
                .accept(
                    { ext ->
                        isInstalling = false
                        if (ext == null) return@accept
                        installedExtension = ext
                        runCatching {
                            runtime.webExtensionController
                                .setAllowedInPrivateBrowsing(ext, true)
                                .accept({ }, { })
                        }
                        runCatching {
                            ext.setMessageDelegate(messageDelegate, NATIVE_APP)
                        }
                        mainHandler.post {
                            val sessions = synchronized(pendingSessions) {
                                pendingSessions.keys.toList().also { pendingSessions.clear() }
                            }
                            sessions.forEach { s ->
                                attachDelegateOnce(s, ext)
                            }
                        }
                    },
                    {
                        isInstalling = false
                    }
                )
        }.onFailure {
            isInstalling = false
        }
    }

    fun attachToSession(runtime: GeckoRuntime, session: GeckoSession) {
        ensureInstalled(runtime)
        val ext = installedExtension
        if (ext != null) {
            attachDelegateOnce(session, ext)
        } else {
            synchronized(pendingSessions) {
                pendingSessions[session] = true
            }
        }
    }

    private fun attachDelegateOnce(session: GeckoSession, ext: WebExtension) {
        synchronized(attachedSessions) {
            if (attachedSessions[session] === ext) return
            attachedSessions[session] = ext
        }
        runCatching {
            session.webExtensionController.setMessageDelegate(ext, messageDelegate, NATIVE_APP)
        }.onFailure {
            synchronized(attachedSessions) {
                attachedSessions.remove(session)
            }
        }
    }

    private fun resolveTargetTab(
        senderSession: GeckoSession?,
        pageUrl: String?,
        referer: String?
    ): GeckoTabState? {
        if (senderSession != null) {
            GeckoTabStore.tabs.firstOrNull { it.session === senderSession }?.let { return it }
        }
        val candidates = listOfNotNull(pageUrl, referer)
        for (candidate in candidates) {
            val normalized = candidate.substringBefore('#')
            GeckoTabStore.tabs.firstOrNull {
                !it.isStartPage && it.url.substringBefore('#') == normalized
            }?.let { return it }
        }
        for (candidate in candidates) {
            val host = runCatching { java.net.URI(candidate).host?.removePrefix("www.")?.lowercase() }
                .getOrNull()
                .orEmpty()
            if (host.isNotBlank()) {
                val active = GeckoTabStore.activeTab
                if (active != null && !active.isStartPage && active.url.contains(host, ignoreCase = true)) {
                    return active
                }
                GeckoTabStore.tabs.firstOrNull {
                    !it.isStartPage && it.url.contains(host, ignoreCase = true)
                }?.let { return it }
            }
        }
        return null
    }

    private fun isPlaylistCandidate(url: String, mimeType: String?): Boolean {
        val lower = url.lowercase()
        val m = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            m == "application/vnd.apple.mpegurl" ||
            m == "application/x-mpegurl" ||
            m == "audio/mpegurl" ||
            m == "application/dash+xml"
    }

    private fun buildCleanFileName(
        derived: String,
        title: String?,
        defaultExt: String,
        isStreamPlaylist: Boolean
    ): String {
        val safeDerived = FilenameUtils.sanitize(derived)
        val base = safeDerived.substringBeforeLast('.', safeDerived).lowercase()
        val existingExt = safeDerived.substringAfterLast('.', "").lowercase()
        val isGeneric = base.isBlank() ||
            base in setOf("download", "video", "videoplayback", "file", "index", "master", "playlist", "media", "stream", "manifest", "watch") ||
            base.length <= 3

        val ext = when {
            isStreamPlaylist && (existingExt == "m3u8" || existingExt == "mpd") -> existingExt
            isStreamPlaylist -> if (defaultExt == "mpd") "mpd" else "m3u8"
            existingExt in setOf("mp4", "webm", "mkv", "mov", "m4v", "avi", "flv", "3gp") -> existingExt
            else -> defaultExt
        }

        if (isGeneric && !title.isNullOrBlank()) {
            val cleanTitle = FilenameUtils.sanitize(title.take(72))
                .trim('.', ' ', '_', '-')
                .ifBlank { "video" }
            return "$cleanTitle.$ext"
        }

        return if (existingExt.isNotBlank() && existingExt.length <= 5) {
            safeDerived
        } else {
            "${safeDerived.ifBlank { "video" }}.$ext"
        }
    }
}
