package com.turbodm.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.ui.components.AddUrlDialog
import com.turbodm.app.ui.components.DownloadCaptureSheet
import com.turbodm.app.ui.components.MediaPlayerDialog
import com.turbodm.app.browser.BraveLauncher
import com.turbodm.app.ui.screens.BraveHubScreen
import com.turbodm.app.ui.screens.BrowserScreen
import com.turbodm.app.ui.screens.LibraryScreen
import com.turbodm.app.ui.screens.NowScreen
import com.turbodm.app.ui.screens.SettingsScreen
import com.turbodm.app.ui.state.MainViewModel
import com.turbodm.app.ui.theme.LocalTurboColors
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.platform.LocalContext

@Composable
fun TurboDMApp(viewModel: MainViewModel) {
    val tc = LocalTurboColors.current
    val context = LocalContext.current
    val selectedTab by viewModel.selectedTab.collectAsState()
    val showAddUrlDialog by viewModel.showAddUrlDialog.collectAsState()
    val addUrlPrefill by viewModel.addUrlPrefill.collectAsState()
    val pendingBrowserUrl by viewModel.pendingBrowserUrl.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val adBlockStats by viewModel.adBlockStats.collectAsState()
    val downloads by viewModel.downloads.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val history by viewModel.history.collectAsState()
    val capturedDownload by viewModel.capturedDownload.collectAsState()
    val blockedAds by viewModel.blockedAdsCount.collectAsState()
    val blockedPopups by viewModel.blockedPopupsCount.collectAsState()
    val blockedApps by viewModel.blockedAppsCount.collectAsState()
    val speedHistory by viewModel.speedHistory.collectAsState()
    val aggregateSpeedHistory by viewModel.aggregateSpeedHistory.collectAsState()
    val mediaPlayerTask by viewModel.mediaPlayerTask.collectAsState()
    val updateState by viewModel.updateState.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    var browserChromeHidden by remember { mutableStateOf(false) }
    var showBuiltInSniffer by remember { mutableStateOf(false) }

    val activeDownload = remember(downloads) {
        downloads.firstOrNull {
            it.task.status == DownloadStatus.DOWNLOADING || it.task.status == DownloadStatus.PROBING
        }
    }
    val hasActiveOrFailed = remember(downloads) {
        downloads.any {
            it.task.status == DownloadStatus.DOWNLOADING ||
                it.task.status == DownloadStatus.PROBING ||
                it.task.status == DownloadStatus.FAILED
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && event.targetTab != null) {
                viewModel.selectTab(event.targetTab)
            }
        }
    }

    LaunchedEffect(pendingBrowserUrl) {
        if (!pendingBrowserUrl.isNullOrBlank()) {
            val url = pendingBrowserUrl!!
            viewModel.consumePendingBrowserUrl()
            BraveLauncher.openInCustomTab(context, url)
        }
    }

    val showPillNav = !(selectedTab == MainViewModel.TAB_BROWSE && showBuiltInSniffer && browserChromeHidden)

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        if (selectedTab == MainViewModel.TAB_BROWSE) {
            if (!showBuiltInSniffer) {
                Box(modifier = Modifier.fillMaxSize().zIndex(2f)) {
                    BraveHubScreen(
                        searchEngine = settings.searchEngine,
                        history = history,
                        activeDownload = activeDownload,
                        isVisible = selectedTab == MainViewModel.TAB_BROWSE && !showBuiltInSniffer,
                        onRecordHistory = viewModel::recordHistory,
                        onOpenNowTab = { viewModel.selectTab(MainViewModel.TAB_NOW) },
                        onGrabUrl = { url -> viewModel.openAddUrlDialog(url) },
                        onOpenBuiltInSniffer = { showBuiltInSniffer = true },
                        onShowMessage = viewModel::showMessage
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (showPillNav) 76.dp else 0.dp)
                        .zIndex(2f)
                ) {
                    BrowserScreen(
                        adBlockEngine = viewModel.adBlockEngine,
                        adBlockStats = adBlockStats,
                        popupBlockerEnabled = settings.popupBlockerEnabled,
                        adBlockerEnabled = settings.adBlockerEnabled,
                        blockExternalApps = settings.blockExternalApps,
                        searchEngine = settings.searchEngine,
                        desktopHosts = settings.desktopHosts,
                        blockedAdsCount = blockedAds,
                        blockedPopupsCount = blockedPopups,
                        blockedAppsCount = blockedApps,
                        bookmarks = bookmarks,
                        history = history,
                        activeDownload = activeDownload,
                        pendingExternalUrl = null,
                        onConsumePendingExternalUrl = {},
                        onLoadSavedTabs = viewModel::loadSavedTabs,
                        onPersistTabs = viewModel::persistTabs,
                        onRecordHistory = viewModel::recordHistory,
                        onClearHistory = viewModel::clearHistory,
                        onDownloadCaptured = viewModel::onDownloadCaptured,
                        onOpenAddUrl = viewModel::openAddUrlDialog,
                        onOpenNowTab = { viewModel.selectTab(MainViewModel.TAB_NOW) },
                        onAdBlocked = viewModel::incrementBlockedAd,
                        onPopupBlocked = viewModel::incrementBlockedPopup,
                        onExternalAppBlocked = viewModel::incrementBlockedApp,
                        onPopupBlockerChange = viewModel::setPopupBlockerEnabled,
                        onAdBlockerChange = viewModel::setAdBlockerEnabled,
                        onBlockExternalAppsChange = viewModel::setBlockExternalApps,
                        onUpdateAdBlockLists = viewModel::updateAdBlockLists,
                        onHostDesktopModeChange = viewModel::setHostDesktopMode,
                        onClearAllBrowsingData = { viewModel.clearAllBrowsingData(true) },
                        onClearSiteData = viewModel::clearSiteData,
                        onToggleBookmark = viewModel::toggleBookmark,
                        onDeleteBookmark = viewModel::deleteBookmark,
                        onOpenSettings = { viewModel.selectTab(MainViewModel.TAB_YOU) },
                        onShowMessage = viewModel::showMessage,
                        onChromeHiddenChange = { browserChromeHidden = it },
                        isVisible = true
                    )

                    // Quick return chip to Brave Hub
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 50.dp, end = 12.dp)
                            .clickable {
                                browserChromeHidden = false
                                showBuiltInSniffer = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Brave Hub",
                                tint = tc.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Brave Hub",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == MainViewModel.TAB_NOW) {
            Box(modifier = Modifier.fillMaxSize().zIndex(3f)) {
                NowScreen(
                    downloads = downloads,
                    speedHistoryById = speedHistory,
                    aggregateSpeedHistory = aggregateSpeedHistory,
                    onAddUrl = { viewModel.openAddUrlDialog("") },
                    onOpenBrowse = { viewModel.selectTab(MainViewModel.TAB_BROWSE) },
                    onPause = viewModel::pauseDownload,
                    onResume = viewModel::resumeDownload,
                    onCancel = viewModel::cancelDownload,
                    onPauseAll = viewModel::pauseAll,
                    onDelete = viewModel::deleteDownload,
                    onOpen = viewModel::openCompletedFile,
                    onShare = viewModel::shareCompletedFile,
                    onCopied = { viewModel.showMessage("Link copied") }
                )
            }
        }

        if (selectedTab == MainViewModel.TAB_LIBRARY) {
            Box(modifier = Modifier.fillMaxSize().zIndex(3f)) {
                LibraryScreen(
                    downloads = downloads,
                    onPlayMedia = viewModel::openMediaPlayer,
                    onOpenExternal = viewModel::openCompletedFile,
                    onShare = viewModel::shareCompletedFile,
                    onDelete = viewModel::deleteDownload,
                    onCopied = { viewModel.showMessage("Link copied") }
                )
            }
        }

        if (selectedTab == MainViewModel.TAB_YOU) {
            Box(modifier = Modifier.fillMaxSize().zIndex(3f)) {
                SettingsScreen(
                    settings = settings,
                    adBlockStats = adBlockStats,
                    updateState = updateState,
                    onDefaultConnectionsChange = viewModel::setDefaultConnections,
                    onMaxSimultaneousChange = viewModel::setMaxSimultaneousDownloads,
                    onWifiOnlyChange = viewModel::setWifiOnly,
                    onSpeedLimitChange = viewModel::setSpeedLimitKbPerSec,
                    onPopupBlockerChange = viewModel::setPopupBlockerEnabled,
                    onAdBlockerChange = viewModel::setAdBlockerEnabled,
                    onBlockExternalAppsChange = viewModel::setBlockExternalApps,
                    onUpdateAdBlockLists = viewModel::updateAdBlockLists,
                    onThemeModeChange = viewModel::setThemeMode,
                    onSearchEngineChange = viewModel::setSearchEngine,
                    onLaunchTabChange = viewModel::setLaunchTab,
                    onClearDesktopHosts = viewModel::clearDesktopHosts,
                    onClearAllBrowsingData = { viewModel.clearAllBrowsingData(true) },
                    onCheckForUpdates = viewModel::checkForAppUpdates,
                    onOpenReleaseUrl = viewModel::openReleaseUrl
                )
            }
        }

        // Snackbar Host floating cleanly above the pill bar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = if (showPillNav) 84.dp else 20.dp)
                .zIndex(6f)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                actionColor = tc.accent
            )
        }

        // Floating Translucent 4-Tab Pill Navigation
        AnimatedVisibility(
            visible = showPillNav,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .zIndex(5f)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = tc.pillNavSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .height(60.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillNavItem(
                        icon = Icons.Rounded.Bolt,
                        label = "Now",
                        selected = selectedTab == MainViewModel.TAB_NOW,
                        showDot = hasActiveOrFailed && selectedTab != MainViewModel.TAB_NOW,
                        onClick = { viewModel.selectTab(MainViewModel.TAB_NOW) }
                    )
                    PillNavItem(
                        icon = Icons.Rounded.Explore,
                        label = "Browse",
                        selected = selectedTab == MainViewModel.TAB_BROWSE,
                        showDot = false,
                        onClick = { viewModel.selectTab(MainViewModel.TAB_BROWSE) }
                    )
                    PillNavItem(
                        icon = Icons.Rounded.Folder,
                        label = "Library",
                        selected = selectedTab == MainViewModel.TAB_LIBRARY,
                        showDot = false,
                        onClick = { viewModel.selectTab(MainViewModel.TAB_LIBRARY) }
                    )
                    PillNavItem(
                        icon = Icons.Rounded.Person,
                        label = "You",
                        selected = selectedTab == MainViewModel.TAB_YOU,
                        showDot = updateState.info?.hasUpdate == true,
                        onClick = { viewModel.selectTab(MainViewModel.TAB_YOU) }
                    )
                }
            }
        }
        }
    }

    if (showAddUrlDialog) {
        AddUrlDialog(
            initialUrl = addUrlPrefill,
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

    mediaPlayerTask?.let { task ->
        MediaPlayerDialog(
            task = task,
            onOpenExternal = { viewModel.openCompletedFile(task) },
            onShare = { viewModel.shareCompletedFile(task) },
            onDismiss = viewModel::dismissMediaPlayer
        )
    }
}

@Composable
private fun PillNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showDot: Boolean,
    onClick: () -> Unit
) {
    val tc = LocalTurboColors.current
    val tint = if (selected) tc.accent else tc.textMuted
    Column(
        modifier = Modifier
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .align(Alignment.TopEnd)
                        .background(tc.accent, CircleShape)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}
