package com.turbodm.app.browser

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.turbodm.app.data.db.SavedTabEntity
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.StorageController

const val GECKO_START_PAGE_URL = "turbodm://home"

/**
 * Process-wide singleton owner for Mozilla's [GeckoRuntime].
 * GeckoView strictly permits only one runtime instance per process.
 */
object GeckoRuntimeManager {

    @Volatile
    private var runtimeInstance: GeckoRuntime? = null

    fun getOrCreate(context: Context): GeckoRuntime {
        runtimeInstance?.let { return it }
        return synchronized(this) {
            runtimeInstance ?: createRuntime(context.applicationContext).also {
                runtimeInstance = it
            }
        }
    }

    private fun createRuntime(appContext: Context): GeckoRuntime {
        val contentBlocking = ContentBlocking.Settings.Builder()
            .antiTracking(
                ContentBlocking.AntiTracking.DEFAULT or
                    ContentBlocking.AntiTracking.STP or
                    ContentBlocking.AntiTracking.CRYPTOMINING or
                    ContentBlocking.AntiTracking.FINGERPRINTING
            )
            .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .javaScriptEnabled(true)
            .contentBlocking(contentBlocking)
            .build()

        return GeckoRuntime.create(appContext, settings)
    }

    fun applyTrackingProtection(
        context: Context,
        enabled: Boolean
    ) {
        val runtime = runtimeInstance ?: return
        val level = if (enabled) {
            ContentBlocking.EtpLevel.STRICT
        } else {
            ContentBlocking.EtpLevel.NONE
        }
        runCatching {
            runtime.settings.contentBlocking.setEnhancedTrackingProtectionLevel(level)
        }
    }

    fun clearAllSiteData(
        context: Context,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val runtime = runtimeInstance ?: run {
            onComplete?.invoke(true)
            return
        }
        val flags = StorageController.ClearFlags.ALL
        runtime.storageController.clearData(flags).accept(
            { onComplete?.invoke(true) },
            { onComplete?.invoke(false) }
        )
    }

    fun clearHostSiteData(
        context: Context,
        host: String,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val clean = host.trim().lowercase()
        val runtime = runtimeInstance ?: run {
            onComplete?.invoke(true)
            return
        }
        if (clean.isBlank()) {
            onComplete?.invoke(false)
            return
        }
        val flags = StorageController.ClearFlags.COOKIES or
            StorageController.ClearFlags.DOM_STORAGES or
            StorageController.ClearFlags.SITE_DATA
        runtime.storageController.clearDataFromHost(clean, flags).accept(
            { onComplete?.invoke(true) },
            { onComplete?.invoke(false) }
        )
    }
}

/**
 * Compose-observable browser tab backed by a real [GeckoSession].
 * Only one [org.mozilla.geckoview.GeckoView] is ever mounted; tabs swap
 * instantaneously via `geckoView.setSession(tab.session)`.
 */
