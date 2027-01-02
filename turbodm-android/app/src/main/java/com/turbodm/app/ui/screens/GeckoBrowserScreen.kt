package com.turbodm.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.app.Activity
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.turbodm.app.browser.AdBlockStats
import com.turbodm.app.browser.DownloadInterceptor
import com.turbodm.app.browser.GECKO_START_PAGE_URL
import com.turbodm.app.browser.GeckoMediaSnifferBridge
import com.turbodm.app.browser.GeckoRuntimeManager
import com.turbodm.app.browser.GeckoTabState
import com.turbodm.app.browser.GeckoTabStore
import com.turbodm.app.browser.MediaSniffer
import com.turbodm.app.browser.SniffedResource
import com.turbodm.app.data.db.BookmarkEntity
import com.turbodm.app.data.db.BookmarkFolderEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.db.HistoryEntity
import com.turbodm.app.data.db.SavedTabEntity
import com.turbodm.app.data.model.CapturedDownload
import com.turbodm.app.data.model.SearchEngine
import com.turbodm.app.data.model.VideoVariantOption
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.components.ClearBrowsingDataDialog
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle
import kotlinx.coroutines.delay
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse

private const val FALLBACK_FIREFOX_MOBILE_UA =
    "Mozilla/5.0 (Android 14; Mobile; rv:137.0) Gecko/137.0 Firefox/137.0"

