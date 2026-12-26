package com.turbodm.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.zIndex
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.ui.components.AddUrlDialog
import com.turbodm.app.ui.components.DownloadCaptureSheet
import com.turbodm.app.ui.screens.BrowserScreen
import com.turbodm.app.ui.screens.DownloadsScreen
import com.turbodm.app.ui.screens.SettingsScreen
import com.turbodm.app.ui.state.MainViewModel

@Composable
fun TurboDMApp(viewModel: MainViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val showSettings by viewModel.showSettings.collectAsState()
    val showAddUrlDialog by viewModel.showAddUrlDialog.collectAsState()
    val pendingBrowserUrl by viewModel.pendingBrowserUrl.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val adBlockStats by viewModel.adBlockStats.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val capturedDownload by viewModel.capturedDownload.collectAsState()
    val blockedAds by viewModel.blockedAdsCount.collectAsState()
    val blockedPopups by viewModel.blockedPopupsCount.collectAsState()
    val blockedApps by viewModel.blockedAppsCount.collectAsState()

    val activeCount = downloads.count {
        it.task.status == DownloadStatus.DOWNLOADING ||
            it.task.status == DownloadStatus.PROBING ||
            it.task.status == DownloadStatus.QUEUED
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!showSettings) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { viewModel.selectTab(0) },
                        icon = { Icon(Icons.Rounded.Language, contentDescription = "Browser") },
                        label = { Text("Browser") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { viewModel.selectTab(1) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (activeCount > 0) {
                                        Badge { Text(activeCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Downloads")
                            }
                        },
                        label = { Text("Downloads") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Keep browser tabs alive while switching to Downloads/Settings
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (!showSettings && selectedTab == 0) 2f else 0f)
                    .alpha(if (!showSettings && selectedTab == 0) 1f else 0f)
            ) {
                BrowserScreen(
                    adBlockEngine = viewModel.adBlockEngine,
                    adBlockStats = adBlockStats,
                    popupBlockerEnabled = settings.popupBlockerEnabled,
                    adBlockerEnabled = settings.adBlockerEnabled,
                    blockExternalApps = settings.blockExternalApps,
                    blockedAdsCount = blockedAds,
                    blockedPopupsCount = blockedPopups,
                    blockedAppsCount = blockedApps,
                    bookmarks = bookmarks,
                    pendingExternalUrl = pendingBrowserUrl,
                    onConsumePendingExternalUrl = viewModel::consumePendingBrowserUrl,
                    onDownloadCaptured = viewModel::onDownloadCaptured,
                    onOpenAddUrl = viewModel::openAddUrlDialog,
                    onAdBlocked = viewModel::incrementBlockedAd,
                    onPopupBlocked = viewModel::incrementBlockedPopup,
                    onExternalAppBlocked = viewModel::incrementBlockedApp,
                    onPopupBlockerChange = viewModel::setPopupBlockerEnabled,
                    onAdBlockerChange = viewModel::setAdBlockerEnabled,
                    onBlockExternalAppsChange = viewModel::setBlockExternalApps,
                    onUpdateAdBlockLists = viewModel::updateAdBlockLists,
                    onClearBrowsingData = viewModel::clearBrowsingData,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onOpenSettings = viewModel::openSettings,
                    isVisible = !showSettings && selectedTab == 0
                )
            }

            if (!showSettings && selectedTab == 1) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize().zIndex(3f)
                ) {
                    DownloadsScreen(
                        downloads = downloads,
                        onAddUrl = viewModel::openAddUrlDialog,
                        onPause = viewModel::pauseDownload,
                        onResume = viewModel::resumeDownload,
                        onCancel = viewModel::cancelDownload,
                        onOpen = viewModel::openCompletedFile,
                        onDelete = { id -> viewModel.deleteDownload(id, deleteFileFromDisk = false) },
                        onPauseAll = viewModel::pauseAll,
                        onClearCompleted = viewModel::clearCompleted,
                        onOpenSettings = viewModel::openSettings
                    )
                }
            }

            if (showSettings) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize().zIndex(4f)
                ) {
                    SettingsScreen(
                        settings = settings,
                        adBlockStats = adBlockStats,
                        onBack = viewModel::closeSettings,
                        onDefaultConnectionsChange = viewModel::setDefaultConnections,
                        onMaxSimultaneousChange = viewModel::setMaxSimultaneousDownloads,
                        onWifiOnlyChange = viewModel::setWifiOnly,
                        onSpeedLimitChange = viewModel::setSpeedLimitKbPerSec,
                        onPopupBlockerChange = viewModel::setPopupBlockerEnabled,
                        onAdBlockerChange = viewModel::setAdBlockerEnabled,
                        onBlockExternalAppsChange = viewModel::setBlockExternalApps,
                        onUpdateAdBlockLists = viewModel::updateAdBlockLists,
                        onThemeModeChange = viewModel::setThemeMode
                    )
                }
            }
        }
    }

    if (showAddUrlDialog) {
        AddUrlDialog(
            onConfirm = viewModel::submitManualUrl,
            onDismiss = viewModel::dismissAddUrlDialog
        )
    }

    capturedDownload?.let { captured ->
        DownloadCaptureSheet(
            captured = captured,
            defaultConnections = settings.defaultConnections,
            onStart = viewModel::startCapturedDownload,
            onOpenInBrowser = viewModel::openUrlInBrowser,
            onDismiss = viewModel::dismissCapturedDownload
        )
    }
}
