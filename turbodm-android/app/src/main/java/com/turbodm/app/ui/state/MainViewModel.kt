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
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.model.AppSettings
import com.turbodm.app.data.model.CapturedDownload
import com.turbodm.app.data.model.ThemeMode
import com.turbodm.app.engine.FilenameUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showAddUrlDialog = MutableStateFlow(false)
    val showAddUrlDialog: StateFlow<Boolean> = _showAddUrlDialog.asStateFlow()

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

    fun selectTab(index: Int) {
        _showSettings.value = false
        _selectedTab.value = index.coerceIn(0, 1)
    }

    fun openSettings() {
        _showSettings.value = true
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun openAddUrlDialog() {
        _showAddUrlDialog.value = true
    }

    fun dismissAddUrlDialog() {
        _showAddUrlDialog.value = false
    }

    fun submitManualUrl(url: String, customFileName: String?, referer: String?) {
        _showAddUrlDialog.value = false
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
        _showSettings.value = false
        _selectedTab.value = 0
        _pendingBrowserUrl.value = url
    }

    fun consumePendingBrowserUrl() {
        _pendingBrowserUrl.value = null
    }

    fun updateAdBlockLists() {
        viewModelScope.launch {
            val ok = adBlockEngine.updateFilterLists()
            val rules = adBlockEngine.stats.value.ruleCount
            Toast.makeText(
                app,
                if (ok) "AdBlock filters updated ($rules rules)" else "Failed to update filters — using built-in list",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun incrementBlockedAd() {
        _blockedAdsCount.update { it + 1 }
    }

    fun incrementBlockedPopup() {
        _blockedPopupsCount.update { it + 1 }
    }

    fun incrementBlockedApp() {
        _blockedAppsCount.update { it + 1 }
    }

    fun clearBrowsingData() {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        Toast.makeText(app, "Cookies and cache cleared", Toast.LENGTH_SHORT).show()
    }

    fun onDownloadCaptured(captured: CapturedDownload) {
        if (!DownloadInterceptor.isHttpUrl(captured.url)) {
            Toast.makeText(
                app,
                "This page uses an internal blob/data link that cannot be accelerated directly.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (_capturedDownload.value?.url == captured.url) return
        _capturedDownload.value = captured

        viewModelScope.launch {
            val probe = runCatching { downloadManager.probeCaptured(captured) }.getOrNull()
            val current = _capturedDownload.value ?: return@launch
            if (current.url != captured.url) return@launch

            val updatedName = probe?.suggestedFileName?.let { FilenameUtils.sanitize(it) }
                ?: current.suggestedFileName
            _capturedDownload.value = current.copy(
                url = probe?.finalUrl ?: current.url,
                suggestedFileName = updatedName,
                mimeType = probe?.mimeType ?: current.mimeType,
                contentLength = if (probe != null && probe.contentLength > 0L) probe.contentLength else current.contentLength,
                supportsRanges = probe?.supportsRanges ?: false,
                isProbing = false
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
        _selectedTab.value = 1
        Toast.makeText(
            app,
            if (downloadManager.isWifiOnlyBlocked()) "Queued (waiting for Wi-Fi)" else "Download started",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun pauseDownload(id: Long) = downloadManager.pauseDownload(id)
    fun resumeDownload(id: Long) = downloadManager.resumeDownload(id)
    fun cancelDownload(id: Long) = downloadManager.cancelDownload(id)
    fun deleteDownload(id: Long, deleteFileFromDisk: Boolean = false) =
        downloadManager.deleteDownload(id, deleteFileFromDisk)
    fun pauseAll() = downloadManager.pauseAll()
    fun clearCompleted() = downloadManager.clearCompleted()

    fun openCompletedFile(task: DownloadEntity) {
        val uriString = task.savedUri
        if (uriString.isNullOrBlank()) {
            Toast.makeText(app, "File path is unavailable", Toast.LENGTH_SHORT).show()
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
            Toast.makeText(app, "No app found to open ${task.fileName}", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleBookmark(title: String, url: String) {
        if (url.isBlank() || url == "about:blank" || url.startsWith("turbodm://")) return
        viewModelScope.launch {
            val exists = dao.countBookmarkByUrl(url) > 0
            if (exists) {
                dao.deleteBookmarkByUrl(url)
                Toast.makeText(app, "Bookmark removed", Toast.LENGTH_SHORT).show()
            } else {
                dao.insertBookmark(
                    BookmarkEntity(
                        title = title.ifBlank { url },
                        url = url,
                        createdAt = System.currentTimeMillis()
                    )
                )
                Toast.makeText(app, "Bookmark saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { dao.deleteBookmark(id) }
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

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }
}