class GeckoTabState(
    val id: Long,
    initialUrl: String,
    initialTitle: String = if (initialUrl == GECKO_START_PAGE_URL) "New Tab" else initialUrl,
    val isPrivate: Boolean = false,
    initialDesktopMode: Boolean = false,
    val parentTabId: Long? = null
) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf(initialTitle)
    var progress by mutableIntStateOf(0)
    var isLoading by mutableStateOf(false)
    var isSecure by mutableStateOf(initialUrl.startsWith("https://", ignoreCase = true))
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var isDesktopMode by mutableStateOf(initialDesktopMode)
    var blockedCount by mutableIntStateOf(0)
    var errorTitle by mutableStateOf<String?>(null)
    var errorMessage by mutableStateOf<String?>(null)
    var errorUri by mutableStateOf("")
    var snapshot by mutableStateOf<Bitmap?>(null)
    var session: GeckoSession? = null
    var delegatesAttachedFor: GeckoSession? = null
    var lastRequestedUrl: String = initialUrl
    val sniffedMedia = mutableStateListOf<SniffedResource>()
    var videoButtonDismissedUrl by mutableStateOf<String?>(null)

    val isStartPage: Boolean
        get() = url.isBlank() || url == "about:blank" || url == GECKO_START_PAGE_URL

    fun clearSniffedMedia() {
        if (sniffedMedia.isNotEmpty()) {
            sniffedMedia.clear()
        }
        videoButtonDismissedUrl = null
    }

    fun recordSniffedMedia(resource: SniffedResource) {
        val key = MediaSniffer.normalizeKey(resource.url)
        val existingIdx = sniffedMedia.indexOfFirst { MediaSniffer.normalizeKey(it.url) == key }
        if (existingIdx >= 0) {
            val prev = sniffedMedia[existingIdx]
            val merged = prev.copy(
                fileName = if (resource.fileName.length > prev.fileName.length && !resource.fileName.startsWith("video.")) {
                    resource.fileName
                } else {
                    prev.fileName
                },
                referer = resource.referer?.takeIf { it.isNotBlank() } ?: prev.referer,
                sizeBytes = maxOf(prev.sizeBytes, resource.sizeBytes),
                width = if (resource.width > 0) resource.width else prev.width,
                height = if (resource.height > 0) resource.height else prev.height,
                durationSec = if (resource.durationSec > 0) resource.durationSec else prev.durationSec,
                mimeType = resource.mimeType?.takeIf { it.isNotBlank() } ?: prev.mimeType,
                cookies = resource.cookies?.takeIf { it.isNotBlank() } ?: prev.cookies,
                userAgent = resource.userAgent?.takeIf { it.isNotBlank() } ?: prev.userAgent,
                title = resource.title?.takeIf { it.isNotBlank() } ?: prev.title,
                isStreamPlaylist = prev.isStreamPlaylist || resource.isStreamPlaylist,
                isDirectVideo = prev.isDirectVideo || resource.isDirectVideo
            )
            // Skip identical updates so Compose doesn't recompose nonstop while video plays
            if (merged.copy(detectedAtMs = prev.detectedAtMs) != prev) {
                sniffedMedia[existingIdx] = merged
            }
        } else {
            // Keep list bounded and newest high-value entries visible
            if (sniffedMedia.size >= 24) {
                val dropIdx = sniffedMedia.indexOfLast { it.isStreamPlaylist }
                    .takeIf { it >= 0 } ?: (sniffedMedia.lastIndex)
                sniffedMedia.removeAt(dropIdx)
            }
            sniffedMedia.add(0, resource)
        }
    }

    fun createOrGetSession(
        runtime: GeckoRuntime,
        trackingProtectionEnabled: Boolean
    ): GeckoSession {
        session?.let { existing ->
            if (!existing.isOpen) {
                runCatching { existing.open(runtime) }
            }
            return existing
        }
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(trackingProtectionEnabled)
            .userAgentMode(
                if (isDesktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .build()
        return GeckoSession(settings).also { created ->
            session = created
            created.open(runtime)
        }
    }

    fun createUnopenedSession(
        trackingProtectionEnabled: Boolean
    ): GeckoSession {
        session?.let { return it }
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(trackingProtectionEnabled)
            .userAgentMode(
                if (isDesktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .build()
        return GeckoSession(settings).also { created ->
            session = created
        }
    }

    fun applyDesktopMode(enabled: Boolean) {
        isDesktopMode = enabled
        session?.settings?.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
    }

    fun applyTrackingProtection(enabled: Boolean) {
        session?.settings?.useTrackingProtection = enabled
    }

    fun closeSession() {
        runCatching {
            session?.let { s ->
                s.contentDelegate = null
                s.navigationDelegate = null
                s.progressDelegate = null
                s.promptDelegate = null
                s.contentBlockingDelegate = null
                if (s.isOpen) s.close()
            }
        }
        delegatesAttachedFor = null
        session = null
    }
}

data class ClosedGeckoTabSnapshot(
    val title: String,
    val url: String,
    val isPrivate: Boolean,
    val isDesktopMode: Boolean
)

/**
 * Survives switching between TurboDM's bottom navigation tabs (Now / Browse / Library / You)
 * without keeping any hidden alpha(0f) GeckoView mounted.
 */
object GeckoTabStore {

    val tabs = mutableStateListOf<GeckoTabState>()
    var activeTabId by mutableLongStateOf(0L)
    var initialized by mutableStateOf(false)
    var recentlyClosed by mutableStateOf<ClosedGeckoTabSnapshot?>(null)

    private var nextId = System.currentTimeMillis()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun nextTabId(): Long {
        nextId += 1L
        return nextId
    }

    val activeTab: GeckoTabState?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    fun ensureInitialized(savedTabs: List<SavedTabEntity>, desktopHosts: Set<String>) {
        if (initialized) return
        initialized = true
        if (savedTabs.isNotEmpty()) {
            var targetActiveId = 0L
            savedTabs.sortedBy { it.position }.forEach { saved ->
                val host = extractCleanHost(saved.url)
                val desktop = saved.isDesktopMode || (host.isNotBlank() && host in desktopHosts)
                val tab = GeckoTabState(
                    id = saved.id.takeIf { it > 0L } ?: nextTabId(),
                    initialUrl = saved.url.ifBlank { GECKO_START_PAGE_URL },
                    initialTitle = saved.title.ifBlank { "New Tab" },
                    isPrivate = false,
                    initialDesktopMode = desktop
                )
                if (tab.id >= nextId) nextId = tab.id + 1L
                tabs.add(tab)
                if (saved.isActive) targetActiveId = tab.id
            }
            activeTabId = if (targetActiveId != 0L) targetActiveId else tabs.first().id
        } else {
            val first = GeckoTabState(id = nextTabId(), initialUrl = GECKO_START_PAGE_URL)
            tabs.add(first)
            activeTabId = first.id
        }
    }

    fun addTab(
        url: String = GECKO_START_PAGE_URL,
        title: String = if (url == GECKO_START_PAGE_URL) "New Tab" else url,
        isPrivate: Boolean = false,
        desktopMode: Boolean = false,
        select: Boolean = true,
        parentTabId: Long? = null
    ): GeckoTabState {
        val tab = GeckoTabState(
            id = nextTabId(),
            initialUrl = url,
            initialTitle = title,
            isPrivate = isPrivate,
            initialDesktopMode = desktopMode,
            parentTabId = parentTabId
        )
        tabs.add(tab)
        if (select) activeTabId = tab.id
        return tab
    }

    fun closeTab(id: Long): GeckoTabState? {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return null
        val removed = tabs.removeAt(index)
        recentlyClosed = ClosedGeckoTabSnapshot(
            title = removed.title.ifBlank { "Tab" },
            url = removed.url,
            isPrivate = removed.isPrivate,
            isDesktopMode = removed.isDesktopMode
        )
        // Release session slightly after detach if currently displayed
        mainHandler.post { removed.closeSession() }
        if (tabs.isEmpty()) {
            val fresh = addTab(isPrivate = false, select = true)
            return fresh
        }
        if (activeTabId == id) {
            val fallbackIndex = (index - 1).coerceAtLeast(0).coerceAtMost(tabs.lastIndex)
            activeTabId = tabs[fallbackIndex].id
        }
        return activeTab
    }

    fun closeAllInLane(isPrivate: Boolean) {
        val toClose = tabs.filter { it.isPrivate == isPrivate }
        toClose.forEach { tab ->
            tabs.remove(tab)
            mainHandler.post { tab.closeSession() }
        }
        recentlyClosed = null
        if (tabs.isEmpty()) {
            addTab(isPrivate = false, select = true)
        } else if (tabs.none { it.id == activeTabId }) {
            activeTabId = tabs.first().id
        }
    }

    fun restoreClosed(): GeckoTabState? {
        val snap = recentlyClosed ?: return null
        recentlyClosed = null
        return addTab(
            url = snap.url,
            title = snap.title,
            isPrivate = snap.isPrivate,
            desktopMode = snap.isDesktopMode,
            select = true
        )
    }

    fun toSavedEntities(): List<SavedTabEntity> {
        val now = System.currentTimeMillis()
        val normalTabs = tabs.filter { !it.isPrivate }
        return normalTabs.mapIndexed { index, tab ->
            SavedTabEntity(
                id = tab.id,
                title = tab.title.ifBlank { "New Tab" },
                url = tab.url.ifBlank { GECKO_START_PAGE_URL },
                isDesktopMode = tab.isDesktopMode,
                isActive = tab.id == activeTabId,
                position = index,
                updatedAt = now
            )
        }
    }

    private fun extractCleanHost(url: String): String {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return ""
        return runCatching {
            java.net.URI(url).host?.removePrefix("www.")?.lowercase().orEmpty()
        }.getOrDefault("")
    }
}
