package com.turbodm.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.components.ChunkProgressBar
import com.turbodm.app.ui.components.DeleteDownloadDialog
import com.turbodm.app.ui.components.HeroStrandVisualizer
import com.turbodm.app.ui.components.SpeedSparkline
import com.turbodm.app.ui.components.TelemetryDetailSheet
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle

@Composable
fun NowScreen(
    downloads: List<DownloadWithChunks>,
    speedHistoryById: Map<Long, List<Long>>,
    aggregateSpeedHistory: List<Long>,
    onAddUrl: () -> Unit,
    onOpenBrowse: () -> Unit,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onCancel: (Long) -> Unit,
    onPauseAll: () -> Unit,
    onDelete: (Long, Boolean) -> Unit,
    onOpen: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current

    val activeItems = remember(downloads) {
        downloads.filter {
            it.task.status == DownloadStatus.DOWNLOADING || it.task.status == DownloadStatus.PROBING
        }
    }
    val failedItems = remember(downloads) {
        downloads.filter { it.task.status == DownloadStatus.FAILED }
    }
    val pausedItems = remember(downloads) {
        downloads.filter { it.task.status == DownloadStatus.PAUSED }
    }
    val queuedItems = remember(downloads) {
        downloads.filter { it.task.status == DownloadStatus.QUEUED }
    }

    var inspectedId by remember { mutableStateOf<Long?>(null) }
    var deleteCandidate by remember { mutableStateOf<DownloadEntity?>(null) }

    val totalSpeed = activeItems.sumOf { it.task.speedBytesPerSec }
    val totalStrands = activeItems.sumOf { it.task.activeThreads }
    val speedFormatted = remember(totalSpeed) { splitSpeedValueAndUnit(totalSpeed) }
    val heroItem = activeItems.firstOrNull()
    val hasAnyWork = activeItems.isNotEmpty() || failedItems.isNotEmpty() || pausedItems.isNotEmpty() || queuedItems.isNotEmpty()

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
        // Minimal header: title + single add button + live strand pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Now",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeItems.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(tc.accent, CircleShape)
                            )
                            Text(
                                text = "${if (totalStrands > 0) totalStrands else heroItem?.task?.connectionCount ?: 0} STRANDS",
                                style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(36.dp)
                        .clickable { onAddUrl() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Paste link",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        if (!hasAnyWork) {
            // Calm, confident empty state (zero bloat)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = tc.accentContainer,
                        border = BorderStroke(1.dp, tc.accentBorder),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = tc.accent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Text(
                        text = "Ready to move fast",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Paste a direct link or browse to grab files over up to 32 parallel strands.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tc.textMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onAddUrl,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent)
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Paste link", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenBrowse,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Rounded.Language, null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Browse")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero live speed + 1:1 strand visualizer
                if (heroItem != null) {
                    item(key = "hero") {
                        val task = heroItem.task
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(
                                modifier = Modifier.clickable { inspectedId = task.id }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = speedFormatted.first,
                                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = speedFormatted.second,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = tc.accent,
                                        modifier = Modifier.padding(bottom = 10.dp)
                                    )
                                }
                                val pct = (task.progressFraction * 100f).toInt()
                                Text(
                                    text = buildString {
                                        append(task.fileName)
                                        append(" · $pct%")
                                        task.etaSeconds?.let { append(" · ${FilenameUtils.formatEta(it)} left") }
                                    },
                                    style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                                    color = tc.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // 1:1 live strand bars card
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { inspectedId = task.id }
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${if (task.activeThreads > 0) task.activeThreads else task.connectionCount} ACTIVE STRANDS",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                                            color = tc.textMuted
                                        )
                                        Text(
                                            text = if (task.totalBytes > 0L) {
                                                "${FilenameUtils.formatBytes(task.downloadedBytes)} / ${FilenameUtils.formatBytes(task.totalBytes)}"
                                            } else {
                                                FilenameUtils.formatBytes(task.downloadedBytes)
                                            },
                                            style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                                            color = tc.textMuted
                                        )
                                    }

                                    HeroStrandVisualizer(
                                        chunks = heroItem.chunks,
                                        fallbackProgress = task.progressFraction,
                                        isPaused = false
                                    )

                                    if (aggregateSpeedHistory.size >= 4) {
                                        SpeedSparkline(
                                            samples = aggregateSpeedHistory,
                                            modifier = Modifier.height(34.dp)
                                        )
                                    }
                                }
                            }

                            // Clean Pause / Stop row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clickable {
                                            if (activeItems.size > 1) onPauseAll() else onPause(task.id)
                                        }
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Pause, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (activeItems.size > 1) "Pause all" else "Pause",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clickable { onCancel(task.id) }
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Stop, null, tint = tc.danger, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = "Stop", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                // Additional active downloads beyond hero
                if (activeItems.size > 1) {
                    item(key = "header_more_active") {
                        Text("ALSO MOVING", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
                    }
                    items(activeItems.drop(1), key = { it.task.id }) { item ->
                        QueueRowCard(
                            item = item,
                            onTap = { inspectedId = item.task.id },
                            onPrimaryAction = { onPause(item.task.id) },
                            onSecondaryAction = { onCancel(item.task.id) }
                        )
                    }
                }

                // Separate FAILED section (never hidden under Paused!)
                if (failedItems.isNotEmpty()) {
                    item(key = "header_failed") {
                        Text(
                            text = "NEEDS ATTENTION (${failedItems.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.danger
                        )
                    }
                    items(failedItems, key = { it.task.id }) { item ->
                        QueueRowCard(
                            item = item,
                            onTap = { inspectedId = item.task.id },
                            onPrimaryAction = { onResume(item.task.id) },
                            onSecondaryAction = { deleteCandidate = item.task }
                        )
                    }
                }

                // Paused section
                if (pausedItems.isNotEmpty()) {
                    item(key = "header_paused") {
                        Text("PAUSED", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
                    }
                    items(pausedItems, key = { it.task.id }) { item ->
                        QueueRowCard(
                            item = item,
                            onTap = { inspectedId = item.task.id },
                            onPrimaryAction = { onResume(item.task.id) },
                            onSecondaryAction = { deleteCandidate = item.task }
                        )
                    }
                }

                // Up Next / Queued section
                if (queuedItems.isNotEmpty()) {
                    item(key = "header_queued") {
                        Text("UP NEXT", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
                    }
                    items(queuedItems, key = { it.task.id }) { item ->
                        QueueRowCard(
                            item = item,
                            onTap = { inspectedId = item.task.id },
                            onPrimaryAction = { onResume(item.task.id) },
                            onSecondaryAction = { deleteCandidate = item.task }
                        )
                    }
                }
            }
        }
        }
    }

    inspectedId?.let { targetId ->
        val found = downloads.firstOrNull { it.task.id == targetId }
        if (found != null) {
            TelemetryDetailSheet(
                item = found,
                speedSamples = speedHistoryById[targetId].orEmpty(),
                onPause = { onPause(targetId) },
                onResume = { onResume(targetId) },
                onOpen = { onOpen(found.task) },
                onShare = { onShare(found.task) },
                onDeleteRequest = { deleteCandidate = it },
                onCopied = onCopied,
                onDismiss = { inspectedId = null }
            )
        } else {
            inspectedId = null
        }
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
private fun QueueRowCard(
    item: DownloadWithChunks,
    onTap: () -> Unit,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit
) {
    val tc = LocalTurboColors.current
    val task = item.task
    val status = task.status
    val isActive = status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PROBING
    val isFailed = status == DownloadStatus.FAILED
    val isPaused = status == DownloadStatus.PAUSED
    val isQueued = status == DownloadStatus.QUEUED

    val accent = when {
        isFailed -> tc.danger
        isPaused || isQueued -> tc.warning
        else -> tc.accent
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isFailed) tc.danger.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTap() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        isActive -> "${FilenameUtils.formatSpeed(task.speedBytesPerSec)} · ${(task.progressFraction * 100).toInt()}%"
                        isFailed -> task.errorMessage?.take(42) ?: "Download failed"
                        isPaused -> "${(task.progressFraction * 100).toInt()}% saved · Paused"
                        else -> "${if (task.totalBytes > 0) FilenameUtils.formatBytes(task.totalBytes) else "Queued"} · Waiting"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                        color = if (isFailed) tc.danger else tc.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onPrimaryAction, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = when {
                            isActive -> Icons.Rounded.Pause
                            isFailed -> Icons.Rounded.Replay
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onSecondaryAction, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove",
                        tint = tc.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isActive || isPaused || isFailed) {
                ChunkProgressBar(
                    chunks = item.chunks.sortedBy { it.chunkIndex },
                    fallbackProgress = task.progressFraction,
                    isCompleted = false,
                    isPaused = isPaused,
                    isFailed = isFailed,
                    barHeight = 4.dp
                )
            }
        }
    }
}

private fun splitSpeedValueAndUnit(bytesPerSec: Long): Pair<String, String> {
    val full = FilenameUtils.formatSpeed(bytesPerSec)
    val parts = full.split(' ')
    return if (parts.size >= 2) parts[0] to parts[1] else full to ""
}
