package com.turbodm.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.turbodm.app.browser.AdBlockStats
import com.turbodm.app.browser.SniffedResource
import com.turbodm.app.data.db.BookmarkEntity
import com.turbodm.app.data.db.BookmarkFolderEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.db.HistoryEntity
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle

internal data class TabSummary(
    val id: Long,
    val title: String,
    val url: String,
    val isLoading: Boolean,
    val isPrivate: Boolean,
    val snapshot: Bitmap?
)

private data class PinnedSite(
    val label: String,
    val url: String,
    val icon: ImageVector
)

private val defaultPinnedSites = listOf(
    PinnedSite("Google", "https://www.google.com", Icons.Rounded.Search),
    PinnedSite("DuckDuckGo", "https://duckduckgo.com", Icons.Rounded.Security),
    PinnedSite("GitHub", "https://github.com", Icons.Rounded.Code),
    PinnedSite("Reddit", "https://www.reddit.com", Icons.Rounded.Forum),
    PinnedSite("Archive", "https://archive.org", Icons.Rounded.Archive),
    PinnedSite("Wikipedia", "https://www.wikipedia.org", Icons.Rounded.MenuBook),
    PinnedSite("F-Droid", "https://f-droid.org", Icons.Rounded.Android),
    PinnedSite("APKMirror", "https://www.apkmirror.com", Icons.Rounded.Download)
)

