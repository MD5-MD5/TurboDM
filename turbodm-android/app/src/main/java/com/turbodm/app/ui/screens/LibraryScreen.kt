package com.turbodm.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.components.DeleteDownloadDialog
import com.turbodm.app.ui.components.TelemetryDetailSheet
import com.turbodm.app.ui.components.formatReceiptLine
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle

private enum class LibrarySort(val label: String) {
    NEWEST("Newest"),
    LARGEST("Largest"),
    NAME("Name")
}

@Composable
fun LibraryScreen(
    downloads: List<DownloadWithChunks>,
    onPlayMedia: (DownloadEntity) -> Unit,
    onOpenExternal: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit,
    onDelete: (Long, Boolean) -> Unit,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val completed = remember(downloads) {
        downloads.filter { it.task.status == DownloadStatus.COMPLETED }
    }

    var selectedCategory by remember { mutableStateOf<DownloadCategory?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(LibrarySort.NEWEST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<DownloadEntity?>(null) }
    var inspectedItem by remember { mutableStateOf<DownloadWithChunks?>(null) }

    val totalSavedBytes = remember(completed) {
        completed.sumOf { it.task.totalBytes.coerceAtLeast(it.task.downloadedBytes) }
    }

    val filtered = remember(completed, selectedCategory, searchQuery, sortMode) {
        completed
            .filter { selectedCategory == null || it.task.category == selectedCategory }
            .filter {
                searchQuery.isBlank() || it.task.fileName.contains(searchQuery.trim(), ignoreCase = true)
            }
            .let { list ->
                when (sortMode) {
                    LibrarySort.NEWEST -> list.sortedByDescending { it.task.completedAt ?: it.task.updatedAt }
                    LibrarySort.LARGEST -> list.sortedByDescending { it.task.totalBytes }
                    LibrarySort.NAME -> list.sortedBy { it.task.fileName.lowercase() }
                }
            }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search library"
                    )
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.Rounded.Sort, contentDescription = "Sort")
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        LibrarySort.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.label,
                                        color = if (sortMode == mode) tc.accent else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = { sortMode = mode; showSortMenu = false }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = searchOpen) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp)
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(tc.accent),
                        decorationBox = { inner ->
                            Box {
                                if (searchQuery.isEmpty()) {
                                    Text("Search files…", style = MaterialTheme.typography.bodyMedium, color = tc.textMuted)
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Category pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibraryFilterPill(
                label = "All",
                selected = selectedCategory == null,
                onClick = { selectedCategory = null }
            )
            DownloadCategory.entries.forEach { cat ->
                if (cat != DownloadCategory.OTHER || completed.any { it.task.category == DownloadCategory.OTHER }) {
                    LibraryFilterPill(
                        label = cat.label,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat }
                    )
                }
            }
        }

        // Storage summary strip
        if (completed.isNotEmpty()) {
            Text(
                text = "${FilenameUtils.formatBytes(totalSavedBytes)} saved · ${completed.size} ${if (completed.size == 1) "file" else "files"}",
                style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                color = tc.textMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (completed.isEmpty()) "No files yet" else "No matching files",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (completed.isEmpty()) {
                            "Finished downloads land here organized by type, ready to play or install."
                        } else {
                            "Try a different category or search term."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = tc.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.task.id }) { item ->
                    LibraryItemRow(
                        item = item,
                        onTap = { inspectedItem = item },
                        onPlay = { onPlayMedia(item.task) },
                        onOpenExternal = { onOpenExternal(item.task) },
                        onShare = { onShare(item.task) },
                        onDeleteRequest = { deleteCandidate = item.task }
                    )
                }
            }
        }
        }
    }

    inspectedItem?.let { item ->
        TelemetryDetailSheet(
            item = item,
            speedSamples = emptyList(),
            onPause = {},
            onResume = {},
            onOpen = {
                if (item.task.category == DownloadCategory.VIDEOS || item.task.category == DownloadCategory.MUSIC) {
                    onPlayMedia(item.task)
                } else {
                    onOpenExternal(item.task)
                }
            },
            onShare = { onShare(item.task) },
            onDeleteRequest = { deleteCandidate = it },
            onCopied = onCopied,
            onDismiss = { inspectedItem = null }
        )
    }

    deleteCandidate?.let { task ->
        DeleteDownloadDialog(
            task = task,
            onConfirm = { deleteFromDisk ->
                onDelete(task.id, deleteFromDisk)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun LibraryFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tc = LocalTurboColors.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) tc.accent else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) tc.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun LibraryItemRow(
    item: DownloadWithChunks,
    onTap: () -> Unit,
    onPlay: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val tc = LocalTurboColors.current
    val task = item.task
    val isPlayable = task.category == DownloadCategory.VIDEOS || task.category == DownloadCategory.MUSIC
    val isApk = task.category == DownloadCategory.APKS
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTap() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = libraryIcon(task.category),
                        contentDescription = null,
                        tint = if (isPlayable || isApk) tc.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = task.fileName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatReceiptLine(task),
                    style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                    color = tc.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when {
                isPlayable -> {
                    Surface(
                        shape = CircleShape,
                        color = tc.accentContainer,
                        border = BorderStroke(1.dp, tc.accentBorder),
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { onPlay() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                tint = tc.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                isApk -> {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = tc.accent,
                        modifier = Modifier.clickable { onOpenExternal() }
                    ) {
                        Text(
                            text = "Install",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = tc.onAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                else -> {
                    IconButton(onClick = onOpenExternal, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = tc.textMuted, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (isPlayable) {
                        DropdownMenuItem(
                            text = { Text("Open in another app") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                            onClick = { showMenu = false; onOpenExternal() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Rounded.Share, null) },
                        onClick = { showMenu = false; onShare() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = tc.danger) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = tc.danger) },
                        onClick = { showMenu = false; onDeleteRequest() }
                    )
                }
            }
        }
    }
}

private fun libraryIcon(category: DownloadCategory) = when (category) {
    DownloadCategory.VIDEOS -> Icons.Rounded.Movie
    DownloadCategory.MUSIC -> Icons.Rounded.MusicNote
    DownloadCategory.APKS -> Icons.Rounded.Android
    DownloadCategory.DOCUMENTS -> Icons.Rounded.Description
    DownloadCategory.ARCHIVES -> Icons.Rounded.FolderZip
    DownloadCategory.OTHER -> Icons.Rounded.Inventory2
}
