package com.turbodm.app.ui.state

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.turbodm.app.TurboDMApplication
import com.turbodm.app.browser.AdBlockStats
import com.turbodm.app.browser.DownloadInterceptor
import com.turbodm.app.data.db.BookmarkEntity
import com.turbodm.app.data.db.BookmarkFolderEntity
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.db.HistoryEntity
import com.turbodm.app.data.db.SavedTabEntity
import com.turbodm.app.data.model.AppSettings
import com.turbodm.app.data.model.CapturedDownload
import com.turbodm.app.data.model.DefaultLaunchTab
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.data.model.SearchEngine
import com.turbodm.app.data.model.ThemeMode
import com.turbodm.app.data.model.UpdateInfo
import com.turbodm.app.data.model.VideoVariantOption
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.engine.InstallUpdateOutcome
import com.turbodm.app.engine.UpdateChecker
import com.turbodm.app.util.CrashReporter
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiSnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val targetTab: Int? = null
)

data class UpdateCheckState(
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    val downloadedApkPath: String? = null,
    val info: UpdateInfo? = null,
    val error: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TurboDMApplication
    private val dao = app.database.downloadDao()
    private val settingsRepo = app.settingsRepository
    private val downloadManager = app.downloadManager
    val adBlockEngine = app.adBlockEngine

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val adBlockStats: StateFlow<AdBlockStats> = adBlockEngine.stats

    val downloads: StateFlow<List<DownloadWithChunks>> = downloadManager.downloadsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val bookmarks: StateFlow<List<BookmarkEntity>> = dao.observeBookmarks().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val bookmarkFolders: StateFlow<List<BookmarkFolderEntity>> = dao.observeBookmarkFolders().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val history: StateFlow<List<HistoryEntity>> = dao.observeHistory().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _lastCrashLog = MutableStateFlow(CrashReporter.readLastCrash(application))
    val lastCrashLog: StateFlow<String?> = _lastCrashLog.asStateFlow()

    private val _selectedTab = MutableStateFlow(TAB_BROWSE)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _showAddUrlDialog = MutableStateFlow(false)
    val showAddUrlDialog: StateFlow<Boolean> = _showAddUrlDialog.asStateFlow()

    private val _addUrlPrefill = MutableStateFlow("")
    val addUrlPrefill: StateFlow<String> = _addUrlPrefill.asStateFlow()

    private val _pendingBrowserUrl = MutableStateFlow<String?>(null)
    val pendingBrowserUrl: StateFlow<String?> = _pendingBrowserUrl.asStateFlow()

    private val _capturedDownload = MutableStateFlow<CapturedDownload?>(null)
    val capturedDownload: StateFlow<CapturedDownload?> = _capturedDownload.asStateFlow()

    private val _blockedAdsCount = MutableStateFlow(0)
    val blockedAdsCount: StateFlow<Int> = _blockedAdsCount.asStateFlow()

    private val _blockedPopupsCount = MutableStateFlow(0)
    val blockedPopupsCount: StateFlow<Int> = _blockedPopupsCount.asStateFlow()

    private val _blockedAppsCount = MutableStateFlow(0)
    val blockedAppsCount: StateFlow<Int> = _blockedAppsCount.asStateFlow()

    private val _speedHistory = MutableStateFlow<Map<Long, List<Long>>>(emptyMap())
    val speedHistory: StateFlow<Map<Long, List<Long>>> = _speedHistory.asStateFlow()

    private val _aggregateSpeedHistory = MutableStateFlow<List<Long>>(emptyList())
    val aggregateSpeedHistory: StateFlow<List<Long>> = _aggregateSpeedHistory.asStateFlow()

    private val _mediaPlayerTask = MutableStateFlow<DownloadEntity?>(null)
    val mediaPlayerTask: StateFlow<DownloadEntity?> = _mediaPlayerTask.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateCheckState())
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<UiSnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<UiSnackbarEvent> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            val currentSettings = settingsRepo.currentSettings()
            val initialDownloads = downloadManager.downloadsFlow.first()
            val hasMoving = initialDownloads.any {
                it.task.status == DownloadStatus.DOWNLOADING ||
                    it.task.status == DownloadStatus.PROBING ||
                    it.task.status == DownloadStatus.QUEUED
            }
            _selectedTab.value = when (currentSettings.launchTab) {
                DefaultLaunchTab.NOW -> TAB_NOW
                DefaultLaunchTab.BROWSE -> TAB_BROWSE
                DefaultLaunchTab.SMART -> if (hasMoving) TAB_NOW else TAB_BROWSE
            }
        }

        // Sample real download speeds once per second for the 60s Telemetry sparkline
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val current = downloads.value
                val active = current.filter {
                    it.task.status == DownloadStatus.DOWNLOADING || it.task.status == DownloadStatus.PROBING
                }
                if (active.isNotEmpty()) {
                    _speedHistory.update { prev ->
                        val next = prev.toMutableMap()
                        active.forEach { item ->
                            val list = (next[item.task.id].orEmpty() + item.task.speedBytesPerSec).takeLast(60)
                            next[item.task.id] = list
                        }
                        val validIds = current.mapTo(mutableSetOf()) { it.task.id }
                        next.keys.retainAll(validIds)
                        next
                    }
                    val total = active.sumOf { it.task.speedBytesPerSec }
                    _aggregateSpeedHistory.update { (it + total).takeLast(60) }
                } else if (_aggregateSpeedHistory.value.isNotEmpty() && _aggregateSpeedHistory.value.last() != 0L) {
                    _aggregateSpeedHistory.update { (it + 0L).takeLast(60) }
                }
            }
        }
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index.coerceIn(TAB_NOW, TAB_YOU)
    }

    fun openAddUrlDialog(prefill: String = "") {
        _addUrlPrefill.value = prefill
        _showAddUrlDialog.value = true
    }

    fun dismissAddUrlDialog() {
        _showAddUrlDialog.value = false
        _addUrlPrefill.value = ""
    }

    fun handleExternalUrl(url: String) {
        if (!DownloadInterceptor.isHttpUrl(url)) return
        // Open in browser or prompt download depending on URL extension
        val lower = url.substringBefore('?').lowercase()
        val isDirectFile = listOf(
            ".mp4", ".mkv", ".webm", ".mp3", ".m4a", ".flac",
            ".apk", ".xapk", ".zip", ".rar", ".7z", ".tar", ".gz", ".iso", ".pdf", ".epub"
        ).any { lower.endsWith(it) }
        if (isDirectFile) {
            submitManualUrl(url, customFileName = null, referer = null)
        } else {
            openUrlInBrowser(url)
        }
    }

    fun submitManualUrl(url: String, customFileName: String?, referer: String?) {
        _showAddUrlDialog.value = false
        _addUrlPrefill.value = ""
        if (!DownloadInterceptor.isHttpUrl(url)) {
            Toast.makeText(app, "Invalid download URL", Toast.LENGTH_SHORT).show()
            return
        }
        val defaultUa =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        val captured = DownloadInterceptor.buildCapturedDownload(
            url = url,
            userAgent = defaultUa,
            contentDisposition = null,
            mimeType = null,
            contentLength = -1L,
            referer = referer
        )
        val withCustomName = if (!customFileName.isNullOrBlank()) {
            captured.copy(suggestedFileName = FilenameUtils.sanitize(customFileName))
        } else {
            captured
        }
        onDownloadCaptured(withCustomName)
    }

    fun openUrlInBrowser(url: String) {
        _capturedDownload.value = null
        _selectedTab.value = TAB_BROWSE
        _pendingBrowserUrl.value = url
    }

    fun consumePendingBrowserUrl() {
        _pendingBrowserUrl.value = null
    }

    fun updateAdBlockLists() {
        viewModelScope.launch {
            val ok = adBlockEngine.updateFilterLists()
            val rules = adBlockEngine.stats.value.ruleCount
            _snackbarEvents.tryEmit(
                UiSnackbarEvent(
                    if (ok) "Shield filters updated ($rules rules)"
                    else "Update failed — using starter list"
                )
            )
        }
    }

    fun checkForAppUpdates() {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        _updateState.value = UpdateCheckState(isChecking = true)
        viewModelScope.launch {
            val result = UpdateChecker.checkLatestRelease()
            result.onSuccess { info ->
                _updateState.value = UpdateCheckState(isChecking = false, info = info)
                _snackbarEvents.tryEmit(
                    UiSnackbarEvent(
                        if (info.hasUpdate) "Update available: ${info.latestTag}"
                        else "You're on the latest version"
                    )
                )
            }.onFailure { err ->
                _updateState.value = UpdateCheckState(
                    isChecking = false,
                    error = err.message ?: "Unable to check updates"
                )
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val current = _updateState.value
        val info = current.info ?: return
        if (current.isDownloading) return
        val apkUrl = info.apkUrl
        if (apkUrl.isNullOrBlank()) {
            openReleaseUrl(info.releaseUrl)
            return
        }
        _updateState.value = current.copy(isDownloading = true, downloadProgress = 0, error = null)
        viewModelScope.launch {
            val result = UpdateChecker.downloadUpdateApk(
                context = app,
                apkUrl = apkUrl,
                tag = info.latestTag,
                onProgress = { pct ->
                    _updateState.update { it.copy(downloadProgress = pct) }
                }
            )
            result.onSuccess { file ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 100,
                        downloadedApkPath = file.absolutePath,
                        error = null
                    )
                }
                launchInstallerForFile(file)
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        error = err.message ?: "Failed to download update"
                    )
                }
                _snackbarEvents.tryEmit(UiSnackbarEvent("Update download failed: ${err.message ?: "error"}"))
            }
        }
    }

    fun installDownloadedUpdate() {
        val path = _updateState.value.downloadedApkPath ?: run {
            downloadAndInstallUpdate()
            return
        }
        val file = File(path)
        if (!file.exists()) {
            _updateState.update { it.copy(downloadedApkPath = null) }
            downloadAndInstallUpdate()
            return
        }
        launchInstallerForFile(file)
    }

    private fun launchInstallerForFile(file: File) {
        UpdateChecker.launchApkInstaller(app, file)
            .onSuccess { outcome ->
                if (outcome == InstallUpdateOutcome.PermissionRequired) {
                    _snackbarEvents.tryEmit(
                        UiSnackbarEvent("Allow TurboDM to install unknown apps, then tap Install update")
                    )
                }
            }
            .onFailure { err ->
                _snackbarEvents.tryEmit(
                    UiSnackbarEvent("Could not launch installer: ${err.message ?: "error"}")
                )
            }
    }

    fun clearCrashLog() {
        CrashReporter.clearLastCrash(app)
        _lastCrashLog.value = null
        _snackbarEvents.tryEmit(UiSnackbarEvent("Crash log cleared"))
    }

    fun openReleaseUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }
    }

    fun incrementBlockedAd() = _blockedAdsCount.update { it + 1 }
    fun incrementBlockedPopup() = _blockedPopupsCount.update { it + 1 }
    fun incrementBlockedApp() = _blockedAppsCount.update { it + 1 }

    fun clearAllBrowsingData(clearHistoryToo: Boolean = true) {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        com.turbodm.app.browser.GeckoRuntimeManager.clearAllSiteData(app)
        if (clearHistoryToo) {
            viewModelScope.launch { dao.clearHistory() }
        }
        _snackbarEvents.tryEmit(UiSnackbarEvent("Cookies, cache & history cleared"))
    }

    fun clearSiteData(host: String) {
        val clean = host.trim().lowercase()
        if (clean.isBlank()) return
        runCatching {
            val cookieManager = CookieManager.getInstance()
            val origins = listOf("https://$clean", "http://$clean")
            origins.forEach { origin ->
                val raw = cookieManager.getCookie(origin)
                if (!raw.isNullOrBlank()) {
                    raw.split(';').forEach { cookie ->
                        val name = cookie.substringBefore('=').trim()
                        if (name.isNotEmpty()) {
                            cookieManager.setCookie(origin, "$name=; Max-Age=0; path=/")
                        }
                    }
                }
            }
            cookieManager.flush()
        }
        com.turbodm.app.browser.GeckoRuntimeManager.clearHostSiteData(app, clean)
        viewModelScope.launch { dao.deleteHistoryForHost(clean) }
        _snackbarEvents.tryEmit(UiSnackbarEvent("Cleared data for $clean"))
    }

    fun recordHistory(title: String, url: String) {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return
        val host = runCatching { Uri.parse(url).host }.getOrNull().orEmpty()
        if (host.isBlank()) return
        viewModelScope.launch {
            dao.upsertHistory(
                HistoryEntity(
                    title = title.ifBlank { host },
                    url = url,
                    host = host.lowercase(),
                    visitedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            dao.clearHistory()
            _snackbarEvents.tryEmit(UiSnackbarEvent("History cleared"))
        }
    }

    suspend fun loadSavedTabs(): List<SavedTabEntity> = dao.getSavedTabs()

    fun persistTabs(tabs: List<SavedTabEntity>) {
        viewModelScope.launch {
            dao.replaceSavedTabs(tabs)
        }
    }

    fun onDownloadCaptured(captured: CapturedDownload) {
        if (!DownloadInterceptor.isHttpUrl(captured.url)) {
            _snackbarEvents.tryEmit(
                UiSnackbarEvent("Blob/data links can't be accelerated directly.")
            )
            return
        }

        if (_capturedDownload.value?.url == captured.url &&
            _capturedDownload.value?.videoVariants == captured.videoVariants
        ) {
            return
        }
        _capturedDownload.value = captured
        probeCapturedAsync(captured)
    }

    fun selectCapturedVariant(variant: VideoVariantOption) {
        val current = _capturedDownload.value ?: return
        if (variant.isStreamPlaylist || !DownloadInterceptor.isHttpUrl(variant.url)) return
        val nextName = variant.suggestedFileName?.let { FilenameUtils.sanitize(it) }
            ?: FilenameUtils.deriveFileName(variant.url, null, variant.mimeType)
        val updated = current.copy(
            url = variant.url,
            suggestedFileName = nextName,
            mimeType = variant.mimeType ?: current.mimeType,
            contentLength = variant.sizeBytes,
            userAgent = variant.userAgent?.takeIf { it.isNotBlank() } ?: current.userAgent,
            referer = variant.referer?.takeIf { it.isNotBlank() } ?: current.referer,
            cookies = variant.cookies?.takeIf { it.isNotBlank() } ?: current.cookies,
            supportsRanges = true,
            isProbing = true
        )
        _capturedDownload.value = updated
        probeCapturedAsync(updated)
    }

    private fun probeCapturedAsync(target: CapturedDownload) {
        viewModelScope.launch {
            val probe = runCatching { downloadManager.probeCaptured(target) }.getOrNull()
            val current = _capturedDownload.value ?: return@launch
            if (current.url != target.url) return@launch

            val probeName = probe?.suggestedFileName?.let { FilenameUtils.sanitize(it) }
            val updatedName = when {
                current.videoVariants.isNotEmpty() && !current.suggestedFileName.isNullOrBlank() -> {
                    val base = current.suggestedFileName.substringBeforeLast('.', current.suggestedFileName).lowercase()
                    if (base.isBlank() || base in setOf("video", "videoplayback", "download", "file", "index")) {
                        probeName ?: current.suggestedFileName
                    } else {
                        current.suggestedFileName
                    }
                }
                else -> probeName ?: current.suggestedFileName
            }
            val updatedLength = if (probe != null && probe.contentLength > 0L) {
                probe.contentLength
            } else {
                current.contentLength
            }
            val updatedMime = probe?.mimeType ?: current.mimeType
            val updatedVariants = if (current.videoVariants.isNotEmpty()) {
                current.videoVariants.map { v ->
                    if (v.url == target.url) {
                        v.copy(
                            sizeBytes = if (updatedLength > 0L) updatedLength else v.sizeBytes,
                            mimeType = updatedMime ?: v.mimeType
                        )
                    } else {
                        v
                    }
                }
            } else {
                current.videoVariants
            }
            _capturedDownload.value = current.copy(
                url = probe?.finalUrl ?: current.url,
                suggestedFileName = updatedName,
                mimeType = updatedMime,
                contentLength = updatedLength,
                cookies = current.cookies,
                supportsRanges = probe?.supportsRanges ?: false,
                isProbing = false,
                videoVariants = updatedVariants
            )
        }
    }

    fun dismissCapturedDownload() {
        _capturedDownload.value = null
    }

    fun startCapturedDownload(fileName: String, connectionCount: Int) {
        val captured = _capturedDownload.value ?: return
        _capturedDownload.value = null
        downloadManager.enqueueDownload(
            captured = captured,
            fileName = fileName,
            connectionCount = connectionCount
        )
        // Never yank the user out of the browser — notify with a non-blocking View action!
        val waitingForWifi = downloadManager.isWifiOnlyBlocked()
        _snackbarEvents.tryEmit(
            UiSnackbarEvent(
                message = if (waitingForWifi) "Queued for Wi-Fi · $fileName" else "Started · $fileName",
                actionLabel = "View",
                targetTab = TAB_NOW
            )
        )
    }

    fun pauseDownload(id: Long) = downloadManager.pauseDownload(id)
    fun resumeDownload(id: Long) = downloadManager.resumeDownload(id)
    fun cancelDownload(id: Long) = downloadManager.cancelDownload(id)
    fun deleteDownload(id: Long, deleteFileFromDisk: Boolean) {
        downloadManager.deleteDownload(id, deleteFileFromDisk)
        _snackbarEvents.tryEmit(
            UiSnackbarEvent(if (deleteFileFromDisk) "Removed & deleted from device" else "Removed from list")
        )
    }
    fun pauseAll() = downloadManager.pauseAll()
    fun clearCompleted() = downloadManager.clearCompleted()

    fun openMediaPlayer(task: DownloadEntity) {
        _mediaPlayerTask.value = task
    }

    fun dismissMediaPlayer() {
        _mediaPlayerTask.value = null
    }

    fun openOrPlayCompletedFile(task: DownloadEntity) {
        if (task.category == DownloadCategory.VIDEOS || task.category == DownloadCategory.MUSIC) {
            openMediaPlayer(task)
        } else {
            openCompletedFile(task)
        }
    }

    fun openCompletedFile(task: DownloadEntity) {
        val uriString = task.savedUri
        if (uriString.isNullOrBlank()) {
            _snackbarEvents.tryEmit(UiSnackbarEvent("File path is unavailable"))
            return
        }
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, task.mimeType ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            app.startActivity(intent)
        }.onFailure {
            _snackbarEvents.tryEmit(UiSnackbarEvent("No app found to open ${task.fileName}"))
        }
    }

    fun shareCompletedFile(task: DownloadEntity) {
        val uriString = task.savedUri ?: return
        val uri = Uri.parse(uriString)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = task.mimeType ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            app.startActivity(
                Intent.createChooser(share, "Share ${task.fileName}")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun showMessage(message: String) {
        _snackbarEvents.tryEmit(UiSnackbarEvent(message))
    }

    fun toggleBookmark(title: String, url: String) {
        if (url.isBlank() || url == "about:blank" || url.startsWith("turbodm://")) return
        viewModelScope.launch {
            val exists = dao.countBookmarkByUrl(url) > 0
            if (exists) {
                dao.deleteBookmarkByUrl(url)
                _snackbarEvents.tryEmit(UiSnackbarEvent("Bookmark removed"))
            } else {
                dao.insertBookmark(
                    BookmarkEntity(
                        title = title.ifBlank { url },
                        url = url,
                        createdAt = System.currentTimeMillis(),
                        folderId = null
                    )
                )
                _snackbarEvents.tryEmit(UiSnackbarEvent("Saved to bookmarks"))
            }
        }
    }

    fun saveBookmark(title: String, url: String, folderId: Long?) {
        if (url.isBlank() || url == "about:blank" || url.startsWith("turbodm://")) return
        viewModelScope.launch {
            val existing = dao.getAllBookmarks().firstOrNull { it.url == url }
            if (existing != null) {
                dao.updateBookmark(existing.id, title.ifBlank { existing.title }, folderId)
                _snackbarEvents.tryEmit(UiSnackbarEvent("Bookmark updated"))
            } else {
                dao.insertBookmark(
                    BookmarkEntity(
                        title = title.ifBlank { url },
                        url = url,
                        createdAt = System.currentTimeMillis(),
                        folderId = folderId
                    )
                )
                _snackbarEvents.tryEmit(UiSnackbarEvent("Saved to bookmarks"))
            }
        }
    }

    fun updateBookmark(id: Long, title: String, folderId: Long?) {
        viewModelScope.launch {
            dao.updateBookmark(id, title.trim().ifBlank { "Bookmark" }, folderId)
        }
    }

    fun moveBookmarkToFolder(id: Long, folderId: Long?) {
        viewModelScope.launch {
            dao.moveBookmarkToFolder(id, folderId)
            _snackbarEvents.tryEmit(UiSnackbarEvent("Bookmark moved"))
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { dao.deleteBookmark(id) }
    }

    fun createBookmarkFolder(name: String, parentFolderId: Long?) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            dao.insertBookmarkFolder(
                BookmarkFolderEntity(
                    name = clean,
                    parentFolderId = parentFolderId,
                    createdAt = System.currentTimeMillis()
                )
            )
            _snackbarEvents.tryEmit(UiSnackbarEvent("Folder created"))
        }
    }

    fun renameBookmarkFolder(id: Long, name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch { dao.renameBookmarkFolder(id, clean) }
    }

    fun deleteBookmarkFolder(folderId: Long) {
        viewModelScope.launch {
            val allFolders = dao.getAllBookmarkFolders()
            val toDelete = mutableSetOf(folderId)
            var added = true
            while (added) {
                added = false
                allFolders.forEach { folder ->
                    if (folder.parentFolderId in toDelete && folder.id !in toDelete) {
                        toDelete.add(folder.id)
                        added = true
                    }
                }
            }
            toDelete.forEach { id ->
                dao.deleteBookmarksInFolder(id)
                dao.deleteBookmarkFolderById(id)
            }
            _snackbarEvents.tryEmit(UiSnackbarEvent("Folder deleted"))
        }
    }

    fun setDefaultConnections(count: Int) {
        viewModelScope.launch { settingsRepo.setDefaultConnections(count) }
    }

    fun setMaxSimultaneousDownloads(count: Int) {
        viewModelScope.launch { settingsRepo.setMaxSimultaneousDownloads(count) }
    }

    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setWifiOnly(enabled) }
    }

    fun setSpeedLimitKbPerSec(limitKb: Int) {
        viewModelScope.launch { settingsRepo.setSpeedLimitKbPerSec(limitKb) }
    }

    fun setPopupBlockerEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setPopupBlockerEnabled(enabled) }
    }

    fun setAdBlockerEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAdBlockerEnabled(enabled) }
    }

    fun setBlockExternalApps(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setBlockExternalApps(enabled) }
    }

    fun setVideoDownloadButtonEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setVideoDownloadButtonEnabled(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setSearchEngine(engine: SearchEngine) {
        viewModelScope.launch { settingsRepo.setSearchEngine(engine) }
    }

    fun setLaunchTab(tab: DefaultLaunchTab) {
        viewModelScope.launch { settingsRepo.setLaunchTab(tab) }
    }

    fun setHostDesktopMode(host: String, enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHostDesktopMode(host, enabled) }
    }

    fun clearDesktopHosts() {
        viewModelScope.launch {
            settingsRepo.clearDesktopHosts()
            _snackbarEvents.tryEmit(UiSnackbarEvent("Reset per-site desktop preferences"))
        }
    }

    companion object {
        const val TAB_NOW = 0
        const val TAB_BROWSE = 1
        const val TAB_YOU = 2
    }
}