@Composable
internal fun BrowserHomeView(
    bookmarks: List<BookmarkEntity>,
    recentHistory: List<HistoryEntity>,
    activeDownload: DownloadWithChunks?,
    clipboardUrl: String?,
    adBlockStats: AdBlockStats,
    isPrivate: Boolean,
    onFocusSearch: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenNowTab: () -> Unit,
    onGrabClipboardUrl: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onOpenHistorySheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val accent = if (isPrivate) tc.privateAccent else tc.accent

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Minimal brand + shield pill header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = if (isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (isPrivate) "Private" else "TurboDM",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isPrivate) tc.privateAccent.copy(alpha = 0.14f) else tc.accentContainer,
                border = BorderStroke(1.dp, if (isPrivate) tc.privateAccent.copy(alpha = 0.4f) else tc.accentBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (adBlockStats.ruleCount > 0) {
                            "${formatRuleCount(adBlockStats.ruleCount)} rules"
                        } else {
                            "Shield on"
                        },
                        style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                        color = accent
                    )
                }
            }
        }

        // Hero search / paste pill
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable { onFocusSearch() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = tc.textMuted,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Search or paste a link…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tc.textMuted,
                    modifier = Modifier.weight(1f)
                )
                if (!clipboardUrl.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable { onGrabClipboardUrl(clipboardUrl) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Grab copied link",
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Paste",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (isPrivate) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = tc.privateAccent.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, tc.privateAccent.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Private tabs are never saved to history or restored after closing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Live active download mini-card
        if (activeDownload != null) {
            val task = activeDownload.task
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DOWNLOADING NOW", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenNowTab() }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = task.fileName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 10.dp)
                            )
                            Text(
                                text = FilenameUtils.formatSpeed(task.speedBytesPerSec),
                                style = MaterialTheme.typography.labelMedium.merge(TabularStyle),
                                color = tc.accent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            val pct = task.progressFraction.coerceIn(0f, 1f)
                            if (pct > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct)
                                        .height(4.dp)
                                        .background(tc.accent)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Continue (recent history)
        if (!isPrivate && recentHistory.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("CONTINUE", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
                    Text(
                        text = "History",
                        style = MaterialTheme.typography.labelMedium,
                        color = tc.textMuted,
                        modifier = Modifier.clickable { onOpenHistorySheet() }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    recentHistory.take(6).forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(172.dp)
                                .clickable { onOpenUrl(entry.url) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.host,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pinned 4x2 grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("PINNED", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
            val rows = defaultPinnedSites.chunked(4)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { site ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenUrl(site.url) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.size(58.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = site.icon,
                                            contentDescription = site.label,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = site.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Saved bookmarks
        if (!isPrivate && bookmarks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("BOOKMARKS", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
                bookmarks.take(8).forEach { bookmark ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(bookmark.url) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bookmark.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = cleanHost(bookmark.url),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDeleteBookmark(bookmark.id) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove bookmark",
                                    tint = tc.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabsGridOverlay(
    tabs: List<TabSummary>,
    activeTabId: Long,
    recentlyClosedTitle: String?,
    onSelectTab: (Long) -> Unit,
    onCloseTab: (Long) -> Unit,
    onUndoCloseTab: () -> Unit,
    onCloseAllInLane: (Boolean) -> Unit,
    onNewTab: (isPrivate: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTurboColors.current
    val currentIsPrivate = tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true
    var showPrivateLane by remember { mutableStateOf(currentIsPrivate) }
    var showMenu by remember { mutableStateOf(false) }

    val normalCount = tabs.count { !it.isPrivate }
    val privateCount = tabs.count { it.isPrivate }
    val displayed = tabs.filter { it.isPrivate == showPrivateLane }
    val accent = if (showPrivateLane) tc.privateAccent else tc.accent

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // Chrome / Brave style top toolbar: [+]  [Normal N | Private]  [⋮]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                onNewTab(showPrivateLane)
                                onDismiss()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = if (showPrivateLane) "New private tab" else "New tab",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Segmented tab-count / incognito switcher
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChromeLaneButton(
                                    selected = !showPrivateLane,
                                    accentColor = tc.accent,
                                    description = "Normal tabs ($normalCount)",
                                    onClick = { showPrivateLane = false }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (!showPrivateLane) tc.accent else tc.textMuted
                                        ),
                                        color = androidx.compose.ui.graphics.Color.Transparent,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (normalCount > 99) "99" else normalCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.merge(TabularStyle).copy(fontWeight = FontWeight.Bold),
                                                color = if (!showPrivateLane) tc.accent else tc.textMuted
                                            )
                                        }
                                    }
                                }

                                ChromeLaneButton(
                                    selected = showPrivateLane,
                                    accentColor = tc.privateAccent,
                                    description = "Private tabs ($privateCount)",
                                    onClick = { showPrivateLane = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        tint = if (showPrivateLane) tc.privateAccent else tc.textMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Tab options",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("New tab") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                    onClick = {
                                        showMenu = false
                                        onNewTab(false)
                                        onDismiss()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("New private tab") },
                                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                                    onClick = {
                                        showMenu = false
                                        onNewTab(true)
                                        onDismiss()
                                    }
                                )
                                if (displayed.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text(if (showPrivateLane) "Close all private tabs" else "Close all tabs") },
                                        leadingIcon = { Icon(Icons.Rounded.Close, null) },
                                        onClick = {
                                            showMenu = false
                                            onCloseAllInLane(showPrivateLane)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (displayed.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (showPrivateLane) Icons.Rounded.VisibilityOff else Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = tc.textMuted,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (showPrivateLane) "No private tabs" else "No open tabs",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = if (showPrivateLane) "Private tabs don't save to history or reopen after closing." else "Tap + to open a new tab.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.textMuted
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(top = 14.dp, bottom = 96.dp)
                        ) {
                            items(displayed, key = { it.id }) { tab ->
                                val isActive = tab.id == activeTabId
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        if (value != SwipeToDismissBoxValue.Settled) {
                                            onCloseTab(tab.id)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    backgroundContent = {},
                                    enableDismissFromStartToEnd = true,
                                    enableDismissFromEndToStart = true
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (isActive) 2.dp else 1.dp,
                                            color = if (isActive) accent else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onSelectTab(tab.id)
                                                onDismiss()
                                            }
                                    ) {
                                        Column {
                                            // Chrome-style tab card header with 40dp close target
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp)
                                                    .padding(start = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Language,
                                                    contentDescription = null,
                                                    tint = if (isActive) accent else tc.textMuted,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = tab.title.ifBlank { "New Tab" },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = { onCloseTab(tab.id) },
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Close ${tab.title}",
                                                        tint = tc.textMuted,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }

                                            // Snapshot preview body
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(0.9f)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                            ) {
                                                val bmp = tab.snapshot
                                                if (bmp != null && !bmp.isRecycled) {
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = "${tab.title} preview",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(12.dp),
                                                        verticalArrangement = Arrangement.Center,
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Icon(
                                                            imageVector = if (tab.url.startsWith("turbodm://")) Icons.Rounded.Bolt else Icons.Rounded.Language,
                                                            contentDescription = null,
                                                            tint = if (isActive) accent else tc.textMuted,
                                                            modifier = Modifier.size(28.dp)
                                                        )
                                                        Spacer(modifier = Modifier.height(6.dp))
                                                        Text(
                                                            text = if (tab.url.startsWith("turbodm://")) "Start Page" else cleanHost(tab.url),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = tc.textMuted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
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
                }

                // Bottom Undo toast & subtle Done pill
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!recentlyClosedTitle.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Closed $recentlyClosedTitle",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onUndoCloseTab) {
                                    Text("Undo", color = tc.accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.clickable { onDismiss() }
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeLaneButton(
    selected: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accentColor.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier
            .semantics { contentDescription = description }
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShieldBottomSheet(
    activeHost: String,
    isSiteAllowlisted: Boolean,
    anyShieldActive: Boolean,
    adBlockerEnabled: Boolean,
    popupBlockerEnabled: Boolean,
    blockExternalApps: Boolean,
    isDesktopMode: Boolean,
    blockedAdsCount: Int,
    blockedPopupsCount: Int,
    blockedAppsCount: Int,
    adBlockStats: AdBlockStats,
    onToggleSiteShield: (Boolean) -> Unit,
    onAdBlockerChange: (Boolean) -> Unit,
    onPopupBlockerChange: (Boolean) -> Unit,
    onBlockExternalAppsChange: (Boolean) -> Unit,
    onDesktopModeChange: (Boolean) -> Unit,
    onUpdateAdBlockLists: () -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTurboColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (anyShieldActive && !isSiteAllowlisted) tc.accent else tc.textMuted,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "TurboDM Shield", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (adBlockStats.ruleCount > 0) {
                            "$activeHost · ${formatRuleCount(adBlockStats.ruleCount)} rules"
                        } else {
                            "$activeHost · Starter filter active"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (activeHost.contains('.')) {
                ShieldToggleRow(
                    title = "Shield on for $activeHost",
                    subtitle = "Turn off if a download page breaks",
                    checked = !isSiteAllowlisted,
                    onCheckedChange = { shieldsOn -> onToggleSiteShield(!shieldsOn) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShieldStatTile(label = "Trackers", count = blockedAdsCount, modifier = Modifier.weight(1f))
                ShieldStatTile(label = "Popups", count = blockedPopupsCount, modifier = Modifier.weight(1f))
                ShieldStatTile(label = "Hijacks", count = blockedAppsCount, modifier = Modifier.weight(1f))
            }

            OutlinedButton(
                onClick = onUpdateAdBlockLists,
                enabled = !adBlockStats.isUpdating,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (adBlockStats.isUpdating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = tc.accent)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (adBlockStats.isUpdating) "Updating filters…" else "Refresh filter lists")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ShieldToggleRow("Ads & trackers", "EasyList & hosts blocking", adBlockerEnabled, onAdBlockerChange)
            ShieldToggleRow("Popups & redirects", "Stops auto-popunders", popupBlockerEnabled, onPopupBlockerChange)
            ShieldToggleRow("Block app redirects", "Stops intent:// & Store hijacks", blockExternalApps, onBlockExternalAppsChange)

            if (activeHost.contains('.')) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ShieldToggleRow(
                    title = "Desktop site",
                    subtitle = "Remembered for $activeHost",
                    checked = isDesktopMode,
                    onCheckedChange = onDesktopModeChange
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SnifferBottomSheet(
    resources: List<SniffedResource>,
    onDownload: (SniffedResource) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTurboColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (resources.isEmpty()) "Grab" else "Grab (${resources.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                if (resources.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text("Clear", color = tc.textMuted)
                    }
                }
            }

            if (resources.isEmpty()) {
                Text(
                    text = "Nothing downloadable detected yet. Play a video or open a file page.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tc.textMuted,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(resources, key = { it.url }) { resource ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = sniffedCategoryIcon(resource.category),
                                    contentDescription = null,
                                    tint = if (resource.isStreamPlaylist) tc.warning else tc.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = resource.fileName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (resource.isStreamPlaylist) {
                                            "HLS playlist (.m3u8) — stream manifest, not a single MP4"
                                        } else {
                                            cleanHost(resource.url)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (resource.isStreamPlaylist) tc.warning else tc.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (resource.isStreamPlaylist) MaterialTheme.colorScheme.surface else tc.accent,
                                    modifier = Modifier.clickable {
                                        onDownload(resource)
                                        onDismiss()
                                    }
                                ) {
                                    Text(
                                        text = if (resource.isStreamPlaylist) "Copy" else "Grab",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (resource.isStreamPlaylist) MaterialTheme.colorScheme.onSurface else tc.onAccent,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookmarksBottomSheet(
    bookmarks: List<BookmarkEntity>,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit,
    folders: List<BookmarkFolderEntity> = emptyList(),
    currentPageTitle: String? = null,
    currentPageUrl: String? = null,
    onSaveBookmark: (title: String, url: String, folderId: Long?) -> Unit = { _, _, _ -> },
    onUpdateBookmark: (id: Long, title: String, folderId: Long?) -> Unit = { _, _, _ -> },
    onCreateFolder: (name: String, parentFolderId: Long?) -> Unit = { _, _ -> },
    onRenameFolder: (id: Long, name: String) -> Unit = { _, _ -> },
    onDeleteFolder: (folderId: Long) -> Unit = {}
) {
    val tc = LocalTurboColors.current
    var currentFolderId by remember { mutableStateOf<Long?>(null) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<BookmarkFolderEntity?>(null) }
    var deletingFolder by remember { mutableStateOf<BookmarkFolderEntity?>(null) }
    var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var showSaveCurrentDialog by remember { mutableStateOf(false) }
    var folderNameDraft by remember { mutableStateOf("") }

    // If current folder was deleted externally, walk back up to root safely
    val folderMap = remember(folders) { folders.associateBy { it.id } }
    if (currentFolderId != null && folderMap[currentFolderId] == null) {
        currentFolderId = null
    }

    val breadcrumbs = remember(currentFolderId, folderMap) {
        val path = mutableListOf<BookmarkFolderEntity>()
        var cursor = currentFolderId?.let { folderMap[it] }
        val seen = mutableSetOf<Long>()
        while (cursor != null && seen.add(cursor.id)) {
            path.add(0, cursor)
            cursor = cursor.parentFolderId?.let { folderMap[it] }
        }
        path
    }

    val childFolders = remember(folders, currentFolderId) {
        folders
            .filter { it.parentFolderId == currentFolderId }
            .sortedBy { it.name.lowercase() }
    }
    val childBookmarks = remember(bookmarks, currentFolderId) {
        bookmarks.filter { it.folderId == currentFolderId }
    }

    val canBookmarkCurrent = !currentPageUrl.isNullOrBlank() &&
        currentPageUrl.startsWith("http", ignoreCase = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row: Back + Title + New Folder + Add Current Page
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (currentFolderId != null) {
                    IconButton(
                        onClick = { currentFolderId = folderMap[currentFolderId]?.parentFolderId },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Parent folder")
                    }
                }
                Text(
                    text = breadcrumbs.lastOrNull()?.name ?: "Bookmarks",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        folderNameDraft = ""
                        showNewFolderDialog = true
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = "New folder",
                        tint = tc.accent
                    )
                }
                if (canBookmarkCurrent) {
                    IconButton(
                        onClick = { showSaveCurrentDialog = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add current page here",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Breadcrumb bar (Bookmarks > Movies > Sci-Fi)
            if (breadcrumbs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bookmarks",
                        style = MaterialTheme.typography.labelMedium,
                        color = tc.textMuted,
                        modifier = Modifier
                            .clickable { currentFolderId = null }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                    )
                    breadcrumbs.forEachIndexed { idx, folder ->
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = tc.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        val isLast = idx == breadcrumbs.lastIndex
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isLast) tc.accent else tc.textMuted,
                            maxLines = 1,
                            modifier = Modifier
                                .clickable(enabled = !isLast) { currentFolderId = folder.id }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (childFolders.isEmpty() && childBookmarks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = tc.textMuted.copy(alpha = 0.55f),
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = if (currentFolderId == null) "No bookmarks yet." else "This folder is empty.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tc.textMuted
                    )
                    Text(
                        text = "Tap the new folder icon above to organize with folders and subfolders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.textMuted.copy(alpha = 0.8f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(childFolders, key = { "folder_${it.id}" }) { folder ->
                        val subFolderCount = folders.count { it.parentFolderId == folder.id }
                        val itemCount = bookmarks.count { it.folderId == folder.id }
                        var menuOpen by remember { mutableStateOf(false) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { currentFolderId = folder.id }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tc.accentContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = tc.accent,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = buildList {
                                    if (subFolderCount > 0) add("$subFolderCount folder${if (subFolderCount == 1) "" else "s"}")
                                    if (itemCount > 0) add("$itemCount bookmark${if (itemCount == 1) "" else "s"}")
                                }.joinToString(" · ").ifBlank { "Empty folder" }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                                    color = tc.textMuted
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Folder options", tint = tc.textMuted)
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                        onClick = {
                                            menuOpen = false
                                            folderNameDraft = folder.name
                                            renamingFolder = folder
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("New subfolder") },
                                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                                        onClick = {
                                            menuOpen = false
                                            currentFolderId = folder.id
                                            folderNameDraft = ""
                                            showNewFolderDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete folder", color = tc.danger) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = tc.danger) },
                                        onClick = {
                                            menuOpen = false
                                            deletingFolder = folder
                                        }
                                    )
                                }
                            }
                        }
                    }

                    items(childBookmarks, key = { "bm_${it.id}" }) { bookmark ->
                        var menuOpen by remember { mutableStateOf(false) }
                        val host = cleanHost(bookmark.url)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onOpenUrl(bookmark.url)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = host.firstOrNull()?.uppercase() ?: "B",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bookmark.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = host,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Bookmark options", tint = tc.textMuted)
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit / Move folder") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) },
                                        onClick = {
                                            menuOpen = false
                                            editingBookmark = bookmark
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = tc.danger) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = tc.danger) },
                                        onClick = {
                                            menuOpen = false
                                            onDeleteBookmark(bookmark.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = {
                Text(if (currentFolderId == null) "New folder" else "New subfolder")
            },
            text = {
                OutlinedTextField(
                    value = folderNameDraft,
                    onValueChange = { folderNameDraft = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = folderNameDraft.trim()
                        if (trimmed.isNotBlank()) {
                            onCreateFolder(trimmed, currentFolderId)
                        }
                        showNewFolderDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                ) {
                    Text("Create", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    renamingFolder?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingFolder = null },
            title = { Text("Rename folder") },
            text = {
                OutlinedTextField(
                    value = folderNameDraft,
                    onValueChange = { folderNameDraft = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = folderNameDraft.trim()
                        if (trimmed.isNotBlank()) {
                            onRenameFolder(target.id, trimmed)
                        }
                        renamingFolder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingFolder = null }) { Text("Cancel") }
            }
        )
    }

    deletingFolder?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text("Delete \"${target.name}\"?") },
            text = { Text("This will delete this folder along with any subfolders and bookmarks inside it.") },
            confirmButton = {
                Button(
                    onClick = {
                        if (currentFolderId == target.id) currentFolderId = target.parentFolderId
                        onDeleteFolder(target.id)
                        deletingFolder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tc.danger)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolder = null }) { Text("Cancel") }
            }
        )
    }

    editingBookmark?.let { target ->
        BookmarkEditorDialog(
            dialogTitle = "Edit bookmark",
            initialTitle = target.title,
            url = target.url,
            initialFolderId = target.folderId,
            folders = folders,
            onSave = { title, folderId ->
                onUpdateBookmark(target.id, title, folderId)
                editingBookmark = null
            },
            onCreateFolder = onCreateFolder,
            onRemove = {
                onDeleteBookmark(target.id)
                editingBookmark = null
            },
            onDismiss = { editingBookmark = null }
        )
    }

    if (showSaveCurrentDialog && canBookmarkCurrent) {
        val pageUrl = currentPageUrl.orEmpty()
        val existing = bookmarks.firstOrNull { it.url == pageUrl }
        BookmarkEditorDialog(
            dialogTitle = if (existing != null) "Edit bookmark" else "Save bookmark",
            initialTitle = existing?.title ?: currentPageTitle?.ifBlank { cleanHost(pageUrl) } ?: cleanHost(pageUrl),
            url = pageUrl,
            initialFolderId = existing?.folderId ?: currentFolderId,
            folders = folders,
            onSave = { title, folderId ->
                onSaveBookmark(title, pageUrl, folderId)
                showSaveCurrentDialog = false
            },
            onCreateFolder = onCreateFolder,
            onRemove = existing?.let { bm ->
                {
                    onDeleteBookmark(bm.id)
                    showSaveCurrentDialog = false
                }
            },
            onDismiss = { showSaveCurrentDialog = false }
        )
    }
}

private data class FlattenedBookmarkFolder(
    val id: Long,
    val name: String,
    val depth: Int
)

private fun flattenBookmarkFolders(
    folders: List<BookmarkFolderEntity>,
    parentId: Long? = null,
    depth: Int = 0,
    visited: MutableSet<Long> = mutableSetOf()
): List<FlattenedBookmarkFolder> {
    val result = mutableListOf<FlattenedBookmarkFolder>()
    folders
        .filter { it.parentFolderId == parentId }
        .sortedBy { it.name.lowercase() }
        .forEach { folder ->
            if (visited.add(folder.id)) {
                result.add(FlattenedBookmarkFolder(folder.id, folder.name, depth))
                result.addAll(flattenBookmarkFolders(folders, folder.id, depth + 1, visited))
            }
        }
    return result
}

@Composable
internal fun BookmarkEditorDialog(
    dialogTitle: String,
    initialTitle: String,
    url: String,
    initialFolderId: Long?,
    folders: List<BookmarkFolderEntity>,
    onSave: (title: String, folderId: Long?) -> Unit,
    onCreateFolder: (name: String, parentFolderId: Long?) -> Unit,
    onRemove: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val tc = LocalTurboColors.current
    var title by remember(url, initialTitle) { mutableStateOf(initialTitle) }
    var selectedFolderId by remember(url, initialFolderId) { mutableStateOf(initialFolderId) }
    var creatingFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val flatFolders = remember(folders) { flattenBookmarkFolders(folders) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = cleanHost(url),
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FOLDER",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.textMuted
                    )
                    Text(
                        text = if (creatingFolder) "Cancel" else "+ New folder",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = tc.accent,
                        modifier = Modifier.clickable { creatingFolder = !creatingFolder }
                    )
                }

                if (creatingFolder) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            placeholder = { Text("Folder name") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val trimmed = newFolderName.trim()
                                if (trimmed.isNotBlank()) {
                                    onCreateFolder(trimmed, selectedFolderId)
                                    newFolderName = ""
                                    creatingFolder = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                        ) {
                            Text("Add")
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                ) {
                    LazyColumn(contentPadding = PaddingValues(vertical = 4.dp)) {
                        item(key = "root") {
                            val selected = selectedFolderId == null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedFolderId = null }
                                    .background(if (selected) tc.accentContainer else androidx.compose.ui.graphics.Color.Transparent)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = if (selected) tc.accent else tc.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Bookmarks (Root)",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (selected) tc.accent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        items(flatFolders, key = { it.id }) { folder ->
                            val selected = selectedFolderId == folder.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedFolderId = folder.id }
                                    .background(if (selected) tc.accentContainer else androidx.compose.ui.graphics.Color.Transparent)
                                    .padding(
                                        start = (12 + (folder.depth.coerceAtMost(5) * 16)).dp,
                                        end = 12.dp,
                                        top = 9.dp,
                                        bottom = 9.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (selected) tc.accent else tc.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (selected) tc.accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim().ifBlank { cleanHost(url) }, selectedFolderId) },
                colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (onRemove != null) {
                    TextButton(onClick = onRemove) {
                        Text("Remove", color = tc.danger)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryBottomSheet(
    history: List<HistoryEntity>,
    onOpenUrl: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTurboColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "History", style = MaterialTheme.typography.titleMedium)
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear", color = tc.danger)
                    }
                }
            }
            if (history.isEmpty()) {
                Text(
                    text = "No browsing history yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tc.textMuted,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(history, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onOpenUrl(entry.url)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = tc.textMuted, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.host, style = MaterialTheme.typography.bodySmall, color = tc.textMuted, maxLines = 1)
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
    val tc = LocalTurboColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.merge(TabularStyle).copy(fontWeight = FontWeight.Bold),
                color = tc.accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tc.textMuted,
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
    val tc = LocalTurboColors.current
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
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tc.textMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tc.onAccent,
                checkedTrackColor = tc.accent
            )
        )
    }
}

private fun sniffedCategoryIcon(category: DownloadCategory) = when (category) {
    DownloadCategory.VIDEOS -> Icons.Rounded.Movie
    DownloadCategory.MUSIC -> Icons.Rounded.MusicNote
    DownloadCategory.APKS -> Icons.Rounded.Android
    DownloadCategory.DOCUMENTS -> Icons.Rounded.Description
    DownloadCategory.ARCHIVES -> Icons.Rounded.FolderZip
    DownloadCategory.OTHER -> Icons.Rounded.Inventory2
}

internal fun cleanHost(url: String): String {
    if (url.startsWith("turbodm://")) return "Start Page"
    return runCatching { Uri.parse(url).host?.removePrefix("www.") }.getOrNull().orEmpty().ifBlank { url }
}

private fun formatRuleCount(count: Int): String = when {
    count >= 1000 -> "${String.format("%.1f", count / 1000f)}k"
    else -> count.toString()
}
