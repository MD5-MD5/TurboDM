package com.turbodm.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Message
import android.util.LruCache
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JsResult
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import com.turbodm.app.browser.AdBlockEngine
import com.turbodm.app.browser.AdBlockStats
import com.turbodm.app.browser.DownloadInterceptor
import com.turbodm.app.browser.MediaSniffer
import com.turbodm.app.browser.PopupBlocker
import com.turbodm.app.browser.SniffedResource
import com.turbodm.app.data.db.BookmarkEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.db.HistoryEntity
import com.turbodm.app.data.db.SavedTabEntity
import com.turbodm.app.data.model.CapturedDownload
import com.turbodm.app.data.model.SearchEngine
import com.turbodm.app.ui.components.ClearBrowsingDataDialog
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle
import java.util.concurrent.atomic.AtomicReference

private const val START_PAGE_URL = "turbodm://home"
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private class BrowserTabState(
    val id: Long,
    initialUrl: String,
    initialTitle: String = if (initialUrl == START_PAGE_URL) "New Tab" else initialUrl,
    val isPrivate: Boolean = false,
    initialDesktopMode: Boolean = false
) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf(initialTitle)
    var progress by mutableIntStateOf(0)
    var isLoading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var errorKind by mutableStateOf<PageErrorKind?>(null)
    var errorMessage by mutableStateOf<String?>(null)
    var errorUrl by mutableStateOf("")
    var isDesktopMode by mutableStateOf(initialDesktopMode)
    var appliedDesktopMode: Boolean = initialDesktopMode
    var defaultMobileUa: String = ""
    var webView: WebView? = null
    val sniffedResources = mutableStateListOf<SniffedResource>()

    // Thread-safe references read by WebView IO threads inside shouldInterceptRequest
    val urlRef = AtomicReference(initialUrl)
    val hostRef = AtomicReference(extractHostOrNull(initialUrl).orEmpty())

    fun syncUrl(newUrl: String) {
        url = newUrl
        urlRef.set(newUrl)
        hostRef.set(extractHostOrNull(newUrl).orEmpty())
    }

    fun recordSniffed(resource: SniffedResource) {
        if (sniffedResources.none { it.url == resource.url }) {
            sniffedResources.add(0, resource)
            if (sniffedResources.size > 40) {
                sniffedResources.removeAt(sniffedResources.lastIndex)
            }
        }
    }
}

private enum class PageErrorKind {
    OFFLINE, TIMEOUT, SSL, BLOCKED, GENERIC
}

