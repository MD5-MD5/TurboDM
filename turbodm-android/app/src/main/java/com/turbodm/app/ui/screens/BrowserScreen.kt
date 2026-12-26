package com.turbodm.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Message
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
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.turbodm.app.browser.AdBlockEngine
import com.turbodm.app.browser.AdBlockStats
import com.turbodm.app.browser.DownloadInterceptor
import com.turbodm.app.browser.MediaSniffer
import com.turbodm.app.browser.PopupBlocker
import com.turbodm.app.browser.SniffedResource
import com.turbodm.app.data.db.BookmarkEntity
import com.turbodm.app.data.model.CapturedDownload

private const val START_PAGE_URL = "turbodm://home"
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private class BrowserTabState(
    val id: Long,
    initialUrl: String
) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf(if (initialUrl == START_PAGE_URL) "New Tab" else initialUrl)
    var progress by mutableIntStateOf(0)
    var isLoading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var errorUrl by mutableStateOf("")
    var webView: WebView? = null
    var appliedDesktopMode: Boolean = false
    var defaultMobileUa: String = ""
    val sniffedResources = mutableStateListOf<SniffedResource>()

    fun recordSniffed(resource: SniffedResource) {
        if (sniffedResources.none { it.url == resource.url }) {
            sniffedResources.add(0, resource)
            if (sniffedResources.size > 40) {
                sniffedResources.removeAt(sniffedResources.lastIndex)
            }
        }
    }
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
    blockedAdsCount: Int,
    blockedPopupsCount: Int,
    blockedAppsCount: Int,
    bookmarks: List<BookmarkEntity>,
    pendingExternalUrl: String?,
    onConsumePendingExternalUrl: () -> Unit,
    onDownloadCaptured: (CapturedDownload) -> Unit,
    onOpenAddUrl: () -> Unit,
    onAdBlocked: () -> Unit,
    onPopupBlocked: () -> Unit,
    onExternalAppBlocked: () -> Unit,
    onPopupBlockerChange: (Boolean) -> Unit,
    onAdBlockerChange: (Boolean) -> Unit,
    onBlockExternalAppsChange: (Boolean) -> Unit,
    onUpdateAdBlockLists: () -> Unit,
    onClearBrowsingData: () -> Unit,
    onToggleBookmark: (title: String, url: String) -> Unit,
    onDeleteBookmark: (id: Long) -> Unit,
    onOpenSettings: () -> Unit,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current

    var nextTabId by remember { mutableLongStateOf(2L) }
    val tabs = remember { mutableStateListOf(BrowserTabState(1L, START_PAGE_URL)) }
    var activeTabId by remember { mutableLongStateOf(1L) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    var addressInput by remember { mutableStateOf("") }
    var isAddressFocused by remember { mutableStateOf(false) }
    var isDesktopMode by remember { mutableStateOf(false) }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var showTabsSheet by remember { mutableStateOf(false) }
    var showSnifferSheet by remember { mutableStateOf(false) }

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
    val latestAddressFocused by rememberUpdatedState(isAddressFocused)
    val latestActiveTabId by rememberUpdatedState(activeTabId)
    val latestOnDownloadCaptured by rememberUpdatedState(onDownloadCaptured)
    val latestOnAdBlocked by rememberUpdatedState(onAdBlocked)
    val latestOnPopupBlocked by rememberUpdatedState(onPopupBlocked)
    val latestOnExternalAppBlocked by rememberUpdatedState(onExternalAppBlocked)

    val activeHost = remember(activeTab.url) {
        if (activeTab.url == START_PAGE_URL) {
            "Start Page"
        } else {
            runCatching { Uri.parse(activeTab.url).host }.getOrNull().orEmpty().ifBlank { "Browser" }
        }
    }
    val isSiteAllowlisted = siteAllowlistVersion[activeHost] ?: adBlockEngine.isSiteAllowlisted(activeHost)
    val isBookmarked = remember(bookmarks, activeTab.url) {
        bookmarks.any { it.url == activeTab.url }
    }
    val anyShieldActive = adBlockerEnabled || popupBlockerEnabled || blockExternalApps
    val totalBlockedCount = blockedAdsCount + blockedPopupsCount + blockedAppsCount
    val sniffedCount = activeTab.sniffedResources.size

    LaunchedEffect(activeTab.id, activeTab.url, isAddressFocused) {
        if (!isAddressFocused) {
            addressInput = if (activeTab.url == START_PAGE_URL) "" else activeTab.url
        }
    }

    fun exitFullscreen() {
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        customFullscreenView = null
    }

    fun createNewTab(url: String, switchTo: Boolean = true): BrowserTabState {
        val newTab = BrowserTabState(nextTabId++, url)
        tabs.add(newTab)
        if (switchTo) {
            activeTabId = newTab.id
        }
        return newTab
    }

    fun closeTab(id: Long) {
        val idx = tabs.indexOfFirst { it.id == id }
        if (idx == -1) return
        val removed = tabs.removeAt(idx)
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
    }

    fun navigateActiveTab(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val resolved = resolveUrlOrSearch(trimmed)
        val wasStartPage = activeTab.url == START_PAGE_URL
        activeTab.errorMessage = null
        activeTab.url = resolved
        activeTab.title = resolved
        activeTab.sniffedResources.clear()
        addressInput = resolved
        focusManager.clearFocus()
        if (!wasStartPage) {
            activeTab.webView?.loadUrl(resolved)
        }
    }

    LaunchedEffect(pendingExternalUrl) {
        if (!pendingExternalUrl.isNullOrBlank()) {
            navigateActiveTab(pendingExternalUrl)
            onConsumePendingExternalUrl()
        }
    }

    BackHandler(enabled = isVisible && (showFindBar || customFullscreenView != null || activeTab.canGoBack || activeTab.url != START_PAGE_URL)) {
        when {
            customFullscreenView != null -> exitFullscreen()
            showFindBar -> {
                showFindBar = false
                findQuery = ""
                activeTab.webView?.clearMatches()
            }
            activeTab.canGoBack -> {
                activeTab.errorMessage = null
                activeTab.webView?.goBack()
            }
            activeTab.url != START_PAGE_URL -> {
                activeTab.url = START_PAGE_URL
                activeTab.title = "New Tab"
                activeTab.isLoading = false
                activeTab.errorMessage = null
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

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Address Bar
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Shield Button
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier
                                        .clickable { showShieldSheet = true }
                                        .padding(horizontal = 2.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = "TurboDM Shield ($totalBlockedCount blocked)",
                                        tint = if (anyShieldActive && !isSiteAllowlisted) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (anyShieldActive && totalBlockedCount > 0) {
                                        Text(
                                            text = if (totalBlockedCount > 99) "99+" else totalBlockedCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                BasicTextField(
                                    value = addressInput,
                                    onValueChange = { addressInput = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(onGo = { navigateActiveTab(addressInput) }),
                                    decorationBox = { innerTextField ->
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (addressInput.isEmpty()) {
                                                Text(
                                                    text = "Search or enter URL",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            innerTextField()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusChanged { isAddressFocused = it.isFocused }
                                )

                                if (addressInput.isNotEmpty() && isAddressFocused) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear address",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { addressInput = "" }
                                    )
                                }
                            }
                        }

                        // Media & File Sniffer Button (1DM / IDM style)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { showSnifferSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Detected files ($sniffedCount)",
                                tint = if (sniffedCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(21.dp)
                            )
                            if (sniffedCount > 0) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 2.dp, end = 1.dp)
                                ) {
                                    Text(
                                        text = if (sniffedCount > 9) "9+" else sniffedCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }

                        // Overflow Menu
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Browser menu",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Paste URL to download") },
                                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenAddUrl()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isBookmarked) "Remove bookmark" else "Bookmark page") },
                                    leadingIcon = {
                                        Icon(
                                            if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleBookmark(activeTab.title, activeTab.url)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Bookmarks") },
                                    leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showBookmarksSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Find in page") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showFindBar = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isDesktopMode) "Mobile site" else "Desktop site") },
                                    leadingIcon = { Icon(Icons.Rounded.DesktopWindows, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        isDesktopMode = !isDesktopMode
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy link") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (activeTab.url.startsWith("http")) {
                                            clipboard.setText(AnnotatedString(activeTab.url))
                                            Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share page") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (activeTab.url.startsWith("http")) {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                                                putExtra(Intent.EXTRA_TEXT, activeTab.url)
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(shareIntent, "Share link"))
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Clear cookies & cache") },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        tabs.forEach { it.webView?.clearCache(true) }
                                        onClearBrowsingData()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenSettings()
                                    }
                                )
                            }
                        }
                    }

                    // Find in Page bar
                    if (showFindBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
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
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (findQuery.isNotEmpty()) {
                                        Text(
                                            text = if (findTotalMatches > 0) "${findActiveMatch + 1}/$findTotalMatches" else "0/0",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { activeTab.webView?.findNext(false) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
                            }
                            IconButton(
                                onClick = { activeTab.webView?.findNext(true) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
                            }
                            IconButton(
                                onClick = {
                                    showFindBar = false
                                    findQuery = ""
                                    activeTab.webView?.clearMatches()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close find")
                            }
                        }
                    }

                    if (activeTab.isLoading && activeTab.url != START_PAGE_URL) {
                        LinearProgressIndicator(
                            progress = { (activeTab.progress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            // Active Tabs Container (keeps every open WebView alive cleanly)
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
                                BrowserHomeView(
                                    bookmarks = bookmarks,
                                    adBlockStats = adBlockStats,
                                    onOpenUrl = { url -> navigateActiveTab(url) },
                                    onOpenAddUrl = onOpenAddUrl,
                                    onDeleteBookmark = onDeleteBookmark
                                )
                            } else {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            CookieManager.getInstance().setAcceptCookie(true)
                                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                            val sanitizedMobileUa = cleanMobileUserAgent(
                                                runCatching { WebSettings.getDefaultUserAgent(ctx) }
                                                    .getOrDefault(settings.userAgentString)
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
                                                userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else sanitizedMobileUa
                                            }
                                            tab.appliedDesktopMode = isDesktopMode

                                            setFindListener { activeOrdinal, count, _ ->
                                                if (tab.id == latestActiveTabId) {
                                                    findActiveMatch = activeOrdinal
                                                    findTotalMatches = count
                                                }
                                            }

                                            // Long-press any link or image to download with TurboDM or open in a new tab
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

                                            // Real server-initiated download capture (after cookies, timers & Cloudflare)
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

                                                    if (!DownloadInterceptor.isHttpUrl(target)) {
                                                        return true
                                                    }

                                                    if (latestPopupBlocker && PopupBlocker.isAdOrTrackerUrl(target, isMainFrame = true)) {
                                                        latestOnPopupBlocked()
                                                        return true
                                                    }

                                                    // Let normal download links OPEN in WebView so HTML countdown pages,
                                                    // Cloudflare checks, and redirects succeed and trigger setDownloadListener.
                                                    return false
                                                }

                                                override fun shouldInterceptRequest(
                                                    view: WebView?,
                                                    request: WebResourceRequest?
                                                ): WebResourceResponse? {
                                                    val req = request ?: return null
                                                    val reqUrl = req.url?.toString() ?: return null
                                                    val isMain = req.isForMainFrame
                                                    val pageHost = runCatching { Uri.parse(tab.url).host }.getOrNull()

                                                    // Sniff downloadable media/files for the 1DM-style grabber badge
                                                    if (!isMain) {
                                                        MediaSniffer.sniffFromUrl(reqUrl, tab.url)?.let { sniffed ->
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
                                                        val blockedByOpenSourceList = adBlockEngine.shouldBlockSubresource(reqUrl, pageHost)
                                                        val blockedByBuiltIn = PopupBlocker.isAdOrTrackerUrl(reqUrl, isMainFrame = false)
                                                        if (blockedByOpenSourceList || blockedByBuiltIn) {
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
                                                    jsDialog?.result?.cancel()
                                                    jsDialog = null
                                                    if (!url.isNullOrBlank()) {
                                                        if (tab.url != url) {
                                                            tab.sniffedResources.clear()
                                                        }
                                                        tab.url = url
                                                        if (tab.id == latestActiveTabId && !latestAddressFocused) {
                                                            addressInput = url
                                                        }
                                                    }
                                                    tab.canGoBack = view?.canGoBack() == true
                                                    tab.canGoForward = view?.canGoForward() == true
                                                    val host = runCatching { Uri.parse(url).host }.getOrNull()
                                                    if (!adBlockEngine.isSiteAllowlisted(host)) {
                                                        if (latestAdBlocker) {
                                                            view?.evaluateJavascript(PopupBlocker.AD_SHIELD_JS, null)
                                                        }
                                                        if (latestPopupBlocker) {
                                                            view?.evaluateJavascript(PopupBlocker.ANTI_POPUP_JS, null)
                                                        }
                                                    }
                                                }

                                                override fun onPageFinished(view: WebView?, url: String?) {
                                                    super.onPageFinished(view, url)
                                                    tab.isLoading = false
                                                    tab.progress = 100
                                                    if (!url.isNullOrBlank()) {
                                                        tab.url = url
                                                        if (tab.id == latestActiveTabId && !latestAddressFocused) {
                                                            addressInput = url
                                                        }
                                                    }
                                                    tab.title = view?.title.orEmpty().ifBlank { tab.url }
                                                    tab.canGoBack = view?.canGoBack() == true
                                                    tab.canGoForward = view?.canGoForward() == true
                                                    val host = runCatching { Uri.parse(url).host }.getOrNull()
                                                    if (!adBlockEngine.isSiteAllowlisted(host)) {
                                                        if (latestAdBlocker) {
                                                            view?.evaluateJavascript(PopupBlocker.AD_SHIELD_JS, null)
                                                        }
                                                        if (latestPopupBlocker) {
                                                            view?.evaluateJavascript(PopupBlocker.ANTI_POPUP_JS, null)
                                                        }
                                                    }
                                                }

                                                override fun onReceivedError(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                    error: WebResourceError?
                                                ) {
                                                    if (request?.isForMainFrame == true) {
                                                        tab.isLoading = false
                                                        tab.errorUrl = request.url?.toString().orEmpty()
                                                        tab.errorMessage = error?.description?.toString().orEmpty()
                                                            .ifBlank { "Unable to reach this page." }
                                                    }
                                                }

                                                override fun onReceivedSslError(
                                                    view: WebView?,
                                                    handler: SslErrorHandler?,
                                                    error: SslError?
                                                ) {
                                                    handler?.cancel()
                                                    tab.isLoading = false
                                                    Toast.makeText(
                                                        ctx,
                                                        "Blocked insecure connection (invalid SSL certificate).",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }

                                            webChromeClient = object : WebChromeClient() {
                                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                    tab.progress = newProgress
                                                }

                                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                                    if (!title.isNullOrBlank()) {
                                                        tab.title = title
                                                    }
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

                                                override fun onJsAlert(
                                                    view: WebView?,
                                                    url: String?,
                                                    message: String?,
                                                    result: JsResult?
                                                ): Boolean {
                                                    if (result == null) return false
                                                    jsDialog?.result?.cancel()
                                                    jsDialog = JsDialogState(message.orEmpty(), isConfirm = false, result = result)
                                                    return true
                                                }

                                                override fun onJsConfirm(
                                                    view: WebView?,
                                                    url: String?,
                                                    message: String?,
                                                    result: JsResult?
                                                ): Boolean {
                                                    if (result == null) return false
                                                    jsDialog?.result?.cancel()
                                                    jsDialog = JsDialogState(message.orEmpty(), isConfirm = true, result = result)
                                                    return true
                                                }

                                                override fun onJsBeforeUnload(
                                                    view: WebView?,
                                                    url: String?,
                                                    message: String?,
                                                    result: JsResult?
                                                ): Boolean {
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

                                                    // Fast path if WebView already knows the clicked link URL
                                                    val hitUrl = parent.hitTestResult.extra
                                                    if (!hitUrl.isNullOrBlank()) {
                                                        if (PopupBlocker.isExternalAppScheme(hitUrl)) {
                                                            if (latestBlockExternalApps) {
                                                                latestOnExternalAppBlocked()
                                                            } else {
                                                                runCatching {
                                                                    ctx.startActivity(
                                                                        Intent(Intent.ACTION_VIEW, Uri.parse(hitUrl))
                                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                    )
                                                                }
                                                            }
                                                            return false
                                                        }
                                                        if (latestPopupBlocker && PopupBlocker.shouldBlockPopup(hitUrl, parent.url, isUserGesture)) {
                                                            latestOnPopupBlocked()
                                                            return false
                                                        }
                                                        if (DownloadInterceptor.isHttpUrl(hitUrl)) {
                                                            createNewTab(hitUrl, switchTo = true)
                                                        }
                                                        return false
                                                    }

                                                    // Inspect JS-opened target URL in a short-lived WebView
                                                    val tempWebView = WebView(parent.context)
                                                    tempWebView.webViewClient = object : WebViewClient() {
                                                        override fun shouldOverrideUrlLoading(
                                                            tmp: WebView?,
                                                            req: WebResourceRequest?
                                                        ): Boolean {
                                                            val target = req?.url?.toString()
                                                            if (PopupBlocker.isExternalAppScheme(target)) {
                                                                if (latestBlockExternalApps) {
                                                                    latestOnExternalAppBlocked()
                                                                } else if (!target.isNullOrBlank()) {
                                                                    runCatching {
                                                                        ctx.startActivity(
                                                                            Intent(Intent.ACTION_VIEW, Uri.parse(target))
                                                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                        )
                                                                    }
                                                                }
                                                            } else if (latestPopupBlocker && PopupBlocker.shouldBlockPopup(target, parent.url, isUserGesture)) {
                                                                latestOnPopupBlocked()
                                                            } else if (!target.isNullOrBlank() && DownloadInterceptor.isHttpUrl(target)) {
                                                                createNewTab(target, switchTo = true)
                                                            }
                                                            tmp?.post {
                                                                tmp.stopLoading()
                                                                tmp.destroy()
                                                            }
                                                            return true
                                                        }

                                                        override fun onPageStarted(tmp: WebView?, url: String?, favicon: Bitmap?) {
                                                            tmp?.post {
                                                                tmp.stopLoading()
                                                                tmp.destroy()
                                                            }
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
                                        if (tab.appliedDesktopMode != isDesktopMode && tab.defaultMobileUa.isNotBlank()) {
                                            tab.appliedDesktopMode = isDesktopMode
                                            view.settings.userAgentString =
                                                if (isDesktopMode) DESKTOP_USER_AGENT else tab.defaultMobileUa
                                            tab.errorMessage = null
                                            view.reload()
                                        }
                                    },
                                    onRelease = { view ->
                                        view.stopLoading()
                                        if (tab.webView === view) {
                                            tab.webView = null
                                        }
                                        view.destroy()
                                    }
                                )

                                // Error Overlay with Retry
                                tab.errorMessage?.let { errMsg ->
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
                                                imageVector = Icons.Rounded.ErrorOutline,
                                                contentDescription = "Page failed to load",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(48.dp)
                                            )
                                            Text(
                                                text = "Page could not load",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier.padding(top = 16.dp)
                                            )
                                            Text(
                                                text = errMsg,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(top = 6.dp)
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.padding(top = 20.dp)
                                            ) {
                                                OutlinedButton(onClick = {
                                                    tab.errorMessage = null
                                                    tab.url = START_PAGE_URL
                                                    tab.title = "New Tab"
                                                }) {
                                                    Text("Home")
                                                }
                                                Button(onClick = {
                                                    val retry = tab.errorUrl.ifBlank { tab.url }
                                                    tab.errorMessage = null
                                                    tab.webView?.loadUrl(retry)
                                                }) {
                                                    Text("Retry")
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

            // Bottom Mobile Browser Navigation Strip (Back, Forward, Home, Tabs [N], Reload/Stop)
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                activeTab.errorMessage = null
                                activeTab.webView?.goBack()
                            },
                            enabled = activeTab.canGoBack,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = {
                                activeTab.errorMessage = null
                                activeTab.webView?.goForward()
                            },
                            enabled = activeTab.canGoForward,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward", modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = {
                                activeTab.errorMessage = null
                                activeTab.url = START_PAGE_URL
                                activeTab.title = "New Tab"
                                activeTab.isLoading = false
                                addressInput = ""
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = "Home", modifier = Modifier.size(20.dp))
                        }

                        // Tab Switcher Badge [N]
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { showTabsSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant),
                                color = Color.Transparent,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (tabs.size > 99) "99" else tabs.size.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                if (activeTab.url == START_PAGE_URL) return@IconButton
                                if (activeTab.isLoading) {
                                    activeTab.webView?.stopLoading()
                                } else {
                                    activeTab.errorMessage = null
                                    activeTab.webView?.reload()
                                }
                            },
                            enabled = activeTab.url != START_PAGE_URL,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = if (activeTab.isLoading) "Stop" else "Reload",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // HTML5 Fullscreen Video Overlay
        customFullscreenView?.let { fsView ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                onRelease = { container ->
                    container.removeAllViews()
                }
            )
        }
    }

    // Long-press link / image menu (explicitly download ANY link with TurboDM!)
    longPressedUrl?.let { targetUrl ->
        AlertDialog(
            onDismissRequest = { longPressedUrl = null },
            title = { Text("Link Options") },
            text = {
                Text(
                    text = targetUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            },
            confirmButton = {
                Button(onClick = {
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
                }) {
                    Text("Download")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        longPressedUrl = null
                        createNewTab(targetUrl, switchTo = true)
                    }) {
                        Text("New Tab")
                    }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(targetUrl))
                        longPressedUrl = null
                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Copy")
                    }
                }
            }
        )
    }

    // JS Alert / Confirm Dialog
    jsDialog?.let { activeDialog ->
        AlertDialog(
            onDismissRequest = {
                activeDialog.result.cancel()
                jsDialog = null
            },
            title = { Text(activeHost, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = { Text(activeDialog.message) },
            confirmButton = {
                TextButton(onClick = {
                    activeDialog.result.confirm()
                    jsDialog = null
                }) {
                    Text("OK")
                }
            },
            dismissButton = if (activeDialog.isConfirm) {
                {
                    TextButton(onClick = {
                        activeDialog.result.cancel()
                        jsDialog = null
                    }) {
                        Text("Cancel")
                    }
                }
            } else {
                null
            }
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
            isDesktopMode = isDesktopMode,
            blockedAdsCount = blockedAdsCount,
            blockedPopupsCount = blockedPopupsCount,
            blockedAppsCount = blockedAppsCount,
            adBlockStats = adBlockStats,
            onToggleSiteShield = { allowlisted ->
                adBlockEngine.setSiteAllowlisted(activeHost, allowlisted)
                siteAllowlistVersion[activeHost] = allowlisted
                activeTab.webView?.reload()
            },
            onAdBlockerChange = onAdBlockerChange,
            onPopupBlockerChange = onPopupBlockerChange,
            onBlockExternalAppsChange = onBlockExternalAppsChange,
            onDesktopModeChange = { isDesktopMode = it },
            onUpdateAdBlockLists = onUpdateAdBlockLists,
            onDismiss = { showShieldSheet = false }
        )
    }

    if (showTabsSheet) {
        TabsBottomSheet(
            tabs = tabs.map { TabSummary(it.id, it.title, it.url, it.isLoading) },
            activeTabId = activeTab.id,
            onSelectTab = { activeTabId = it },
            onCloseTab = { closeTab(it) },
            onNewTab = { createNewTab(START_PAGE_URL, switchTo = true) },
            onDismiss = { showTabsSheet = false }
        )
    }

    if (showSnifferSheet) {
        SnifferBottomSheet(
            resources = activeTab.sniffedResources.toList(),
            onDownload = { resource ->
                val ua = activeTab.webView?.settings?.userAgentString.orEmpty()
                val captured = DownloadInterceptor.buildCapturedDownload(
                    url = resource.url,
                    userAgent = ua,
                    contentDisposition = null,
                    mimeType = null,
                    contentLength = -1L,
                    referer = resource.referer
                ).copy(suggestedFileName = resource.fileName)
                onDownloadCaptured(captured)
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
}

private fun cleanMobileUserAgent(rawUa: String): String {
    return rawUa
        .replace("; wv)", ")")
        .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

private fun resolveUrlOrSearch(input: String): String {
    if (input.startsWith("http://", ignoreCase = true) || input.startsWith("https://", ignoreCase = true)) {
        return input
    }
    val hasSpaces = input.contains(' ')
    val looksLikeDomain = !hasSpaces && input.contains('.') && !input.endsWith('.')
    return if (looksLikeDomain) {
        "https://$input"
    } else {
        "https://www.google.com/search?q=${Uri.encode(input)}"
    }
}