private sealed interface GeckoPromptDialogState {
    data class Alert(
        val title: String?,
        val message: String?,
        val prompt: GeckoSession.PromptDelegate.AlertPrompt,
        val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : GeckoPromptDialogState

    data class Confirm(
        val title: String?,
        val message: String?,
        val prompt: GeckoSession.PromptDelegate.ButtonPrompt,
        val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : GeckoPromptDialogState

    data class TextInput(
        val title: String?,
        val message: String?,
        val defaultValue: String,
        val prompt: GeckoSession.PromptDelegate.TextPrompt,
        val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : GeckoPromptDialogState

    data class SingleChoice(
        val title: String?,
        val choices: List<GeckoSession.PromptDelegate.ChoicePrompt.Choice>,
        val prompt: GeckoSession.PromptDelegate.ChoicePrompt,
        val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
    ) : GeckoPromptDialogState
}

private data class GeckoContextMenuTarget(
    val url: String,
    val title: String,
    val isMedia: Boolean
)

private data class PendingFilePrompt(
    val prompt: GeckoSession.PromptDelegate.FilePrompt,
    val result: GeckoResult<GeckoSession.PromptDelegate.PromptResponse>
)

@Composable
fun GeckoBrowserScreen(
    adBlockStats: AdBlockStats,
    popupBlockerEnabled: Boolean,
    adBlockerEnabled: Boolean,
    blockExternalApps: Boolean,
    videoDownloadButtonEnabled: Boolean = true,
    searchEngine: SearchEngine,
    desktopHosts: Set<String>,
    blockedAdsCount: Int,
    blockedPopupsCount: Int,
    blockedAppsCount: Int,
    bookmarks: List<BookmarkEntity>,
    bookmarkFolders: List<BookmarkFolderEntity> = emptyList(),
    history: List<HistoryEntity>,
    activeDownload: DownloadWithChunks?,
    pendingExternalUrl: String?,
    onConsumePendingExternalUrl: () -> Unit,
    onLoadSavedTabs: suspend () -> List<SavedTabEntity>,
    onPersistTabs: (List<SavedTabEntity>) -> Unit,
    onRecordHistory: (title: String, url: String) -> Unit,
    onClearHistory: () -> Unit,
    onDownloadCaptured: (CapturedDownload) -> Unit,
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
    onSaveBookmark: (title: String, url: String, folderId: Long?) -> Unit = { _, _, _ -> },
    onUpdateBookmark: (id: Long, title: String, folderId: Long?) -> Unit = { _, _, _ -> },
    onMoveBookmarkToFolder: (id: Long, folderId: Long?) -> Unit = { _, _ -> },
    onDeleteBookmark: (id: Long) -> Unit,
    onCreateBookmarkFolder: (name: String, parentFolderId: Long?) -> Unit = { _, _ -> },
    onRenameBookmarkFolder: (id: Long, name: String) -> Unit = { _, _ -> },
    onDeleteBookmarkFolder: (folderId: Long) -> Unit = {},
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onChromeHiddenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val runtime = remember(context) { GeckoRuntimeManager.getOrCreate(context) }
    var geckoViewRef by remember { mutableStateOf<GeckoView?>(null) }

    // Keep latest callbacks accessible inside long-lived GeckoSession delegates
    val adBlockerEnabledState by rememberUpdatedState(adBlockerEnabled)
    val popupBlockerEnabledState by rememberUpdatedState(popupBlockerEnabled)
    val blockExternalAppsState by rememberUpdatedState(blockExternalApps)
    val desktopHostsState by rememberUpdatedState(desktopHosts)
    val onRecordHistoryState by rememberUpdatedState(onRecordHistory)
    val onDownloadCapturedState by rememberUpdatedState(onDownloadCaptured)
    val onAdBlockedState by rememberUpdatedState(onAdBlocked)
    val onPopupBlockedState by rememberUpdatedState(onPopupBlocked)
    val onExternalAppBlockedState by rememberUpdatedState(onExternalAppBlocked)
    val onShowMessageState by rememberUpdatedState(onShowMessage)
    val onChromeHiddenState by rememberUpdatedState(onChromeHiddenChange)
    val onPersistTabsState by rememberUpdatedState(onPersistTabs)

    // UI overlays & sheets
    var isEditingAddress by remember { mutableStateOf(false) }
    var addressFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var showTabsGrid by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showBookmarkEditorDialog by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findStatusText by remember { mutableStateOf("") }
    var isFullscreen by remember { mutableStateOf(false) }
    var clipboardUrl by remember { mutableStateOf<String?>(null) }
    var contextMenuTarget by remember { mutableStateOf<GeckoContextMenuTarget?>(null) }
    var promptDialog by remember { mutableStateOf<GeckoPromptDialogState?>(null) }
    var pendingFilePrompt by remember { mutableStateOf<PendingFilePrompt?>(null) }
    var allowlistedHosts by remember { mutableStateOf(setOf<String>()) }
    var totalTabDrag by remember { mutableIntStateOf(0) }
    var addressDragRawPx by remember { mutableFloatStateOf(0f) }
    val animatedAddressDragPx by animateFloatAsState(
        targetValue = addressDragRawPx.coerceIn(-120f, 120f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "address_bar_swipe"
    )
    var lastBackPressAtMs by remember { mutableLongStateOf(0L) }
    val haptic = LocalHapticFeedback.current

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pending = pendingFilePrompt
        pendingFilePrompt = null
        if (pending != null) {
            if (uri != null) {
                pending.result.complete(pending.prompt.confirm(context, uri))
            } else {
                pending.result.complete(pending.prompt.dismiss())
            }
        }
    }

    fun persistNow() {
        onPersistTabsState(GeckoTabStore.toSavedEntities())
    }

    fun captureCurrentSnapshot(tab: GeckoTabState?) {
        val view = geckoViewRef ?: return
        if (isFullscreen || !view.isAttachedToWindow) return
        if (tab == null || tab.isStartPage || tab.session == null) return
        if (view.session !== tab.session) return
        runCatching {
            view.capturePixels().accept(
                { bitmap ->
                    if (bitmap != null && !bitmap.isRecycled) {
                        val maxW = 360
                        val scaled = if (bitmap.width > maxW) {
                            val ratio = maxW.toFloat() / bitmap.width.toFloat()
                            Bitmap.createScaledBitmap(
                                bitmap,
                                maxW,
                                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                                true
                            )
                        } else {
                            bitmap
                        }
                        tab.snapshot = scaled
                    }
                },
                { /* compositor not ready yet — ignore safely */ }
            )
        }
    }

    fun attachDelegates(tab: GeckoTabState, session: GeckoSession) {
        if (tab.delegatesAttachedFor === session && session.contentDelegate != null) {
            return
        }
        tab.delegatesAttachedFor = session
        GeckoMediaSnifferBridge.attachToSession(runtime, session)
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) {
                    tab.title = title
                    if (!tab.isPrivate && !tab.isStartPage) {
                        onRecordHistoryState(title, tab.url)
                    }
                    persistNow()
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                isFullscreen = fullScreen
                onChromeHiddenState(fullScreen)
            }

            override fun onCrash(session: GeckoSession) {
                mainHandler.post {
                    if (tab.url.startsWith("http", true)) {
                        runCatching {
                            if (!session.isOpen) session.open(runtime)
                            session.loadUri(tab.url)
                        }
                    }
                    onShowMessageState("Tab recovered from crash")
                }
            }

            override fun onKill(session: GeckoSession) {
                mainHandler.post {
                    if (tab.url.startsWith("http", true)) {
                        runCatching {
                            if (!session.isOpen) session.open(runtime)
                            session.loadUri(tab.url)
                        }
                    }
                }
            }

            override fun onCloseRequest(session: GeckoSession) {
                mainHandler.post {
                    GeckoTabStore.closeTab(tab.id)
                    persistNow()
                }
            }

            override fun onContextMenu(
                session: GeckoSession,
                screenX: Int,
                screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement
            ) {
                val targetUrl = element.linkUri?.takeIf { DownloadInterceptor.isHttpUrl(it) }
                    ?: element.srcUri?.takeIf { DownloadInterceptor.isHttpUrl(it) }
                    ?: return
                val isMedia = element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO ||
                    element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO ||
                    element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE
                val label = element.title?.takeIf { it.isNotBlank() }
                    ?: element.altText?.takeIf { it.isNotBlank() }
                    ?: cleanHost(targetUrl)
                contextMenuTarget = GeckoContextMenuTarget(
                    url = targetUrl,
                    title = label,
                    isMedia = isMedia
                )
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val downloadUrl = response.uri
                if (!DownloadInterceptor.isHttpUrl(downloadUrl)) {
                    onShowMessageState("Unsupported download link")
                    return
                }
                val contentDisposition = findHeader(response.headers, "content-disposition")
                val mimeType = findHeader(response.headers, "content-type")
                    ?.substringBefore(';')
                    ?.trim()
                val contentLength = findHeader(response.headers, "content-length")
                    ?.trim()
                    ?.toLongOrNull() ?: -1L
                val referer = tab.url.takeIf { DownloadInterceptor.isHttpUrl(it) }

                // Resolve Firefox's exact User-Agent, falling back smoothly
                var delivered = false
                fun deliver(ua: String) {
                    if (delivered) return
                    delivered = true
                    mainHandler.post {
                        if (isFullscreen) {
                            runCatching { session.exitFullScreen() }
                        }
                        val captured = DownloadInterceptor.buildCapturedDownload(
                            url = downloadUrl,
                            userAgent = ua.ifBlank { FALLBACK_FIREFOX_MOBILE_UA },
                            contentDisposition = contentDisposition,
                            mimeType = mimeType,
                            contentLength = contentLength,
                            referer = referer
                        )
                        onDownloadCapturedState(captured)
                    }
                }

                runCatching {
                    session.userAgent.accept(
                        { ua -> deliver(ua ?: FALLBACK_FIREFOX_MOBILE_UA) },
                        { deliver(FALLBACK_FIREFOX_MOBILE_UA) }
                    )
                }.onFailure {
                    deliver(FALLBACK_FIREFOX_MOBILE_UA)
                }
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                val newUrl = url.orEmpty()
                if (newUrl.isBlank() || newUrl == "about:blank") return
                if (newUrl.substringBefore('#') != tab.url.substringBefore('#')) {
                    tab.clearSniffedMedia()
                }
                tab.url = newUrl
                tab.lastRequestedUrl = newUrl
                tab.isSecure = newUrl.startsWith("https://", ignoreCase = true)
                tab.errorTitle = null
                tab.errorMessage = null
                if (!tab.isPrivate && !tab.isStartPage) {
                    onRecordHistoryState(tab.title.ifBlank { cleanHost(newUrl) }, newUrl)
                }
                persistNow()
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                tab.canGoBack = canGoBack
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                tab.canGoForward = canGoForward
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val uri = request.uri
                val lower = uri.lowercase()

                // Block aggressive external app hijacks (intent://, Play Store, etc.)
                if (lower.startsWith("intent://") || lower.startsWith("market://")) {
                    if (blockExternalAppsState) {
                        onExternalAppBlockedState()
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                if (lower.startsWith("mailto:") || lower.startsWith("tel:")) {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                // Remember per-site desktop preference on navigation
                if (DownloadInterceptor.isHttpUrl(uri)) {
                    val host = cleanHost(uri).lowercase()
                    val wantsDesktop = host in desktopHostsState
                    if (wantsDesktop != tab.isDesktopMode && host.contains('.')) {
                        tab.applyDesktopMode(wantsDesktop)
                    }
                }

                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                // Respect popup blocker on blank/non-http popunders
                if (popupBlockerEnabledState && (uri.isBlank() || uri == "about:blank")) {
                    onPopupBlockedState()
                    return null
                }
                val newTab = GeckoTabStore.addTab(
                    url = uri.ifBlank { GECKO_START_PAGE_URL },
                    title = if (uri.isBlank()) "New Tab" else cleanHost(uri),
                    isPrivate = tab.isPrivate,
                    desktopMode = tab.isDesktopMode,
                    select = true,
                    parentTabId = tab.id
                )
                // IMPORTANT: GeckoView opens the newly-created unopened session itself.
                val unopened = newTab.createUnopenedSession(
                    trackingProtectionEnabled = adBlockerEnabledState
                )
                attachDelegates(newTab, unopened)
                persistNow()
                return GeckoResult.fromValue(unopened)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                val (friendlyTitle, friendlyBody) = describeGeckoError(error)
                tab.errorTitle = friendlyTitle
                tab.errorMessage = friendlyBody
                tab.errorUri = uri ?: tab.lastRequestedUrl
                tab.isLoading = false
                // Return null so Gecko shows nothing conflicting; our Compose overlay handles Retry cleanly.
                return GeckoResult.fromValue(null)
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (url.isNotBlank() &&
                    url != "about:blank" &&
                    url.substringBefore('#') != tab.url.substringBefore('#')
                ) {
                    tab.clearSniffedMedia()
                }
                tab.isLoading = true
                tab.progress = 8
                tab.blockedCount = 0
                tab.errorTitle = null
                tab.errorMessage = null
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                tab.isLoading = false
                tab.progress = 100
                if (success) {
                    mainHandler.postDelayed({ captureCurrentSnapshot(tab) }, 250L)
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                tab.progress = progress.coerceIn(0, 100)
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                tab.isSecure = securityInfo.isSecure
            }
        }

        session.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(
                session: GeckoSession,
                event: ContentBlocking.BlockEvent
            ) {
                tab.blockedCount += 1
                onAdBlockedState()
            }
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                promptDialog = GeckoPromptDialogState.Alert(prompt.title, prompt.message, prompt, result)
                return result
            }

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                promptDialog = GeckoPromptDialogState.Confirm(prompt.title, prompt.message, prompt, result)
                return result
            }

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                promptDialog = GeckoPromptDialogState.TextInput(
                    title = prompt.title,
                    message = prompt.message,
                    defaultValue = prompt.defaultValue.orEmpty(),
                    prompt = prompt,
                    result = result
                )
                return result
            }

            override fun onChoicePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ChoicePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val items = prompt.choices.toList()
                promptDialog = GeckoPromptDialogState.SingleChoice(prompt.title, items, prompt, result)
                return result
            }

            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                pendingFilePrompt = PendingFilePrompt(prompt, result)
                val mime = prompt.mimeTypes?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "*/*"
                runCatching {
                    filePickerLauncher.launch(arrayOf(mime))
                }.onFailure {
                    pendingFilePrompt = null
                    result.complete(prompt.dismiss())
                }
                return result
            }
        }
    }

    fun navigateTab(tab: GeckoTabState, rawInput: String) {
        val target = resolveUserInputToUrl(rawInput, searchEngine)
        isEditingAddress = false
        tab.errorTitle = null
        tab.errorMessage = null
        if (target.substringBefore('#') != tab.url.substringBefore('#')) {
            tab.clearSniffedMedia()
        }
        tab.lastRequestedUrl = target
        tab.url = target
        tab.title = if (target == GECKO_START_PAGE_URL) "New Tab" else cleanHost(target)

        if (target == GECKO_START_PAGE_URL) {
            persistNow()
            return
        }

        val host = cleanHost(target).lowercase()
        val wantsDesktop = host.contains('.') && host in desktopHostsState
        val session = tab.createOrGetSession(
            runtime = runtime,
            trackingProtectionEnabled = adBlockerEnabledState && host !in allowlistedHosts
        )
        if (wantsDesktop != tab.isDesktopMode) {
            tab.applyDesktopMode(wantsDesktop)
        }
        attachDelegates(tab, session)
        geckoViewRef?.let { view ->
            if (view.session !== session) {
                view.setSession(session)
            }
        }
        session.loadUri(target)
        persistNow()
    }

    fun openAddressEditor(initialText: String) {
        addressFieldValue = TextFieldValue(
            text = initialText,
            selection = TextRange(0, initialText.length)
        )
        isEditingAddress = true
    }

    // Initialize saved tabs and built-in video sniffer extension once per process
    LaunchedEffect(Unit) {
        GeckoMediaSnifferBridge.ensureInstalled(runtime)
        if (!GeckoTabStore.initialized) {
            val saved = runCatching { onLoadSavedTabs() }.getOrDefault(emptyList())
            GeckoTabStore.ensureInitialized(saved, desktopHosts)
        }
        clipboardUrl = readClipboardHttpUrl(context)
    }

    // Sync runtime tracking protection when user toggles Shield in settings/sheet
    LaunchedEffect(adBlockerEnabled) {
        GeckoRuntimeManager.applyTrackingProtection(context, adBlockerEnabled)
        GeckoTabStore.tabs.forEach { tab ->
            val host = cleanHost(tab.url).lowercase()
            tab.applyTrackingProtection(adBlockerEnabled && host !in allowlistedHosts)
        }
    }

    // Consume external URLs routed from Share/VIEW/Library/Grab sheet
    LaunchedEffect(pendingExternalUrl, GeckoTabStore.initialized) {
        if (!pendingExternalUrl.isNullOrBlank() && GeckoTabStore.initialized) {
            val target = pendingExternalUrl
            onConsumePendingExternalUrl()
            val tab = GeckoTabStore.activeTab ?: GeckoTabStore.addTab()
            navigateTab(tab, target)
        }
    }

    // Focus keyboard reliably when Omnibox editor opens (never closed via onFocusChanged!)
    LaunchedEffect(isEditingAddress) {
        if (isEditingAddress) {
            delay(60)
            runCatching {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    // Release GeckoView cleanly when switching away from Browse tab while keeping sessions alive
    DisposableEffect(Unit) {
        onDispose {
            onChromeHiddenState(false)
            captureCurrentSnapshot(GeckoTabStore.activeTab)
            runCatching { geckoViewRef?.releaseSession() }
            persistNow()
        }
    }

    val activeTab = GeckoTabStore.activeTab
    val activeHost = activeTab?.let { cleanHost(it.url) }.orEmpty()
    val isSiteAllowlisted = activeHost.lowercase() in allowlistedHosts
    val isBookmarked = remember(bookmarks, activeTab?.url) {
        activeTab != null && bookmarks.any { it.url == activeTab.url }
    }
    val tabAccent = if (activeTab?.isPrivate == true) tc.privateAccent else tc.accent

    fun switchRelativeTab(delta: Int) {
        val list = GeckoTabStore.tabs
        if (list.size <= 1) return
        val currentIdx = list.indexOfFirst { it.id == GeckoTabStore.activeTabId }
        if (currentIdx < 0) return
        val nextIdx = (currentIdx + delta + list.size) % list.size
        captureCurrentSnapshot(activeTab)
        GeckoTabStore.activeTabId = list[nextIdx].id
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        persistNow()
    }

    fun goBackOrHome(tab: GeckoTabState?): Boolean {
        if (tab == null) return false
        if (tab.canGoBack) {
            tab.errorTitle = null
            tab.errorMessage = null
            tab.session?.goBack()
            return true
        }
        if (!tab.isStartPage) {
            val parentId = tab.parentTabId
            if (parentId != null && GeckoTabStore.tabs.any { it.id == parentId }) {
                GeckoTabStore.closeTab(tab.id)
                GeckoTabStore.activeTabId = parentId
            } else {
                tab.session?.stop()
                tab.errorTitle = null
                tab.errorMessage = null
                tab.isLoading = false
                tab.progress = 0
                tab.canGoBack = false
                tab.canGoForward = false
                tab.url = GECKO_START_PAGE_URL
                tab.lastRequestedUrl = GECKO_START_PAGE_URL
                tab.title = "New Tab"
                runCatching { geckoViewRef?.releaseSession() }
                tab.closeSession()
            }
            persistNow()
            return true
        }
        return false
    }

    // Back gesture hierarchy: fullscreen -> editor -> find -> tab grid -> web back -> parent tab / start page -> double-press exit
    BackHandler(enabled = true) {
        when {
            isFullscreen -> {
                activeTab?.session?.exitFullScreen()
                isFullscreen = false
                onChromeHiddenState(false)
            }
            isEditingAddress -> isEditingAddress = false
            showFindBar -> {
                showFindBar = false
                findQuery = ""
                findStatusText = ""
                activeTab?.session?.finder?.clear()
            }
            showTabsGrid -> showTabsGrid = false
            goBackOrHome(activeTab) -> Unit
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackPressAtMs < 2000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressAtMs = now
                    onShowMessageState("Press back again to exit")
                }
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Display Bar (slim pill on live web pages; hidden on start page & fullscreen)
                if (!isFullscreen && activeTab != null && !activeTab.isStartPage) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .statusBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Shield button with live Gecko blocked count
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (adBlockerEnabled && !isSiteAllowlisted) tc.accentContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (adBlockerEnabled && !isSiteAllowlisted) tc.accentBorder else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .height(40.dp)
                                    .clickable { showShieldSheet = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = "Tracking protection shield",
                                        tint = if (adBlockerEnabled && !isSiteAllowlisted) tc.accent else tc.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    if (activeTab.blockedCount > 0) {
                                        Text(
                                            text = activeTab.blockedCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                                            color = if (adBlockerEnabled && !isSiteAllowlisted) tc.accent else tc.textMuted
                                        )
                                    }
                                }
                            }

                            // Non-collapsing address display pill (tap to edit, swipe left/right to switch tabs)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (activeTab.isPrivate) tc.privateAccent.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .graphicsLayer {
                                        translationX = animatedAddressDragPx
                                    }
                                    .pointerInput(GeckoTabStore.tabs.size, GeckoTabStore.activeTabId) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { addressDragRawPx = 0f },
                                            onHorizontalDrag = { change, dragAmount ->
                                                if (GeckoTabStore.tabs.size > 1) {
                                                    change.consume()
                                                    addressDragRawPx += dragAmount
                                                }
                                            },
                                            onDragCancel = { addressDragRawPx = 0f },
                                            onDragEnd = {
                                                val total = addressDragRawPx
                                                addressDragRawPx = 0f
                                                val thresholdPx = 60.dp.toPx()
                                                if (GeckoTabStore.tabs.size > 1 && kotlin.math.abs(total) >= thresholdPx) {
                                                    if (total < 0f) switchRelativeTab(1) else switchRelativeTab(-1)
                                                }
                                            }
                                        )
                                    }
                                    .clickable { openAddressEditor(activeTab.url) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            activeTab.isPrivate -> Icons.Rounded.VisibilityOff
                                            activeTab.isSecure -> Icons.Rounded.Lock
                                            else -> Icons.Rounded.LockOpen
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            activeTab.isPrivate -> tc.privateAccent
                                            activeTab.isSecure -> tc.accent
                                            else -> tc.warning
                                        },
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = cleanHost(activeTab.url),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (activeTab.isLoading) {
                                                activeTab.session?.stop()
                                            } else {
                                                activeTab.session?.reload()
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                            contentDescription = if (activeTab.isLoading) "Stop loading" else "Reload page",
                                            tint = tc.textMuted,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (activeTab.isLoading && activeTab.progress in 1..99) {
                            LinearProgressIndicator(
                                progress = { activeTab.progress / 100f },
                                color = tabAccent,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                            )
                        }
                    }
                }

                // Find-in-page bar powered by GeckoView SessionFinder
                if (showFindBar && activeTab != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BasicTextField(
                                value = findQuery,
                                onValueChange = { q ->
                                    findQuery = q
                                    if (q.isBlank()) {
                                        findStatusText = ""
                                        activeTab.session?.finder?.clear()
                                    } else {
                                        activeTab.session?.finder?.find(q, GeckoSession.FINDER_FIND_FORWARD)
                                            ?.accept({ r ->
                                                findStatusText = if (r != null && r.found) "${r.current}/${r.total}" else "0"
                                            }, { })
                                    }
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(tc.accent),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                decorationBox = { inner ->
                                    if (findQuery.isEmpty()) {
                                        Text("Find in page…", color = tc.textMuted, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    inner()
                                }
                            )
                            if (findStatusText.isNotBlank()) {
                                Text(
                                    text = findStatusText,
                                    style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                                    color = tc.textMuted
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (findQuery.isNotBlank()) {
                                        activeTab.session?.finder?.find(
                                            findQuery,
                                            GeckoSession.FINDER_FIND_BACKWARDS
                                        )?.accept({ r ->
                                            findStatusText = if (r != null && r.found) "${r.current}/${r.total}" else "0"
                                        }, { })
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, "Previous match")
                            }
                            IconButton(
                                onClick = {
                                    if (findQuery.isNotBlank()) {
                                        activeTab.session?.finder?.find(
                                            findQuery,
                                            GeckoSession.FINDER_FIND_FORWARD
                                        )?.accept({ r ->
                                            findStatusText = if (r != null && r.found) "${r.current}/${r.total}" else "0"
                                        }, { })
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, "Next match")
                            }
                            IconButton(
                                onClick = {
                                    showFindBar = false
                                    findQuery = ""
                                    findStatusText = ""
                                    activeTab.session?.finder?.clear()
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.Close, "Close find")
                            }
                        }
                    }
                }

                // Main Content Viewport: either Start Page OR the single real GeckoView
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (activeTab == null || activeTab.isStartPage) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                        ) {
                            BrowserHomeView(
                                bookmarks = bookmarks,
                                recentHistory = history,
                                activeDownload = activeDownload,
                                clipboardUrl = clipboardUrl,
                                adBlockStats = adBlockStats,
                                isPrivate = activeTab?.isPrivate == true,
                                onFocusSearch = { openAddressEditor("") },
                                onOpenUrl = { url ->
                                    val tab = GeckoTabStore.activeTab ?: GeckoTabStore.addTab()
                                    navigateTab(tab, url)
                                },
                                onOpenNowTab = onOpenNowTab,
                                onGrabClipboardUrl = { url ->
                                    val captured = DownloadInterceptor.buildCapturedDownload(
                                        url = url,
                                        userAgent = FALLBACK_FIREFOX_MOBILE_UA,
                                        contentDisposition = null,
                                        mimeType = null,
                                        contentLength = -1L,
                                        referer = null
                                    )
                                    onDownloadCaptured(captured)
                                },
                                onDeleteBookmark = onDeleteBookmark,
                                onOpenHistorySheet = { showHistorySheet = true }
                            )
                        }
                    } else {
                        // Single embedded Mozilla GeckoView engine
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                GeckoView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    geckoViewRef = this
                                }
                            },
                            update = { view ->
                                geckoViewRef = view
                                val host = cleanHost(activeTab.url).lowercase()
                                val session = activeTab.createOrGetSession(
                                    runtime = runtime,
                                    trackingProtectionEnabled = adBlockerEnabled && host !in allowlistedHosts
                                )
                                attachDelegates(activeTab, session)
                                if (view.session !== session) {
                                    view.setSession(session)
                                    // If restored from disk and not yet loaded in this session, load URL now
                                    if (activeTab.lastRequestedUrl == activeTab.url &&
                                        !activeTab.isLoading &&
                                        activeTab.progress == 0 &&
                                        activeTab.url.startsWith("http", true)
                                    ) {
                                        session.loadUri(activeTab.url)
                                    }
                                }
                            }
                        )

                        // Calm native error overlay on load failure
                        if (activeTab.errorTitle != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                contentColor = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 28.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = tc.warning,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = activeTab.errorTitle.orEmpty(),
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = activeTab.errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tc.textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Button(
                                        onClick = {
                                            val retryUrl = activeTab.errorUri.ifBlank { activeTab.url }
                                            navigateTab(activeTab, retryUrl)
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = tc.accent,
                                            contentColor = tc.onAccent
                                        )
                                    ) {
                                        Text("Try again", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // IDM-style floating video download pill
                        val currentPageKey = activeTab.url.substringBefore('#')
                        val detectedMedia = activeTab.sniffedMedia.toList()
                        val directVideos = detectedMedia
                            .filter { !it.isStreamPlaylist }
                            .sortedWith(
                                compareByDescending<SniffedResource> { it.resolutionHeightRank }
                                    .thenByDescending { it.sizeBytes }
                                    .thenByDescending { it.detectedAtMs }
                            )
                        val streamPlaylists = detectedMedia
                            .filter { it.isStreamPlaylist }
                            .sortedWith(
                                compareByDescending<SniffedResource> { it.resolutionHeightRank }
                                    .thenByDescending { it.detectedAtMs }
                            )
                        val showVideoPill = videoDownloadButtonEnabled &&
                            !isFullscreen &&
                            activeTab.errorTitle == null &&
                            detectedMedia.isNotEmpty() &&
                            activeTab.videoButtonDismissedUrl != currentPageKey

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showVideoPill,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 12.dp, bottom = 12.dp)
                        ) {
                            val isStreamOnly = directVideos.isEmpty() && streamPlaylists.isNotEmpty()
                            val primaryVideo = directVideos.firstOrNull() ?: streamPlaylists.firstOrNull()
                            val pillLabel = when {
                                directVideos.size > 1 -> "${directVideos.size} videos"
                                primaryVideo != null && !isStreamOnly -> {
                                    val res = primaryVideo.resolutionLabel
                                    val size = primaryVideo.sizeBytes.takeIf { it > 0L }?.let(FilenameUtils::formatBytes)
                                    when {
                                        res != null && size != null -> "$res · $size"
                                        res != null -> "Download · $res"
                                        size != null -> "Video · $size"
                                        else -> "Download video"
                                    }
                                }
                                streamPlaylists.size > 1 -> "${streamPlaylists.size} streams"
                                primaryVideo != null -> "Stream (.${primaryVideo.formatLabel.lowercase()})"
                                else -> "Download video"
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isStreamOnly) MaterialTheme.colorScheme.surface else tc.accent,
                                contentColor = if (isStreamOnly) tc.warning else tc.onAccent,
                                border = if (isStreamOnly) BorderStroke(1.2.dp, tc.warning.copy(alpha = 0.65f)) else null,
                                shadowElevation = 8.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.height(42.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val fallbackUa = FALLBACK_FIREFOX_MOBILE_UA
                                                val captured = buildVideoGrabCapture(
                                                    tab = activeTab,
                                                    directVideos = directVideos,
                                                    streamPlaylists = streamPlaylists,
                                                    fallbackUa = fallbackUa
                                                )
                                                if (captured != null) {
                                                    onDownloadCapturedState(captured)
                                                }
                                            }
                                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isStreamOnly) Icons.Rounded.Stream else Icons.Rounded.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = pillLabel,
                                            style = MaterialTheme.typography.labelLarge.merge(TabularStyle).copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(28.dp)
                                            .clickable {
                                                activeTab.videoButtonDismissedUrl = currentPageKey
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hide video button",
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Slim 50dp Bottom Browser Toolbar (Back · Forward · Share · Tabs [N] · Menu)
                if (!isFullscreen) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .pointerInput(GeckoTabStore.tabs.size, GeckoTabStore.activeTabId) {
                                detectHorizontalDragGestures(
                                    onDragStart = { totalTabDrag = 0 },
                                    onHorizontalDrag = { change, dragAmount ->
                                        if (GeckoTabStore.tabs.size > 1) {
                                            change.consume()
                                            totalTabDrag += dragAmount.toInt()
                                        }
                                    },
                                    onDragEnd = {
                                        if (GeckoTabStore.tabs.size > 1 && kotlin.math.abs(totalTabDrag) > 60.dp.toPx()) {
                                            if (totalTabDrag < 0) switchRelativeTab(1) else switchRelativeTab(-1)
                                        }
                                    }
                                )
                            }
                    ) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val canNavigateBack = activeTab != null && (activeTab.canGoBack || !activeTab.isStartPage)
                                IconButton(
                                    onClick = { goBackOrHome(activeTab) },
                                    enabled = canNavigateBack,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = if (canNavigateBack) MaterialTheme.colorScheme.onBackground else tc.textMuted.copy(alpha = 0.35f)
                                    )
                                }

                                IconButton(
                                    onClick = { activeTab?.session?.goForward() },
                                    enabled = activeTab?.canGoForward == true,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Forward",
                                        tint = if (activeTab?.canGoForward == true) MaterialTheme.colorScheme.onBackground else tc.textMuted.copy(alpha = 0.35f)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val shareUrl = activeTab?.url.orEmpty()
                                        if (DownloadInterceptor.isHttpUrl(shareUrl)) {
                                            shareText(context, shareUrl)
                                        } else {
                                            onShowMessage("Open a page to share")
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share link",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                // Chrome/Brave-style tab count square
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable {
                                            captureCurrentSnapshot(activeTab)
                                            showTabsGrid = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val count = GeckoTabStore.tabs.size
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.8.dp, tabAccent),
                                        color = Color.Transparent,
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (count > 99) "99" else count.toString(),
                                                style = MaterialTheme.typography.labelSmall.merge(TabularStyle).copy(fontWeight = FontWeight.Bold),
                                                color = tabAccent
                                            )
                                        }
                                    }
                                }

                                Box {
                                    IconButton(
                                        onClick = { showOverflowMenu = true },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Browser menu",
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("New tab") },
                                            leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                captureCurrentSnapshot(activeTab)
                                                GeckoTabStore.addTab(isPrivate = false)
                                                persistNow()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("New private tab") },
                                            leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                captureCurrentSnapshot(activeTab)
                                                GeckoTabStore.addTab(isPrivate = true)
                                            }
                                        )
                                        if (activeTab != null && !activeTab.isStartPage) {
                                            DropdownMenuItem(
                                                text = { Text("Grab current URL") },
                                                leadingIcon = { Icon(Icons.Rounded.Download, null, tint = tc.accent) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    val captured = DownloadInterceptor.buildCapturedDownload(
                                                        url = activeTab.url,
                                                        userAgent = FALLBACK_FIREFOX_MOBILE_UA,
                                                        contentDisposition = null,
                                                        mimeType = null,
                                                        contentLength = -1L,
                                                        referer = activeTab.url
                                                    )
                                                    onDownloadCaptured(captured)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (isBookmarked) "Edit bookmark" else "Bookmark page") },
                                                leadingIcon = {
                                                    Icon(
                                                        if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                        null
                                                    )
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showBookmarkEditorDialog = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Find in page") },
                                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    showFindBar = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (activeTab.isDesktopMode) "Mobile site" else "Desktop site") },
                                                leadingIcon = { Icon(Icons.Rounded.DesktopWindows, null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    val next = !activeTab.isDesktopMode
                                                    activeTab.applyDesktopMode(next)
                                                    if (activeHost.contains('.')) {
                                                        onHostDesktopModeChange(activeHost.lowercase(), next)
                                                    }
                                                    activeTab.session?.reload()
                                                    persistNow()
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Bookmarks") },
                                            leadingIcon = { Icon(Icons.Rounded.Bookmark, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showBookmarksSheet = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("History") },
                                            leadingIcon = { Icon(Icons.Rounded.History, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showHistorySheet = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Clear browsing data") },
                                            leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showClearDataDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Settings") },
                                            leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenSettings()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dedicated Non-Collapsing Omnibox Editor Overlay
            AnimatedVisibility(
                visible = isEditingAddress,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(20f)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val query = addressFieldValue.text.trim()
                    val suggestions = remember(query, bookmarks, history) {
                        if (query.isBlank()) {
                            history.take(6).map { it.title to it.url }
                        } else {
                            val bMatches = bookmarks.filter {
                                it.title.contains(query, true) || it.url.contains(query, true)
                            }.map { it.title to it.url }
                            val hMatches = history.filter {
                                it.title.contains(query, true) || it.url.contains(query, true)
                            }.map { it.title to it.url }
                            (bMatches + hMatches).distinctBy { it.second }.take(8)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    keyboardController?.hide()
                                    isEditingAddress = false
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close address bar")
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.5.dp, tc.accent),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BasicTextField(
                                        value = addressFieldValue,
                                        onValueChange = { addressFieldValue = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(tc.accent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                        keyboardActions = KeyboardActions(
                                            onGo = {
                                                if (query.isNotBlank()) {
                                                    keyboardController?.hide()
                                                    val tab = GeckoTabStore.activeTab ?: GeckoTabStore.addTab()
                                                    navigateTab(tab, query)
                                                }
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(focusRequester),
                                        decorationBox = { inner ->
                                            if (addressFieldValue.text.isEmpty()) {
                                                Text(
                                                    text = "Search or enter URL",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = tc.textMuted
                                                )
                                            }
                                            inner()
                                        }
                                    )
                                    if (addressFieldValue.text.isNotEmpty()) {
                                        IconButton(
                                            onClick = { addressFieldValue = TextFieldValue("") },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, "Clear", tint = tc.textMuted, modifier = Modifier.size(18.dp))
                                        }
                                    } else {
                                        IconButton(
                                            onClick = {
                                                val clip = readClipboardText(context)
                                                if (!clip.isNullOrBlank()) {
                                                    addressFieldValue = TextFieldValue(clip, TextRange(clip.length))
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.ContentPaste, "Paste", tint = tc.accent, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        if (query.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tc.accentContainer,
                                border = BorderStroke(1.dp, tc.accentBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        keyboardController?.hide()
                                        val tab = GeckoTabStore.activeTab ?: GeckoTabStore.addTab()
                                        navigateTab(tab, query)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Bolt, null, tint = tc.accent, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = if (looksLikeDirectUrl(query)) "Go to $query" else "Search \"$query\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(suggestions, key = { it.second }) { (title, url) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            keyboardController?.hide()
                                            val tab = GeckoTabStore.activeTab ?: GeckoTabStore.addTab()
                                            navigateTab(tab, url)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.History, null, tint = tc.textMuted, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(title.ifBlank { cleanHost(url) }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(cleanHost(url), style = MaterialTheme.typography.bodySmall, color = tc.textMuted, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Chrome/Brave-style Visual Tab Switcher Grid
    if (showTabsGrid) {
        val summaries = GeckoTabStore.tabs.map { tab ->
            TabSummary(
                id = tab.id,
                title = tab.title,
                url = tab.url,
                isLoading = tab.isLoading,
                isPrivate = tab.isPrivate,
                snapshot = tab.snapshot
            )
        }
        TabsGridOverlay(
            tabs = summaries,
            activeTabId = GeckoTabStore.activeTabId,
            recentlyClosedTitle = GeckoTabStore.recentlyClosed?.title,
            onSelectTab = { id ->
                GeckoTabStore.activeTabId = id
                persistNow()
            },
            onCloseTab = { id ->
                GeckoTabStore.closeTab(id)
                persistNow()
            },
            onUndoCloseTab = {
                GeckoTabStore.restoreClosed()
                persistNow()
            },
            onCloseAllInLane = { isPrivateLane ->
                GeckoTabStore.closeAllInLane(isPrivateLane)
                persistNow()
            },
            onNewTab = { isPrivate ->
                GeckoTabStore.addTab(isPrivate = isPrivate)
                persistNow()
            },
            onDismiss = { showTabsGrid = false }
        )
    }

    if (showShieldSheet && activeTab != null) {
        ShieldBottomSheet(
            activeHost = activeHost.ifBlank { "All sites" },
            isSiteAllowlisted = isSiteAllowlisted,
            anyShieldActive = adBlockerEnabled,
            adBlockerEnabled = adBlockerEnabled,
            popupBlockerEnabled = popupBlockerEnabled,
            blockExternalApps = blockExternalApps,
            isDesktopMode = activeTab.isDesktopMode,
            blockedAdsCount = blockedAdsCount,
            blockedPopupsCount = blockedPopupsCount,
            blockedAppsCount = blockedAppsCount,
            adBlockStats = adBlockStats,
            onToggleSiteShield = { allowlist ->
                val h = activeHost.lowercase()
                allowlistedHosts = if (allowlist) allowlistedHosts + h else allowlistedHosts - h
                activeTab.applyTrackingProtection(adBlockerEnabled && !allowlist)
                activeTab.session?.reload()
            },
            onAdBlockerChange = onAdBlockerChange,
            onPopupBlockerChange = onPopupBlockerChange,
            onBlockExternalAppsChange = onBlockExternalAppsChange,
            onDesktopModeChange = { enabled ->
                activeTab.applyDesktopMode(enabled)
                if (activeHost.contains('.')) {
                    onHostDesktopModeChange(activeHost.lowercase(), enabled)
                }
                activeTab.session?.reload()
                persistNow()
            },
            onUpdateAdBlockLists = onUpdateAdBlockLists,
            onDismiss = { showShieldSheet = false }
        )
    }

    if (showBookmarksSheet) {
        BookmarksBottomSheet(
            bookmarks = bookmarks,
            onOpenUrl = { url ->
                val tab = GeckoTabStore.activeTab ?: GeckoTabStore.addTab()
                navigateTab(tab, url)
            },
            onDeleteBookmark = onDeleteBookmark,
            onDismiss = { showBookmarksSheet = false },
            folders = bookmarkFolders,
            currentPageTitle = activeTab?.title?.takeIf { activeTab.isStartPage.not() },
            currentPageUrl = activeTab?.url?.takeIf { !activeTab.isStartPage && DownloadInterceptor.isHttpUrl(it) },
            onSaveBookmark = onSaveBookmark,
            onUpdateBookmark = onUpdateBookmark,
            onCreateFolder = onCreateBookmarkFolder,
            onRenameFolder = onRenameBookmarkFolder,
            onDeleteFolder = onDeleteBookmarkFolder
        )
    }

    if (showBookmarkEditorDialog && activeTab != null && !activeTab.isStartPage) {
        val existing = bookmarks.firstOrNull { it.url == activeTab.url }
        BookmarkEditorDialog(
            dialogTitle = if (existing != null) "Edit bookmark" else "Save bookmark",
            initialTitle = existing?.title ?: activeTab.title.ifBlank { cleanHost(activeTab.url) },
            url = activeTab.url,
            initialFolderId = existing?.folderId,
            folders = bookmarkFolders,
            onSave = { title, folderId ->
                onSaveBookmark(title, activeTab.url, folderId)
                showBookmarkEditorDialog = false
            },
            onCreateFolder = onCreateBookmarkFolder,
            onRemove = existing?.let { bm ->
                {
                    onDeleteBookmark(bm.id)
                    showBookmarkEditorDialog = false
                }
            },
            onDismiss = { showBookmarkEditorDialog = false }
        )
    }

    if (showHistorySheet) {
        HistoryBottomSheet(
            history = history,
            onOpenUrl = { url ->
                val tab = GeckoTabStore.activeTab ?: GeckoTabStore.addTab()
                navigateTab(tab, url)
            },
            onClearHistory = onClearHistory,
            onDismiss = { showHistorySheet = false }
        )
    }

    if (showClearDataDialog) {
        ClearBrowsingDataDialog(
            activeHost = activeHost.takeIf { it.contains('.') },
            onClearThisSite = { host ->
                onClearSiteData(host)
                activeTab?.session?.reload()
            },
            onClearEverything = {
                onClearAllBrowsingData()
                GeckoTabStore.closeAllInLane(isPrivate = true)
                activeTab?.session?.reload()
            },
            onDismiss = { showClearDataDialog = false }
        )
    }

    // Long-press context menu with direct Grab with TurboDM action
    contextMenuTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { contextMenuTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = cleanHost(target.url),
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.textMuted,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    ContextActionRow("Grab with TurboDM", Icons.Rounded.Download, tc.accent) {
                        contextMenuTarget = null
                        val captured = DownloadInterceptor.buildCapturedDownload(
                            url = target.url,
                            userAgent = FALLBACK_FIREFOX_MOBILE_UA,
                            contentDisposition = null,
                            mimeType = null,
                            contentLength = -1L,
                            referer = activeTab?.url?.takeIf { DownloadInterceptor.isHttpUrl(it) }
                        )
                        onDownloadCaptured(captured)
                    }
                    ContextActionRow("Open in new tab", Icons.Rounded.Add, MaterialTheme.colorScheme.onSurface) {
                        contextMenuTarget = null
                        val created = GeckoTabStore.addTab(
                            url = target.url,
                            title = cleanHost(target.url),
                            isPrivate = activeTab?.isPrivate == true,
                            select = true
                        )
                        navigateTab(created, target.url)
                    }
                    ContextActionRow("Open in private tab", Icons.Rounded.VisibilityOff, tc.privateAccent) {
                        contextMenuTarget = null
                        val created = GeckoTabStore.addTab(
                            url = target.url,
                            title = cleanHost(target.url),
                            isPrivate = true,
                            select = true
                        )
                        navigateTab(created, target.url)
                    }
                    ContextActionRow("Copy link", Icons.Rounded.ContentCopy, MaterialTheme.colorScheme.onSurface) {
                        contextMenuTarget = null
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("URL", target.url))
                        onShowMessage("Link copied")
                    }
                    ContextActionRow("Share", Icons.Rounded.Share, MaterialTheme.colorScheme.onSurface) {
                        contextMenuTarget = null
                        shareText(context, target.url)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { contextMenuTarget = null }) {
                    Text("Close", color = tc.textMuted)
                }
            }
        )
    }

    // JavaScript alert / confirm / prompt / <select> choice dialogs
    promptDialog?.let { state ->
        when (state) {
            is GeckoPromptDialogState.Alert -> {
                AlertDialog(
                    onDismissRequest = {
                        promptDialog = null
                        state.result.complete(state.prompt.dismiss())
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = { Text(state.title.orEmpty().ifBlank { cleanHost(activeTab?.url.orEmpty()) }) },
                    text = { Text(state.message.orEmpty()) },
                    confirmButton = {
                        Button(
                            onClick = {
                                promptDialog = null
                                state.result.complete(state.prompt.dismiss())
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                        ) { Text("OK") }
                    }
                )
            }
            is GeckoPromptDialogState.Confirm -> {
                AlertDialog(
                    onDismissRequest = {
                        promptDialog = null
                        state.result.complete(state.prompt.dismiss())
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = { Text(state.title.orEmpty().ifBlank { cleanHost(activeTab?.url.orEmpty()) }) },
                    text = { Text(state.message.orEmpty()) },
                    confirmButton = {
                        Button(
                            onClick = {
                                promptDialog = null
                                state.result.complete(state.prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                        ) { Text("OK") }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            promptDialog = null
                            state.result.complete(state.prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE))
                        }) { Text("Cancel", color = tc.textMuted) }
                    }
                )
            }
            is GeckoPromptDialogState.TextInput -> {
                var input by remember(state.defaultValue) { mutableStateOf(state.defaultValue) }
                AlertDialog(
                    onDismissRequest = {
                        promptDialog = null
                        state.result.complete(state.prompt.dismiss())
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = { Text(state.title.orEmpty().ifBlank { cleanHost(activeTab?.url.orEmpty()) }) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!state.message.isNullOrBlank()) Text(state.message)
                            OutlinedTextField(
                                value = input,
                                onValueChange = { input = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                promptDialog = null
                                state.result.complete(state.prompt.confirm(input))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                        ) { Text("OK") }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            promptDialog = null
                            state.result.complete(state.prompt.dismiss())
                        }) { Text("Cancel", color = tc.textMuted) }
                    }
                )
            }
            is GeckoPromptDialogState.SingleChoice -> {
                AlertDialog(
                    onDismissRequest = {
                        promptDialog = null
                        state.result.complete(state.prompt.dismiss())
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = { Text(state.title.orEmpty().ifBlank { "Choose an option" }) },
                    text = {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(state.choices) { choice ->
                                Text(
                                    text = choice.label.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            promptDialog = null
                                            state.result.complete(state.prompt.confirm(choice))
                                        }
                                        .padding(vertical = 12.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    },
                    confirmButton = {
                        OutlinedButton(onClick = {
                            promptDialog = null
                            state.result.complete(state.prompt.dismiss())
                        }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}

@Composable
private fun ContextActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = tint)
    }
}

private fun findHeader(headers: Map<String, String>, key: String): String? {
    headers[key]?.let { return it }
    return headers.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
}

private fun describeGeckoError(error: WebRequestError): Pair<String, String> = when (error.code) {
    WebRequestError.ERROR_OFFLINE -> "You're offline" to "Check your Wi-Fi or mobile data and try again."
    WebRequestError.ERROR_NET_TIMEOUT -> "Connection timed out" to "The site took too long to respond."
    WebRequestError.ERROR_UNKNOWN_HOST -> "Site not found" to "Double-check the address or your DNS connection."
    WebRequestError.ERROR_CONNECTION_REFUSED -> "Connection refused" to "The server rejected the request."
    WebRequestError.ERROR_SECURITY_BAD_CERT,
    WebRequestError.ERROR_SECURITY_SSL -> "Secure connection failed" to "This site's SSL certificate couldn't be verified."
    else -> "Couldn't load this page" to "Try reloading or checking your connection."
}

private fun looksLikeDirectUrl(input: String): Boolean {
    val trimmed = input.trim()
    if (trimmed.contains(' ')) return false
    return trimmed.startsWith("http://", true) ||
        trimmed.startsWith("https://", true) ||
        (trimmed.contains('.') && !trimmed.startsWith('.'))
}

private fun resolveUserInputToUrl(raw: String, engine: SearchEngine): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank() || trimmed == GECKO_START_PAGE_URL) return GECKO_START_PAGE_URL
    if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) return trimmed
    if (looksLikeDirectUrl(trimmed)) return "https://$trimmed"
    val encoded = Uri.encode(trimmed)
    return engine.searchUrlPrefix + encoded
}

private fun readClipboardText(context: Context): String? = runCatching {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
}.getOrNull()

private fun readClipboardHttpUrl(context: Context): String? {
    val text = readClipboardText(context) ?: return null
    return text.takeIf { DownloadInterceptor.isHttpUrl(it) }
}

private fun shareText(context: Context, text: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun buildVideoGrabCapture(
    tab: GeckoTabState,
    directVideos: List<SniffedResource>,
    streamPlaylists: List<SniffedResource>,
    fallbackUa: String
): CapturedDownload? {
    val primary = directVideos.firstOrNull() ?: streamPlaylists.firstOrNull() ?: return null
    val pageHost = cleanHost(tab.url).takeIf { it.isNotBlank() && it.contains('.') }
    val pageReferer = tab.url.takeIf { DownloadInterceptor.isHttpUrl(it) }

    fun toOption(res: SniffedResource): VideoVariantOption {
        val labelBase = res.displayName
            .substringBeforeLast('.', res.displayName)
            .takeIf { it.isNotBlank() && it.length >= 3 }
            ?: pageHost
            ?: cleanHost(res.url)
        return VideoVariantOption(
            url = res.url,
            label = labelBase,
            formatLabel = res.formatLabel,
            resolutionLabel = res.resolutionLabel,
            sizeBytes = res.sizeBytes,
            mimeType = res.mimeType,
            suggestedFileName = FilenameUtils.sanitize(res.fileName),
            cookies = res.cookies,
            referer = res.referer ?: pageReferer,
            userAgent = res.userAgent ?: fallbackUa,
            isStreamPlaylist = res.isStreamPlaylist,
            durationSec = res.durationSec
        )
    }

    val allVariants = (directVideos + streamPlaylists).map(::toOption)
    return CapturedDownload(
        url = primary.url,
        suggestedFileName = FilenameUtils.sanitize(primary.fileName),
        mimeType = primary.mimeType,
        contentLength = primary.sizeBytes,
        userAgent = primary.userAgent?.takeIf { it.isNotBlank() } ?: fallbackUa,
        referer = primary.referer?.takeIf { it.isNotBlank() } ?: pageReferer,
        cookies = primary.cookies,
        supportsRanges = !primary.isStreamPlaylist,
        isProbing = !primary.isStreamPlaylist,
        videoVariants = allVariants
    )
}
