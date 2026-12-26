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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.turbodm.app.browser.DownloadInterceptor
import com.turbodm.app.browser.PopupBlocker
import com.turbodm.app.data.db.BookmarkEntity
import com.turbodm.app.data.model.CapturedDownload

private const val HOME_URL = "https://www.google.com"
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private data class BrowserErrorState(
    val url: String,
    val description: String
)

private data class JsDialogState(
    val message: String,
    val isConfirm: Boolean,
    val result: JsResult
)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    popupBlockerEnabled: Boolean,
    adBlockerEnabled: Boolean,
    blockExternalApps: Boolean,
    blockedAdsCount: Int,
    blockedPopupsCount: Int,
    blockedAppsCount: Int,
    bookmarks: List<BookmarkEntity>,
    onDownloadCaptured: (CapturedDownload) -> Unit,
    onAdBlocked: () -> Unit,
    onPopupBlocked: () -> Unit,
    onExternalAppBlocked: () -> Unit,
    onPopupBlockerChange: (Boolean) -> Unit,
    onAdBlockerChange: (Boolean) -> Unit,
    onBlockExternalAppsChange: (Boolean) -> Unit,
    onToggleBookmark: (title: String, url: String) -> Unit,
    onDeleteBookmark: (id: Long) -> Unit,
    onOpenSettings: () -> Unit,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(HOME_URL) }
    var addressInput by remember { mutableStateOf(HOME_URL) }
    var isAddressFocused by remember { mutableStateOf(false) }
    var pageTitle by remember { mutableStateOf("Google") }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isDesktopMode by remember { mutableStateOf(false) }
    var appliedDesktopMode by remember { mutableStateOf(false) }
    var defaultMobileUa by remember { mutableStateOf("") }
    var pageError by remember { mutableStateOf<BrowserErrorState?>(null) }

    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }

    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    var jsDialog by remember { mutableStateOf<JsDialogState?>(null) }
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = fileUploadCallback
        fileUploadCallback = null
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        callback?.onReceiveValue(uris)
    }

    val isBookmarked = remember(bookmarks, currentUrl) {
        bookmarks.any { it.url == currentUrl }
    }
    val anyShieldActive = adBlockerEnabled || popupBlockerEnabled || blockExternalApps
    val totalBlockedCount = blockedAdsCount + blockedPopupsCount + blockedAppsCount
    val activeHost = remember(currentUrl) {
        runCatching { Uri.parse(currentUrl).host }.getOrNull().orEmpty().ifBlank { "Browser" }
    }

    val latestPopupBlocker by rememberUpdatedState(popupBlockerEnabled)
    val latestAdBlocker by rememberUpdatedState(adBlockerEnabled)
    val latestBlockExternalApps by rememberUpdatedState(blockExternalApps)
    val latestAddressFocused by rememberUpdatedState(isAddressFocused)
    val latestOnDownloadCaptured by rememberUpdatedState(onDownloadCaptured)
    val latestOnAdBlocked by rememberUpdatedState(onAdBlocked)
    val latestOnPopupBlocked by rememberUpdatedState(onPopupBlocked)
    val latestOnExternalAppBlocked by rememberUpdatedState(onExternalAppBlocked)

    fun exitFullscreen() {
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        customFullscreenView = null
    }

    fun navigateTo(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val resolved = resolveUrlOrSearch(trimmed)
        pageError = null
        addressInput = resolved
        focusManager.clearFocus()
        webViewRef?.loadUrl(resolved)
    }

    BackHandler(enabled = isVisible && (customFullscreenView != null || canGoBack)) {
        if (customFullscreenView != null) {
            exitFullscreen()
        } else {
            pageError = null
            webViewRef?.goBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            fileUploadCallback?.onReceiveValue(null)
            fileUploadCallback = null
            jsDialog?.result?.cancel()
            jsDialog = null
            exitFullscreen()
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Address Bar Row
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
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
                                // Tappable Shield button (opens Brave-style Shield sheet)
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
                                        tint = if (anyShieldActive) {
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
                                    keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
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
                                        .onFocusChanged { focusState ->
                                            isAddressFocused = focusState.isFocused
                                        }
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

                        IconButton(
                            onClick = { onToggleBookmark(pageTitle, currentUrl) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark page",
                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Compact navigation toolbar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                pageError = null
                                webViewRef?.goBack()
                            },
                            enabled = canGoBack,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                pageError = null
                                webViewRef?.goForward()
                            },
                            enabled = canGoForward,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Forward",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (isLoading) {
                                    webViewRef?.stopLoading()
                                } else {
                                    pageError = null
                                    webViewRef?.reload()
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = if (isLoading) "Stop" else "Reload",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { navigateTo(HOME_URL) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = "Home",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { showBookmarksSheet = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmark,
                                contentDescription = "Bookmarks",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (isLoading) {
                        LinearProgressIndicator(
                            progress = { (progress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            // WebView Container
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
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
                            defaultMobileUa = sanitizedMobileUa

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
                                userAgentString = sanitizedMobileUa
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
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                ctx.startActivity(intent)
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

                                    if (DownloadInterceptor.looksLikeDownloadUrl(target)) {
                                        val captured = DownloadInterceptor.buildCapturedDownload(
                                            url = target,
                                            userAgent = view?.settings?.userAgentString.orEmpty(),
                                            contentDisposition = null,
                                            mimeType = null,
                                            contentLength = -1L,
                                            referer = view?.url
                                        )
                                        latestOnDownloadCaptured(captured)
                                        return true
                                    }

                                    return false
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val req = request ?: return null
                                    val url = req.url?.toString() ?: return null
                                    val isMain = req.isForMainFrame

                                    if (isMain && latestPopupBlocker && PopupBlocker.isAdOrTrackerUrl(url, isMainFrame = true)) {
                                        latestOnPopupBlocked()
                                        return PopupBlocker.emptyBlockedResponse()
                                    }
                                    if (!isMain && latestAdBlocker && PopupBlocker.isAdOrTrackerUrl(url, isMainFrame = false)) {
                                        latestOnAdBlocked()
                                        return PopupBlocker.emptyBlockedResponseForUrl(url)
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    isLoading = true
                                    pageError = null
                                    jsDialog?.result?.cancel()
                                    jsDialog = null
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        if (!latestAddressFocused) {
                                            addressInput = url
                                        }
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    if (latestAdBlocker) {
                                        view?.evaluateJavascript(PopupBlocker.AD_SHIELD_JS, null)
                                    }
                                    if (latestPopupBlocker) {
                                        view?.evaluateJavascript(PopupBlocker.ANTI_POPUP_JS, null)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isLoading = false
                                    progress = 100
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        if (!latestAddressFocused) {
                                            addressInput = url
                                        }
                                    }
                                    pageTitle = view?.title.orEmpty().ifBlank { currentUrl }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    if (latestAdBlocker) {
                                        view?.evaluateJavascript(PopupBlocker.AD_SHIELD_JS, null)
                                    }
                                    if (latestPopupBlocker) {
                                        view?.evaluateJavascript(PopupBlocker.ANTI_POPUP_JS, null)
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        val failingUrl = request.url?.toString().orEmpty()
                                        val desc = error?.description?.toString().orEmpty()
                                            .ifBlank { "Unable to reach this page." }
                                        isLoading = false
                                        pageError = BrowserErrorState(url = failingUrl, description = desc)
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    handler?.cancel()
                                    isLoading = false
                                    Toast.makeText(
                                        ctx,
                                        "Blocked insecure connection (invalid SSL certificate).",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) {
                                        pageTitle = title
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
                                    jsDialog = JsDialogState(
                                        message = message.orEmpty(),
                                        isConfirm = false,
                                        result = result
                                    )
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
                                    jsDialog = JsDialogState(
                                        message = message.orEmpty(),
                                        isConfirm = true,
                                        result = result
                                    )
                                    return true
                                }

                                override fun onJsBeforeUnload(
                                    view: WebView?,
                                    url: String?,
                                    message: String?,
                                    result: JsResult?
                                ): Boolean {
                                    // Prevent sketchy redirect pages from trapping the user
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

                                    val candidateUrl = parent.hitTestResult.extra
                                    if (!candidateUrl.isNullOrBlank()) {
                                        if (PopupBlocker.isExternalAppScheme(candidateUrl)) {
                                            if (latestBlockExternalApps) {
                                                latestOnExternalAppBlocked()
                                            } else {
                                                runCatching {
                                                    ctx.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(candidateUrl))
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                            }
                                            return false
                                        }
                                        if (latestPopupBlocker && PopupBlocker.shouldBlockPopup(candidateUrl, parent.url)) {
                                            latestOnPopupBlocked()
                                            return false
                                        }
                                        if (DownloadInterceptor.looksLikeDownloadUrl(candidateUrl)) {
                                            latestOnDownloadCaptured(
                                                DownloadInterceptor.buildCapturedDownload(
                                                    url = candidateUrl,
                                                    userAgent = parent.settings.userAgentString,
                                                    contentDisposition = null,
                                                    mimeType = null,
                                                    contentLength = -1L,
                                                    referer = parent.url
                                                )
                                            )
                                            return false
                                        }
                                        if (DownloadInterceptor.isHttpUrl(candidateUrl)) {
                                            parent.loadUrl(candidateUrl)
                                        }
                                        return false
                                    }

                                    // Inspect JS-triggered window.open URL via short-lived transport WebView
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
                                            } else if (latestPopupBlocker && PopupBlocker.shouldBlockPopup(target, parent.url)) {
                                                latestOnPopupBlocked()
                                            } else if (!target.isNullOrBlank()) {
                                                if (DownloadInterceptor.looksLikeDownloadUrl(target)) {
                                                    latestOnDownloadCaptured(
                                                        DownloadInterceptor.buildCapturedDownload(
                                                            url = target,
                                                            userAgent = parent.settings.userAgentString,
                                                            contentDisposition = null,
                                                            mimeType = null,
                                                            contentLength = -1L,
                                                            referer = parent.url
                                                        )
                                                    )
                                                } else if (DownloadInterceptor.isHttpUrl(target)) {
                                                    parent.loadUrl(target)
                                                }
                                            }
                                            tmp?.post {
                                                tmp.stopLoading()
                                                tmp.destroy()
                                            }
                                            return true
                                        }

                                        override fun onPageStarted(tmp: WebView?, url: String?, favicon: Bitmap?) {
                                            // Ensure tempWebView never lingers if a site opens a blank/redirect popup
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

                            loadUrl(HOME_URL)
                            webViewRef = this
                        }
                    },
                    update = { view ->
                        view.settings.javaScriptCanOpenWindowsAutomatically = !popupBlockerEnabled
                        if (appliedDesktopMode != isDesktopMode && defaultMobileUa.isNotBlank()) {
                            appliedDesktopMode = isDesktopMode
                            view.settings.userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else defaultMobileUa
                            view.settings.useWideViewPort = true
                            view.settings.loadWithOverviewMode = true
                            pageError = null
                            view.reload()
                        }
                    }
                )

                // Clean offline/network error overlay with Retry
                pageError?.let { err ->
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
                                text = err.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 20.dp)
                            ) {
                                OutlinedButton(onClick = { navigateTo(HOME_URL) }) {
                                    Text("Home")
                                }
                                Button(onClick = {
                                    val retryUrl = err.url.ifBlank { currentUrl }
                                    pageError = null
                                    webViewRef?.loadUrl(retryUrl)
                                }) {
                                    Text("Retry")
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

    // Brave-style Shield Bottom Sheet
    if (showShieldSheet) {
        ModalBottomSheet(
            onDismissRequest = { showShieldSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (anyShieldActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TurboDM Shield",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = activeHost,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Live Blocked Counts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShieldStatTile(
                        label = "Ads & trackers",
                        count = blockedAdsCount,
                        modifier = Modifier.weight(1f)
                    )
                    ShieldStatTile(
                        label = "Popups",
                        count = blockedPopupsCount,
                        modifier = Modifier.weight(1f)
                    )
                    ShieldStatTile(
                        label = "App redirects",
                        count = blockedAppsCount,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                ShieldToggleRow(
                    title = "Ad & tracker blocker",
                    subtitle = "Blocks ad networks, trackers, and hides ad banners",
                    checked = adBlockerEnabled,
                    onCheckedChange = onAdBlockerChange
                )
                ShieldToggleRow(
                    title = "Popup & redirect blocker",
                    subtitle = "Stops popunders, new-tab traps, and notification spam",
                    checked = popupBlockerEnabled,
                    onCheckedChange = onPopupBlockerChange
                )
                ShieldToggleRow(
                    title = "Block external app redirects",
                    subtitle = "Blocks intent://, Play Store, and messaging app hijacks",
                    checked = blockExternalApps,
                    onCheckedChange = onBlockExternalAppsChange
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DesktopWindows,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text("Desktop site", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Request desktop layout for this tab",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = isDesktopMode,
                        onCheckedChange = { isDesktopMode = it }
                    )
                }
            }
        }
    }

    // Bookmarks Bottom Sheet
    if (showBookmarksSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBookmarksSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Bookmarks",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (bookmarks.isEmpty()) {
                    Text(
                        text = "No saved pages yet. Tap the bookmark icon next to the address bar to save a site.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(bookmarks, key = { it.id }) { bookmark ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBookmarksSheet = false
                                        navigateTo(bookmark.url)
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bookmark.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = bookmark.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onDeleteBookmark(bookmark.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Remove bookmark",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShieldStatTile(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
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