private data class JsDialogState(
    val message: String,
    val isConfirm: Boolean,
    val result: JsResult
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    adBlockEngine: AdBlockEngine,
    adBlockStats: AdBlockStats,
    popupBlockerEnabled: Boolean,
    adBlockerEnabled: Boolean,
    blockExternalApps: Boolean,
    searchEngine: SearchEngine,
    desktopHosts: Set<String>,
    blockedAdsCount: Int,
    blockedPopupsCount: Int,
    blockedAppsCount: Int,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    activeDownload: DownloadWithChunks?,
    pendingExternalUrl: String?,
    onConsumePendingExternalUrl: () -> Unit,
    onLoadSavedTabs: suspend () -> List<SavedTabEntity>,
    onPersistTabs: (List<SavedTabEntity>) -> Unit,
    onRecordHistory: (title: String, url: String) -> Unit,
    onClearHistory: () -> Unit,
    onDownloadCaptured: (CapturedDownload) -> Unit,
    onOpenAddUrl: (String) -> Unit,
    onOpenNowTab: () -> Unit,
    onAdBlocked: () -> Unit,
    onPopupBlocked: () -> Unit,
    onExternalAppBlocked: () -> Unit,
    onPopupBlockerChange: (Boolean) -> Unit,
    onAdBlockerChange: (Boolean) -> Unit,
    onBlockExternalAppsChange: (Boolean) -> Unit,
    onUpdateAdBlockLists: () -> Unit,
    onHostDesktopModeChange: (host: String, enabled: Boolean) -> Unit,
    onClearAllBrowsingData: () -> Unit,
    onClearSiteData: (String) -> Unit,
    onToggleBookmark: (title: String, url: String) -> Unit,
    onDeleteBookmark: (id: Long) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onChromeHiddenChange: (Boolean) -> Unit,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val addressFocusRequester = remember { FocusRequester() }

    val snapshotCache = remember {
        object : LruCache<Long, Bitmap>(24) {
            override fun sizeOf(key: Long, value: Bitmap): Int = 1
        }
    }
    var snapshotVersion by remember { mutableIntStateOf(0) }

    var nextTabId by remember { mutableLongStateOf(2L) }
    val tabs = remember { mutableStateListOf(BrowserTabState(1L, START_PAGE_URL)) }
    var activeTabId by remember { mutableLongStateOf(1L) }
    var tabsRestored by remember { mutableStateOf(false) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    var addressValue by remember { mutableStateOf(TextFieldValue("")) }
    var isEditingAddress by remember { mutableStateOf(false) }
    var recentlyClosedTab by remember { mutableStateOf<Pair<Int, BrowserTabState>?>(null) }
    var chromeHidden by remember { mutableStateOf(false) }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var showTabsOverlay by remember { mutableStateOf(false) }
    var showSnifferSheet by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findActiveMatch by remember { mutableIntStateOf(0) }
    var findTotalMatches by remember { mutableIntStateOf(0) }

    var longPressedUrl by remember { mutableStateOf<String?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var jsDialog by remember { mutableStateOf<JsDialogState?>(null) }
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val siteAllowlistVersion = remember { mutableStateMapOf<String, Boolean>() }

    var clipboardHttpUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            val raw = runCatching { clipboard.getText()?.text?.trim() }.getOrNull()
            clipboardHttpUrl = raw?.takeIf { DownloadInterceptor.isHttpUrl(it) }
        }
    }

    // Restore persisted normal tabs on launch
    LaunchedEffect(Unit) {
        val saved = runCatching { onLoadSavedTabs() }.getOrDefault(emptyList())
        if (saved.isNotEmpty()) {
            tabs.clear()
            saved.forEach { entity ->
                tabs.add(
                    BrowserTabState(
                        id = entity.id,
                        initialUrl = entity.url.ifBlank { START_PAGE_URL },
                        initialTitle = entity.title,
                        isPrivate = false,
                        initialDesktopMode = entity.isDesktopMode
                    )
                )
            }
            nextTabId = (saved.maxOfOrNull { it.id } ?: 1L) + 1L
            activeTabId = saved.firstOrNull { it.isActive }?.id ?: tabs.first().id
        }
        tabsRestored = true
    }

    fun persistNormalTabs() {
        if (!tabsRestored) return
        val now = System.currentTimeMillis()
        val entities = tabs.filter { !it.isPrivate }.mapIndexed { index, t ->
            SavedTabEntity(
                id = t.id,
                title = t.title,
                url = t.url,
                isDesktopMode = t.isDesktopMode,
                isActive = t.id == activeTabId,
                position = index,
                updatedAt = now
            )
        }
        onPersistTabs(entities)
    }

    fun captureSnapshot(tab: BrowserTabState) {
        val view = tab.webView ?: return
        if (view.width <= 0 || view.height <= 0 || tab.url == START_PAGE_URL) return
        runCatching {
            val targetW = 320
            val scale = targetW.toFloat() / view.width.toFloat()
            val targetH = (view.height * scale).toInt().coerceIn(180, 480)
            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            view.draw(canvas)
            snapshotCache.put(tab.id, bmp)
            snapshotVersion++
        }
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = fileUploadCallback
        fileUploadCallback = null
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        callback?.onReceiveValue(uris)
    }

    val latestPopupBlocker by rememberUpdatedState(popupBlockerEnabled)
    val latestAdBlocker by rememberUpdatedState(adBlockerEnabled)
    val latestBlockExternalApps by rememberUpdatedState(blockExternalApps)
    val latestEditingAddress by rememberUpdatedState(isEditingAddress)
    val latestActiveTabId by rememberUpdatedState(activeTabId)
    val latestSearchEngine by rememberUpdatedState(searchEngine)
    val latestDesktopHosts by rememberUpdatedState(desktopHosts)
    val latestOnDownloadCaptured by rememberUpdatedState(onDownloadCaptured)
    val latestOnAdBlocked by rememberUpdatedState(onAdBlocked)
    val latestOnPopupBlocked by rememberUpdatedState(onPopupBlocked)
    val latestOnExternalAppBlocked by rememberUpdatedState(onExternalAppBlocked)
    val latestOnRecordHistory by rememberUpdatedState(onRecordHistory)

    val isStartPage = activeTab.url == START_PAGE_URL
    val activeHost = remember(activeTab.url) {
        if (isStartPage) "Start Page" else cleanHost(activeTab.url)
    }
    val activeFullHost = remember(activeTab.url) {
        extractHostOrNull(activeTab.url).orEmpty().lowercase()
    }
    val isSiteAllowlisted = siteAllowlistVersion[activeFullHost] ?: adBlockEngine.isSiteAllowlisted(activeFullHost)
    val isBookmarked = remember(bookmarks, activeTab.url) {
        bookmarks.any { it.url == activeTab.url }
    }
    val anyShieldActive = adBlockerEnabled || popupBlockerEnabled || blockExternalApps
    val totalBlockedCount = blockedAdsCount + blockedPopupsCount + blockedAppsCount
    val sniffedCount = activeTab.sniffedResources.size
    val accent = if (activeTab.isPrivate) tc.privateAccent else tc.accent

    fun openAddressEditor(prefill: String? = null) {
        val text = prefill ?: if (activeTab.url == START_PAGE_URL) "" else activeTab.url
        addressValue = TextFieldValue(
            text = text,
            selection = TextRange(0, text.length)
        )
        isEditingAddress = true
    }

    fun closeAddressEditor() {
        isEditingAddress = false
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    LaunchedEffect(chromeHidden, customFullscreenView, isStartPage, isVisible, isEditingAddress) {
        onChromeHiddenChange(isVisible && (isEditingAddress || (!isStartPage && (chromeHidden || customFullscreenView != null))))
    }

    LaunchedEffect(activeTab.id, activeTab.url) {
        if (!isEditingAddress) {
            val next = if (activeTab.url == START_PAGE_URL) "" else activeTab.url
            addressValue = TextFieldValue(next, TextRange(next.length))
        }
        if (activeTab.url == START_PAGE_URL) {
            chromeHidden = false
        }
    }

    fun exitFullscreen() {
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        customFullscreenView = null
    }

    fun createNewTab(url: String, isPrivate: Boolean = false, switchTo: Boolean = true): BrowserTabState {
        val host = extractHostOrNull(url)?.lowercase()
        val shouldDesktop = host != null && host in latestDesktopHosts
        val newTab = BrowserTabState(
            id = nextTabId++,
            initialUrl = url,
            isPrivate = isPrivate,
            initialDesktopMode = shouldDesktop
        )
        tabs.add(newTab)
        if (switchTo) {
            captureSnapshot(activeTab)
            activeTabId = newTab.id
            chromeHidden = false
        }
        if (!isPrivate) persistNormalTabs()
        return newTab
    }

    fun closeTab(id: Long) {
        val idx = tabs.indexOfFirst { it.id == id }
        if (idx == -1) return
        val removed = tabs.removeAt(idx)
        // Save lightweight state for real Undo inside tab switcher
        recentlyClosedTab = idx to BrowserTabState(
            id = removed.id,
            initialUrl = removed.url,
            initialTitle = removed.title,
            isPrivate = removed.isPrivate,
            initialDesktopMode = removed.isDesktopMode
        )
        snapshotCache.remove(id)
        removed.webView?.apply {
            stopLoading()
            destroy()
        }
        removed.webView = null
        if (tabs.isEmpty()) {
            val homeTab = BrowserTabState(nextTabId++, START_PAGE_URL)
            tabs.add(homeTab)
            activeTabId = homeTab.id
        } else if (activeTabId == id) {
            activeTabId = tabs[(idx - 1).coerceAtLeast(0)].id
        }
        persistNormalTabs()
    }

    fun undoCloseTab() {
        val (idx, restored) = recentlyClosedTab ?: return
        recentlyClosedTab = null
        val insertAt = idx.coerceIn(0, tabs.size)
        tabs.add(insertAt, restored)
        activeTabId = restored.id
        if (!restored.isPrivate) persistNormalTabs()
    }

    fun closeAllInLane(isPrivate: Boolean) {
        val toRemove = tabs.filter { it.isPrivate == isPrivate }
        toRemove.forEach { t ->
            snapshotCache.remove(t.id)
            t.webView?.stopLoading()
            t.webView?.destroy()
            t.webView = null
        }
        tabs.removeAll { it.isPrivate == isPrivate }
        if (tabs.isEmpty()) {
            val home = BrowserTabState(nextTabId++, START_PAGE_URL)
            tabs.add(home)
            activeTabId = home.id
        } else if (tabs.none { it.id == activeTabId }) {
            activeTabId = tabs.first().id
        }
        recentlyClosedTab = null
        persistNormalTabs()
    }

    fun navigateActiveTab(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val resolved = resolveUrlOrSearch(trimmed, latestSearchEngine)
        val wasStartPage = activeTab.url == START_PAGE_URL
        val host = extractHostOrNull(resolved)?.lowercase()
        activeTab.errorMessage = null
        activeTab.errorKind = null
        activeTab.isDesktopMode = host != null && host in latestDesktopHosts
        activeTab.syncUrl(resolved)
        activeTab.title = host ?: resolved
        activeTab.sniffedResources.clear()
        addressValue = TextFieldValue(resolved, TextRange(resolved.length))
        chromeHidden = false
        closeAddressEditor()
        if (!wasStartPage) {
            activeTab.webView?.loadUrl(resolved)
        }
        if (!activeTab.isPrivate) persistNormalTabs()
    }

    LaunchedEffect(pendingExternalUrl) {
        if (!pendingExternalUrl.isNullOrBlank()) {
            navigateActiveTab(pendingExternalUrl)
            onConsumePendingExternalUrl()
        }
    }

    BackHandler(enabled = isVisible && (showFindBar || isEditingAddress || customFullscreenView != null || activeTab.canGoBack || activeTab.url != START_PAGE_URL)) {
        when {
            customFullscreenView != null -> exitFullscreen()
            isEditingAddress -> closeAddressEditor()
            showFindBar -> {
                showFindBar = false
                findQuery = ""
                activeTab.webView?.clearMatches()
            }
            activeTab.canGoBack -> {
                activeTab.errorMessage = null
                activeTab.errorKind = null
                activeTab.webView?.goBack()
            }
            activeTab.url != START_PAGE_URL -> {
                captureSnapshot(activeTab)
                activeTab.syncUrl(START_PAGE_URL)
                activeTab.title = "New Tab"
                activeTab.isLoading = false
                activeTab.errorMessage = null
                activeTab.errorKind = null
                chromeHidden = false
                if (!activeTab.isPrivate) persistNormalTabs()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            fileUploadCallback?.onReceiveValue(null)
            fileUploadCallback = null
            jsDialog?.result?.cancel()
            jsDialog = null
            exitFullscreen()
            tabs.forEach { tab ->
                tab.webView?.stopLoading()
                tab.webView?.destroy()
                tab.webView = null
            }
        }
    }

    // Omnibox autocomplete suggestions from Bookmarks + History
    val suggestions = remember(addressValue.text, isEditingAddress, bookmarks, history) {
        if (!isEditingAddress || addressValue.text.isBlank()) emptyList()
        else {
            val q = addressValue.text.trim().lowercase()
            val bm = bookmarks.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
                .map { Triple(it.title, it.url, true) }
            val hi = history.filter {
                (it.title.lowercase().contains(q) || it.url.lowercase().contains(q)) &&
                    bm.none { b -> b.second == it.url }
            }.map { Triple(it.title, it.url, false) }
            (bm + hi).take(6)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Scroll-reactive slim Top Omnibox Display Pill (shown only on live web pages)
                AnimatedVisibility(
                    visible = !isStartPage && (!chromeHidden || showFindBar) && !isEditingAddress,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ) {
                        Column(modifier = Modifier.statusBarsPadding()) {
                            if (activeTab.isLoading) {
                                LinearProgressIndicator(
                                    progress = { (activeTab.progress / 100f).coerceIn(0f, 1f) },
                                    color = accent,
                                    trackColor = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Shield pill button (44dp min target)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier
                                                .clickable { showShieldSheet = true }
                                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Box {
                                                Icon(
                                                    imageVector = if (activeTab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                                                    contentDescription = "Shield",
                                                    tint = if (anyShieldActive && !isSiteAllowlisted) MaterialTheme.colorScheme.onSurface else tc.textMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                if (anyShieldActive && !isSiteAllowlisted) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .align(Alignment.TopEnd)
                                                            .background(accent, CircleShape)
                                                    )
                                                }
                                            }
                                            if (anyShieldActive && totalBlockedCount > 0) {
                                                Text(
                                                    text = if (totalBlockedCount > 99) "99+" else totalBlockedCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                                                    color = accent
                                                )
                                            }
                                        }

                                        // Clean tappable domain pill — opens full omnibox editor cleanly
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clickable { openAddressEditor(activeTab.url) }
                                        ) {
                                            if (activeTab.url.startsWith("https://")) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = "Secure connection",
                                                    tint = tc.textMuted,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                            }
                                            Text(
                                                text = activeHost,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        IconButton(
                                            onClick = {
                                                if (activeTab.isLoading) activeTab.webView?.stopLoading()
                                                else {
                                                    activeTab.errorMessage = null
                                                    activeTab.errorKind = null
                                                    activeTab.webView?.reload()
                                                }
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                                contentDescription = if (activeTab.isLoading) "Stop loading" else "Reload page",
                                                tint = tc.textMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Find in page bar
                            if (showFindBar) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.weight(1f).height(40.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            BasicTextField(
                                                value = findQuery,
                                                onValueChange = { q ->
                                                    findQuery = q
                                                    if (q.isBlank()) {
                                                        activeTab.webView?.clearMatches()
                                                        findTotalMatches = 0
                                                        findActiveMatch = 0
                                                    } else {
                                                        activeTab.webView?.findAllAsync(q)
                                                    }
                                                },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                                cursorBrush = SolidColor(accent),
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (findQuery.isNotEmpty()) {
                                                Text(
                                                    text = if (findTotalMatches > 0) "${findActiveMatch + 1}/$findTotalMatches" else "0/0",
                                                    style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                                                    color = tc.textMuted
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { activeTab.webView?.findNext(false) }, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
                                    }
                                    IconButton(onClick = { activeTab.webView?.findNext(true) }, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
                                    }
                                    IconButton(
                                        onClick = {
                                            showFindBar = false
                                            findQuery = ""
                                            activeTab.webView?.clearMatches()
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close find bar")
                                    }
                                }
                            }
                        }
                    }
                }

                // Content Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    tabs.forEach { tab ->
                        key(tab.id) {
                            val isCurrent = tab.id == activeTab.id
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(if (isCurrent) 1f else 0f)
                                    .alpha(if (isCurrent) 1f else 0f)
                            ) {
                                if (tab.url == START_PAGE_URL) {
                                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                                        BrowserHomeView(
                                            bookmarks = bookmarks,
                                            recentHistory = history,
                                            activeDownload = activeDownload,
                                            clipboardUrl = clipboardHttpUrl,
                                            adBlockStats = adBlockStats,
                                            isPrivate = tab.isPrivate,
                                            onFocusSearch = { openAddressEditor("") },
                                            onOpenUrl = { navigateActiveTab(it) },
                                            onOpenNowTab = onOpenNowTab,
                                            onGrabClipboardUrl = { url -> onOpenAddUrl(url) },
                                            onDeleteBookmark = onDeleteBookmark,
                                            onOpenHistorySheet = { showHistorySheet = true }
                                        )
                                    }
                                } else {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            CookieManager.getInstance().setAcceptCookie(true)
                                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                            val sanitizedMobileUa = cleanMobileUserAgent(
                                                runCatching { WebSettings.getDefaultUserAgent(ctx) }
                                                    .getOrDefault("Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                                            )
                                            tab.defaultMobileUa = sanitizedMobileUa

                                            settings.apply {
                                                javaScriptEnabled = true
                                                domStorageEnabled = true
                                                loadWithOverviewMode = true
                                                useWideViewPort = true
                                                builtInZoomControls = true
                                                displayZoomControls = false
                                                setSupportMultipleWindows(true)
                                                javaScriptCanOpenWindowsAutomatically = false
                                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                                mediaPlaybackRequiresUserGesture = true
                                                userAgentString = if (tab.isDesktopMode) DESKTOP_USER_AGENT else sanitizedMobileUa
                                            }
                                            tab.appliedDesktopMode = tab.isDesktopMode

                                            // Scroll listener hides/shows top & bottom chrome smoothly
                                            setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                                                if (tab.id != latestActiveTabId) return@setOnScrollChangeListener
                                                val delta = scrollY - oldScrollY
                                                if (delta > 28 && scrollY > 120) {
                                                    chromeHidden = true
                                                } else if (delta < -20 || scrollY < 60) {
                                                    chromeHidden = false
                                                }
                                            }

                                            setFindListener { activeOrdinal, count, _ ->
                                                if (tab.id == latestActiveTabId) {
                                                    findActiveMatch = activeOrdinal
                                                    findTotalMatches = count
                                                }
                                            }

                                            setOnLongClickListener {
                                                val result = hitTestResult
                                                val extra = result.extra
                                                val supported = result.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                                                    result.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE ||
                                                    result.type == WebView.HitTestResult.IMAGE_TYPE
                                                if (supported && !extra.isNullOrBlank() && DownloadInterceptor.isHttpUrl(extra)) {
                                                    longPressedUrl = extra
                                                    true
                                                } else {
                                                    false
                                                }
                                            }

                                            setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                                                if (!url.isNullOrBlank()) {
                                                    val captured = DownloadInterceptor.buildCapturedDownload(
                                                        url = url,
                                                        userAgent = userAgent?.ifBlank { settings.userAgentString }
                                                            ?: settings.userAgentString,
                                                        contentDisposition = contentDisposition,
                                                        mimeType = mimeType,
                                                        contentLength = contentLength,
                                                        referer = this.url
                                                    )
                                                    latestOnDownloadCaptured(captured)
                                                }
                                            }

                                            webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    view: WebView?,
                                                    request: WebResourceRequest?
                                                ): Boolean {
                                                    val target = request?.url?.toString() ?: return false
                                                    if (PopupBlocker.isExternalAppScheme(target)) {
                                                        if (latestBlockExternalApps) {
                                                            latestOnExternalAppBlocked()
                                                        } else {
                                                            runCatching {
                                                                ctx.startActivity(
                                                                    Intent(Intent.ACTION_VIEW, Uri.parse(target))
                                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                )
                                                            }
                                                        }
                                                        return true
                                                    }
                                                    if (!DownloadInterceptor.isHttpUrl(target)) return true
                                                    if (latestPopupBlocker && PopupBlocker.isAdOrTrackerUrl(target, isMainFrame = true)) {
                                                        latestOnPopupBlocked()
                                                        return true
                                                    }
                                                    return false
                                                }

                                                override fun shouldInterceptRequest(
                                                    view: WebView?,
                                                    request: WebResourceRequest?
                                                ): WebResourceResponse? {
                                                    val req = request ?: return null
                                                    val reqUrl = req.url?.toString() ?: return null
                                                    val isMain = req.isForMainFrame
                                                    // Thread-safe AtomicReference reads (never Compose state!)
                                                    val currentPageUrl = tab.urlRef.get()
                                                    val pageHost = tab.hostRef.get().ifBlank { null }

                                                    if (!isMain) {
                                                        MediaSniffer.sniffFromUrl(reqUrl, currentPageUrl)?.let { sniffed ->
                                                            view?.post { tab.recordSniffed(sniffed) }
                                                        }
                                                    }

                                                    if (adBlockEngine.isSiteAllowlisted(pageHost)) {
                                                        return super.shouldInterceptRequest(view, request)
                                                    }

                                                    if (isMain && latestPopupBlocker && PopupBlocker.isAdOrTrackerUrl(reqUrl, isMainFrame = true)) {
                                                        latestOnPopupBlocked()
                                                        return PopupBlocker.emptyBlockedResponse()
                                                    }

                                                    if (!isMain && latestAdBlocker) {
                                                        val blockedByList = adBlockEngine.shouldBlockSubresource(reqUrl, pageHost)
                                                        val blockedByBuiltIn = PopupBlocker.isAdOrTrackerUrl(reqUrl, isMainFrame = false)
                                                        if (blockedByList || blockedByBuiltIn) {
                                                            latestOnAdBlocked()
                                                            return PopupBlocker.emptyBlockedResponseForUrl(reqUrl)
                                                        }
                                                    }

                                                    return super.shouldInterceptRequest(view, request)
                                                }

                                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                    super.onPageStarted(view, url, favicon)
                                                    tab.isLoading = true
                                                    tab.errorMessage = null
                                                    tab.errorKind = null
                                                    jsDialog?.result?.cancel()
                                                    jsDialog = null
                                                    if (!url.isNullOrBlank()) {
                                                        if (tab.url != url) tab.sniffedResources.clear()
                                                        tab.syncUrl(url)
                                                        if (tab.id == latestActiveTabId && !latestEditingAddress) {
                                                            addressValue = TextFieldValue(url, TextRange(url.length))
                                                        }
                                                    }
                                                    tab.canGoBack = view?.canGoBack() == true
                                                    tab.canGoForward = view?.canGoForward() == true
                                                    val host = extractHostOrNull(url)
                                                    if (!adBlockEngine.isSiteAllowlisted(host)) {
                                                        if (latestAdBlocker) view?.evaluateJavascript(PopupBlocker.AD_SHIELD_JS, null)
                                                        if (latestPopupBlocker) view?.evaluateJavascript(PopupBlocker.ANTI_POPUP_JS, null)
                                                    }
                                                }

                                                override fun onPageFinished(view: WebView?, url: String?) {
                                                    super.onPageFinished(view, url)
                                                    tab.isLoading = false
                                                    tab.progress = 100
                                                    if (!url.isNullOrBlank()) {
                                                        tab.syncUrl(url)
                                                        if (tab.id == latestActiveTabId && !latestEditingAddress) {
                                                            addressValue = TextFieldValue(url, TextRange(url.length))
                                                        }
                                                    }
                                                    val newTitle = view?.title.orEmpty().ifBlank { tab.url }
                                                    tab.title = newTitle
                                                    tab.canGoBack = view?.canGoBack() == true
                                                    tab.canGoForward = view?.canGoForward() == true
                                                    val host = extractHostOrNull(url)
                                                    if (!adBlockEngine.isSiteAllowlisted(host)) {
                                                        if (latestAdBlocker) view?.evaluateJavascript(PopupBlocker.AD_SHIELD_JS, null)
                                                        if (latestPopupBlocker) view?.evaluateJavascript(PopupBlocker.ANTI_POPUP_JS, null)
                                                    }
                                                    if (!tab.isPrivate && !url.isNullOrBlank()) {
                                                        latestOnRecordHistory(newTitle, url)
                                                        persistNormalTabs()
                                                    }
                                                    view?.postDelayed({ captureSnapshot(tab) }, 250L)
                                                }

                                                override fun onReceivedError(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                    error: WebResourceError?
                                                ) {
                                                    if (request?.isForMainFrame == true) {
                                                        tab.isLoading = false
                                                        tab.errorUrl = request.url?.toString().orEmpty()
                                                        val desc = error?.description?.toString().orEmpty()
                                                        val code = error?.errorCode ?: 0
                                                        tab.errorKind = when {
                                                            code == ERROR_HOST_LOOKUP || desc.contains("INTERNET_DISCONNECTED", true) -> PageErrorKind.OFFLINE
                                                            code == ERROR_TIMEOUT || desc.contains("TIMED_OUT", true) -> PageErrorKind.TIMEOUT
                                                            desc.contains("BLOCKED", true) -> PageErrorKind.BLOCKED
                                                            else -> PageErrorKind.GENERIC
                                                        }
                                                        tab.errorMessage = when (tab.errorKind) {
                                                            PageErrorKind.OFFLINE -> "You appear to be offline or the site couldn't be found."
                                                            PageErrorKind.TIMEOUT -> "The server took too long to respond."
                                                            PageErrorKind.BLOCKED -> "This request was blocked by Shield or the network."
                                                            else -> desc.ifBlank { "Unable to load this page." }
                                                        }
                                                    }
                                                }

                                                override fun onReceivedSslError(
                                                    view: WebView?,
                                                    handler: SslErrorHandler?,
                                                    error: SslError?
                                                ) {
                                                    handler?.cancel()
                                                    tab.isLoading = false
                                                    tab.errorUrl = error?.url ?: tab.url
                                                    tab.errorKind = PageErrorKind.SSL
                                                    tab.errorMessage = "The site's security certificate is invalid or expired. Connection was stopped to protect you."
                                                }
                                            }

                                            webChromeClient = object : WebChromeClient() {
                                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                    tab.progress = newProgress
                                                }

                                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                                    if (!title.isNullOrBlank()) tab.title = title
                                                }

                                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                                    if (view == null) return
                                                    if (customFullscreenView != null) {
                                                        callback?.onCustomViewHidden()
                                                        return
                                                    }
                                                    customFullscreenView = view
                                                    customViewCallback = callback
                                                }

                                                override fun onHideCustomView() {
                                                    exitFullscreen()
                                                }

                                                override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                                    if (result == null) return false
                                                    jsDialog?.result?.cancel()
                                                    jsDialog = JsDialogState(message.orEmpty(), false, result)
                                                    return true
                                                }

                                                override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                                    if (result == null) return false
                                                    jsDialog?.result?.cancel()
                                                    jsDialog = JsDialogState(message.orEmpty(), true, result)
                                                    return true
                                                }

                                                override fun onJsBeforeUnload(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                                    result?.confirm()
                                                    return true
                                                }

                                                override fun onShowFileChooser(
                                                    webView: WebView?,
                                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                                    fileChooserParams: FileChooserParams?
                                                ): Boolean {
                                                    fileUploadCallback?.onReceiveValue(null)
                                                    fileUploadCallback = filePathCallback
                                                    val intent = fileChooserParams?.createIntent() ?: run {
                                                        fileUploadCallback?.onReceiveValue(null)
                                                        fileUploadCallback = null
                                                        return false
                                                    }
                                                    return runCatching {
                                                        fileChooserLauncher.launch(intent)
                                                        true
                                                    }.getOrElse {
                                                        fileUploadCallback?.onReceiveValue(null)
                                                        fileUploadCallback = null
                                                        false
                                                    }
                                                }

                                                override fun onCreateWindow(
                                                    view: WebView?,
                                                    isDialog: Boolean,
                                                    isUserGesture: Boolean,
                                                    resultMsg: Message?
                                                ): Boolean {
                                                    val parent = view ?: return false
                                                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                                    if (!isUserGesture && latestPopupBlocker) {
                                                        latestOnPopupBlocked()
                                                        return false
                                                    }
                                                    val hitUrl = parent.hitTestResult.extra
                                                    if (!hitUrl.isNullOrBlank()) {
                                                        if (PopupBlocker.isExternalAppScheme(hitUrl)) {
                                                            if (latestBlockExternalApps) latestOnExternalAppBlocked()
                                                            else runCatching {
                                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hitUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                            }
                                                            return false
                                                        }
                                                        if (latestPopupBlocker && PopupBlocker.shouldBlockPopup(hitUrl, parent.url, isUserGesture)) {
                                                            latestOnPopupBlocked()
                                                            return false
                                                        }
                                                        if (DownloadInterceptor.isHttpUrl(hitUrl)) {
                                                            createNewTab(hitUrl, isPrivate = tab.isPrivate, switchTo = true)
                                                        }
                                                        return false
                                                    }

                                                    val tempWebView = WebView(parent.context)
                                                    tempWebView.webViewClient = object : WebViewClient() {
                                                        override fun shouldOverrideUrlLoading(tmp: WebView?, req: WebResourceRequest?): Boolean {
                                                            val target = req?.url?.toString()
                                                            if (PopupBlocker.isExternalAppScheme(target)) {
                                                                if (latestBlockExternalApps) latestOnExternalAppBlocked()
                                                                else if (!target.isNullOrBlank()) runCatching {
                                                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                                }
                                                            } else if (latestPopupBlocker && PopupBlocker.shouldBlockPopup(target, parent.url, isUserGesture)) {
                                                                latestOnPopupBlocked()
                                                            } else if (!target.isNullOrBlank() && DownloadInterceptor.isHttpUrl(target)) {
                                                                createNewTab(target, isPrivate = tab.isPrivate, switchTo = true)
                                                            }
                                                            tmp?.post { tmp.stopLoading(); tmp.destroy() }
                                                            return true
                                                        }

                                                        override fun onPageStarted(tmp: WebView?, url: String?, favicon: Bitmap?) {
                                                            tmp?.post { tmp.stopLoading(); tmp.destroy() }
                                                        }
                                                    }
                                                    transport.webView = tempWebView
                                                    resultMsg.sendToTarget()
                                                    return true
                                                }
                                            }

                                            loadUrl(tab.url)
                                            tab.webView = this
                                        }
                                    },
                                    update = { view ->
                                        view.settings.javaScriptCanOpenWindowsAutomatically = !popupBlockerEnabled
                                        if (tab.appliedDesktopMode != tab.isDesktopMode && tab.defaultMobileUa.isNotBlank()) {
                                            tab.appliedDesktopMode = tab.isDesktopMode
                                            view.settings.userAgentString =
                                                if (tab.isDesktopMode) DESKTOP_USER_AGENT else tab.defaultMobileUa
                                            tab.errorMessage = null
                                            tab.errorKind = null
                                            view.reload()
                                        }
                                    },
                                    onRelease = { view ->
                                        view.stopLoading()
                                        if (tab.webView === view) tab.webView = null
                                        view.destroy()
                                    }
                                )

                                // Clear, human-readable Error Interstitial (Offline / Timeout / SSL / Blocked)
                                tab.errorMessage?.let { errMsg ->
                                    val kind = tab.errorKind ?: PageErrorKind.GENERIC
                                    Surface(
                                        color = MaterialTheme.colorScheme.background,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 32.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = when (kind) {
                                                    PageErrorKind.OFFLINE -> Icons.Rounded.WifiOff
                                                    PageErrorKind.SSL -> Icons.Rounded.Shield
                                                    else -> Icons.Rounded.ErrorOutline
                                                },
                                                contentDescription = null,
                                                tint = if (kind == PageErrorKind.SSL) tc.warning else tc.danger,
                                                modifier = Modifier.size(44.dp)
                                            )
                                            Text(
                                                text = when (kind) {
                                                    PageErrorKind.OFFLINE -> "No connection"
                                                    PageErrorKind.TIMEOUT -> "Timed out"
                                                    PageErrorKind.SSL -> "Connection isn't private"
                                                    PageErrorKind.BLOCKED -> "Request blocked"
                                                    PageErrorKind.GENERIC -> "Couldn't load page"
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                modifier = Modifier.padding(top = 14.dp)
                                            )
                                            Text(
                                                text = errMsg,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = tc.textMuted,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(top = 6.dp)
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.padding(top = 20.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        tab.errorMessage = null
                                                        tab.errorKind = null
                                                        tab.syncUrl(START_PAGE_URL)
                                                        tab.title = "New Tab"
                                                    },
                                                    shape = RoundedCornerShape(999.dp)
                                                ) {
                                                    Text("New tab")
                                                }
                                                if (kind != PageErrorKind.SSL) {
                                                    Button(
                                                        onClick = {
                                                            val retry = tab.errorUrl.ifBlank { tab.url }
                                                            tab.errorMessage = null
                                                            tab.errorKind = null
                                                            tab.webView?.loadUrl(retry)
                                                        },
                                                        shape = RoundedCornerShape(999.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                                                    ) {
                                                        Text("Retry", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Volt Grab Chip when sniffer detects real downloadable files!
                val primarySniffed = activeTab.sniffedResources.firstOrNull { !it.isStreamPlaylist }
                    ?: activeTab.sniffedResources.firstOrNull()
                if (primarySniffed != null && !isStartPage && customFullscreenView == null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (primarySniffed.isStreamPlaylist) MaterialTheme.colorScheme.surface else tc.accent,
                        border = if (primarySniffed.isStreamPlaylist) BorderStroke(1.dp, tc.warning) else null,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                            .clickable {
                                if (sniffedCount == 1 && !primarySniffed.isStreamPlaylist) {
                                    val ua = activeTab.webView?.settings?.userAgentString.orEmpty()
                                    onDownloadCaptured(
                                        DownloadInterceptor.buildCapturedDownload(
                                            url = primarySniffed.url,
                                            userAgent = ua,
                                            contentDisposition = null,
                                            mimeType = null,
                                            contentLength = -1L,
                                            referer = primarySniffed.referer
                                        ).copy(suggestedFileName = primarySniffed.fileName)
                                    )
                                } else {
                                    showSnifferSheet = true
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = if (primarySniffed.isStreamPlaylist) tc.warning else tc.onAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (sniffedCount == 1) {
                                    "Grab · ${primarySniffed.fileName}"
                                } else {
                                    "Grab · $sniffedCount files found"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (primarySniffed.isStreamPlaylist) MaterialTheme.colorScheme.onSurface else tc.onAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Slim 48dp Browser Bar (Back, Forward, Share, Tabs [N], Menu) — only on live web pages
            AnimatedVisibility(
                visible = !isStartPage && !chromeHidden && customFullscreenView == null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    var dragAccum by remember { mutableStateOf(0f) }
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .pointerInput(tabs.size, activeTab.id) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragAccum = 0f },
                                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                                        onDragEnd = {
                                            if (tabs.size > 1) {
                                                val idx = tabs.indexOfFirst { it.id == activeTab.id }
                                                if (dragAccum < -90f && idx in 0 until tabs.lastIndex) {
                                                    captureSnapshot(activeTab)
                                                    activeTabId = tabs[idx + 1].id
                                                    persistNormalTabs()
                                                } else if (dragAccum > 90f && idx > 0) {
                                                    captureSnapshot(activeTab)
                                                    activeTabId = tabs[idx - 1].id
                                                    persistNormalTabs()
                                                }
                                            }
                                            dragAccum = 0f
                                        }
                                    )
                                }
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    activeTab.errorMessage = null
                                    activeTab.errorKind = null
                                    activeTab.webView?.goBack()
                                },
                                enabled = activeTab.canGoBack,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                            }

                            IconButton(
                                onClick = {
                                    activeTab.errorMessage = null
                                    activeTab.errorKind = null
                                    activeTab.webView?.goForward()
                                },
                                enabled = activeTab.canGoForward,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward", modifier = Modifier.size(20.dp))
                            }

                            IconButton(
                                onClick = {
                                    if (activeTab.url.startsWith("http")) {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                                            putExtra(Intent.EXTRA_TEXT, activeTab.url)
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(share, "Share link")) }
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share", modifier = Modifier.size(19.dp))
                            }

                            // Tab switcher badge
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable {
                                        captureSnapshot(activeTab)
                                        showTabsOverlay = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (activeTab.isPrivate) tc.privateAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    color = Color.Transparent,
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (tabs.size > 99) "99" else tabs.size.toString(),
                                            style = MaterialTheme.typography.labelSmall.merge(TabularStyle).copy(fontWeight = FontWeight.Bold),
                                            color = if (activeTab.isPrivate) tc.privateAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Clean overflow menu
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", modifier = Modifier.size(20.dp))
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("New tab") },
                                        leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                        onClick = { showOverflowMenu = false; createNewTab(START_PAGE_URL) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("New private tab") },
                                        leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                                        onClick = { showOverflowMenu = false; createNewTab(START_PAGE_URL, isPrivate = true) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Paste link to grab") },
                                        leadingIcon = { Icon(Icons.Rounded.Link, null) },
                                        onClick = { showOverflowMenu = false; onOpenAddUrl("") }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isBookmarked) "Remove bookmark" else "Bookmark") },
                                        leadingIcon = { Icon(if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null) },
                                        onClick = { showOverflowMenu = false; onToggleBookmark(activeTab.title, activeTab.url) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Bookmarks") },
                                        leadingIcon = { Icon(Icons.Rounded.Bookmark, null) },
                                        onClick = { showOverflowMenu = false; showBookmarksSheet = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("History") },
                                        leadingIcon = { Icon(Icons.Rounded.History, null) },
                                        onClick = { showOverflowMenu = false; showHistorySheet = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Find in page") },
                                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                        onClick = { showOverflowMenu = false; showFindBar = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (activeTab.isDesktopMode) "Mobile site" else "Desktop site") },
                                        leadingIcon = { Icon(Icons.Rounded.DesktopWindows, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            val next = !activeTab.isDesktopMode
                                            activeTab.isDesktopMode = next
                                            if (activeFullHost.contains('.')) {
                                                onHostDesktopModeChange(activeFullHost, next)
                                            }
                                            if (!activeTab.isPrivate) persistNormalTabs()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Detected files ($sniffedCount)") },
                                        leadingIcon = { Icon(Icons.Rounded.Bolt, null) },
                                        onClick = { showOverflowMenu = false; showSnifferSheet = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Clear data") },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null) },
                                        onClick = { showOverflowMenu = false; showClearDataDialog = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Settings") },
                                        leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                                        onClick = { showOverflowMenu = false; onOpenSettings() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dedicated Omnibox Editor Overlay (Chrome/Brave style — NEVER collapses on focus change!)
        if (isEditingAddress) {
            LaunchedEffect(Unit) {
                delay(60L)
                runCatching { addressFocusRequester.requestFocus() }
                keyboardController?.show()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .zIndex(20f)
                    .clickable { closeAddressEditor() }
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { closeAddressEditor() },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Cancel address editing",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.85f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 16.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicTextField(
                                        value = addressValue,
                                        onValueChange = { addressValue = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(accent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                        keyboardActions = KeyboardActions(
                                            onGo = { navigateActiveTab(addressValue.text) }
                                        ),
                                        decorationBox = { innerTextField ->
                                            Box(
                                                modifier = Modifier.fillMaxWidth(),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                if (addressValue.text.isEmpty()) {
                                                    Text(
                                                        text = "Search ${searchEngine.label} or enter URL",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = tc.textMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                innerTextField()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(addressFocusRequester)
                                    )

                                    if (addressValue.text.isNotEmpty()) {
                                        IconButton(
                                            onClick = { addressValue = TextFieldValue("") },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear URL",
                                                tint = tc.textMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = {
                                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                                if (pasted.isNotEmpty()) {
                                                    addressValue = TextFieldValue(pasted, TextRange(pasted.length))
                                                }
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentPaste,
                                                contentDescription = "Paste from clipboard",
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Primary Go / Search row
                        val trimmedQuery = addressValue.text.trim()
                        if (trimmedQuery.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clickable { navigateActiveTab(trimmedQuery) }
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (trimmedQuery.contains('.') && !trimmedQuery.contains(' ')) {
                                        "Go to $trimmedQuery"
                                    } else {
                                        "Search \"$trimmedQuery\" on ${searchEngine.label}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Autocomplete suggestions from Bookmarks + History
                        if (suggestions.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            suggestions.forEachIndexed { idx, (title, url, isBm) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .clickable { navigateActiveTab(url) }
                                        .padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isBm) Icons.Rounded.Bookmark else Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = if (isBm) accent else tc.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = cleanHost(url),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tc.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (idx < suggestions.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // HTML5 Fullscreen Video Overlay
        customFullscreenView?.let { fsView ->
            AndroidView(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(fsView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    }
                },
                onRelease = { container -> container.removeAllViews() }
            )
        }
        }
    }

    // Long-press link options (shows host clearly + Download, New tab, Copy, Share)
    longPressedUrl?.let { targetUrl ->
        AlertDialog(
            onDismissRequest = { longPressedUrl = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(cleanHost(targetUrl), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Text(
                    text = targetUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.textMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ua = activeTab.webView?.settings?.userAgentString.orEmpty()
                        val referer = activeTab.url.takeIf { it.startsWith("http") }
                        longPressedUrl = null
                        onDownloadCaptured(
                            DownloadInterceptor.buildCapturedDownload(
                                url = targetUrl,
                                userAgent = ua,
                                contentDisposition = null,
                                mimeType = null,
                                contentLength = -1L,
                                referer = referer
                            )
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                ) {
                    Text("Grab", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = {
                        longPressedUrl = null
                        createNewTab(targetUrl, isPrivate = activeTab.isPrivate, switchTo = true)
                    }) { Text("New tab") }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(targetUrl))
                        longPressedUrl = null
                        onShowMessage("Link copied")
                    }) { Text("Copy") }
                }
            }
        )
    }

    // JS Alert / Confirm dialog
    jsDialog?.let { activeDialog ->
        AlertDialog(
            onDismissRequest = { activeDialog.result.cancel(); jsDialog = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(activeHost, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = { Text(activeDialog.message) },
            confirmButton = {
                TextButton(onClick = { activeDialog.result.confirm(); jsDialog = null }) {
                    Text("OK", color = tc.accent)
                }
            },
            dismissButton = if (activeDialog.isConfirm) {
                { TextButton(onClick = { activeDialog.result.cancel(); jsDialog = null }) { Text("Cancel") } }
            } else null
        )
    }

    if (showClearDataDialog) {
        ClearBrowsingDataDialog(
            activeHost = activeFullHost.takeIf { it.contains('.') },
            onClearThisSite = { host ->
                onClearSiteData(host)
                activeTab.webView?.reload()
            },
            onClearEverything = {
                tabs.forEach { it.webView?.clearCache(true) }
                onClearAllBrowsingData()
            },
            onDismiss = { showClearDataDialog = false }
        )
    }

    if (showShieldSheet) {
        ShieldBottomSheet(
            activeHost = activeHost,
            isSiteAllowlisted = isSiteAllowlisted,
            anyShieldActive = anyShieldActive,
            adBlockerEnabled = adBlockerEnabled,
            popupBlockerEnabled = popupBlockerEnabled,
            blockExternalApps = blockExternalApps,
            isDesktopMode = activeTab.isDesktopMode,
            blockedAdsCount = blockedAdsCount,
            blockedPopupsCount = blockedPopupsCount,
            blockedAppsCount = blockedAppsCount,
            adBlockStats = adBlockStats,
            onToggleSiteShield = { allowlisted ->
                adBlockEngine.setSiteAllowlisted(activeFullHost, allowlisted)
                siteAllowlistVersion[activeFullHost] = allowlisted
                activeTab.webView?.reload()
            },
            onAdBlockerChange = onAdBlockerChange,
            onPopupBlockerChange = onPopupBlockerChange,
            onBlockExternalAppsChange = onBlockExternalAppsChange,
            onDesktopModeChange = { next ->
                activeTab.isDesktopMode = next
                if (activeFullHost.contains('.')) {
                    onHostDesktopModeChange(activeFullHost, next)
                }
                if (!activeTab.isPrivate) persistNormalTabs()
            },
            onUpdateAdBlockLists = onUpdateAdBlockLists,
            onDismiss = { showShieldSheet = false }
        )
    }

    if (showTabsOverlay) {
        // Trigger recomposition when snapshotVersion updates
        @Suppress("UNUSED_EXPRESSION")
        snapshotVersion
        TabsGridOverlay(
            tabs = tabs.map {
                TabSummary(
                    id = it.id,
                    title = it.title,
                    url = it.url,
                    isLoading = it.isLoading,
                    isPrivate = it.isPrivate,
                    snapshot = snapshotCache.get(it.id)
                )
            },
            activeTabId = activeTab.id,
            recentlyClosedTitle = recentlyClosedTab?.second?.title,
            onSelectTab = { newId ->
                activeTabId = newId
                chromeHidden = false
                persistNormalTabs()
            },
            onCloseTab = { closeTab(it) },
            onUndoCloseTab = { undoCloseTab() },
            onCloseAllInLane = { closeAllInLane(it) },
            onNewTab = { isPrivate -> createNewTab(START_PAGE_URL, isPrivate = isPrivate, switchTo = true) },
            onDismiss = { showTabsOverlay = false }
        )
    }

    if (showSnifferSheet) {
        SnifferBottomSheet(
            resources = activeTab.sniffedResources.toList(),
            onDownload = { resource ->
                if (resource.isStreamPlaylist) {
                    clipboard.setText(AnnotatedString(resource.url))
                    onShowMessage("Stream playlist URL copied")
                } else {
                    val ua = activeTab.webView?.settings?.userAgentString.orEmpty()
                    onDownloadCaptured(
                        DownloadInterceptor.buildCapturedDownload(
                            url = resource.url,
                            userAgent = ua,
                            contentDisposition = null,
                            mimeType = null,
                            contentLength = -1L,
                            referer = resource.referer
                        ).copy(suggestedFileName = resource.fileName)
                    )
                }
            },
            onClear = { activeTab.sniffedResources.clear() },
            onDismiss = { showSnifferSheet = false }
        )
    }

    if (showBookmarksSheet) {
        BookmarksBottomSheet(
            bookmarks = bookmarks,
            onOpenUrl = { navigateActiveTab(it) },
            onDeleteBookmark = onDeleteBookmark,
            onDismiss = { showBookmarksSheet = false }
        )
    }

    if (showHistorySheet) {
        HistoryBottomSheet(
            history = history,
            onOpenUrl = { navigateActiveTab(it) },
            onClearHistory = onClearHistory,
            onDismiss = { showHistorySheet = false }
        )
    }
}

private fun extractHostOrNull(url: String?): String? {
    if (url.isNullOrBlank() || url.startsWith("turbodm://")) return null
    return runCatching { Uri.parse(url).host }.getOrNull()
}

private fun cleanMobileUserAgent(rawUa: String): String {
    return rawUa
        .replace("; wv)", ")")
        .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

private fun resolveUrlOrSearch(input: String, engine: SearchEngine): String {
    if (input.startsWith("http://", ignoreCase = true) || input.startsWith("https://", ignoreCase = true)) {
        return input
    }
    val hasSpaces = input.contains(' ')
    val looksLikeDomain = !hasSpaces && input.contains('.') && !input.endsWith('.')
    return if (looksLikeDomain) {
        "https://$input"
    } else {
        "${engine.searchUrlPrefix}${Uri.encode(input)}"
    }
}
