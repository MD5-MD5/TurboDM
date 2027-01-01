package com.turbodm.app.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelemetryDetailSheet(
    item: DownloadWithChunks,
    speedSamples: List<Long>,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDeleteRequest: (DownloadEntity) -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTurboColors.current
    val clipboard = LocalClipboardManager.current
    val task = item.task
    val status = task.status
    val isActive = status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PROBING
    val isCompleted = status == DownloadStatus.COMPLETED
    val isFailed = status == DownloadStatus.FAILED
    val host = runCatching { Uri.parse(task.finalUrl).host }.getOrNull().orEmpty().ifBlank { "Direct" }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = task.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$host · ${task.category.label} · ${status.name.lowercase().replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isActive -> tc.accent
                        isCompleted -> tc.success
                        isFailed -> tc.danger
                        else -> tc.warning
                    }
                )
            }

            // Key stat tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell(
                    label = if (isActive) "SPEED" else "AVG SPEED",
                    value = if (isActive) {
                        FilenameUtils.formatSpeed(task.speedBytesPerSec)
                    } else {
                        computeAverageSpeed(task)
                    },
                    accent = isActive,
                    modifier = Modifier.weight(1f)
                )
                StatCell(
                    label = "SIZE",
                    value = if (task.totalBytes > 0L) FilenameUtils.formatBytes(task.totalBytes) else "Unknown",
                    modifier = Modifier.weight(1f)
                )
                StatCell(
                    label = "STRANDS",
                    value = "${if (isActive && task.activeThreads > 0) task.activeThreads else task.connectionCount}",
                    modifier = Modifier.weight(0.75f)
                )
            }

            // 60s Live Speed Sparkline (real sampled history)
            if (speedSamples.size >= 2) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "LIVE SPEED · LAST ${speedSamples.size}S",
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.textMuted
                        )
                        SpeedSparkline(
                            samples = speedSamples,
                            modifier = Modifier.height(78.dp)
                        )
                    }
                }
            }

            // Real chunk map
            if (item.chunks.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val doneCount = item.chunks.count { it.completed }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "STRAND MAP",
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.textMuted
                            )
                            Text(
                                text = "$doneCount / ${item.chunks.size} complete",
                                style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                                color = tc.textMuted
                            )
                        }
                        StrandCellGrid(chunks = item.chunks)
                    }
                }
            }

            if (isFailed && !task.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tc.danger.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, tc.danger.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = task.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.danger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Source URL copy row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = task.finalUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(task.finalUrl))
                        onCopied()
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy URL",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        onDismiss()
                        onDeleteRequest(task)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete",
                        tint = tc.danger
                    )
                }

                if (isCompleted) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onShare()
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onOpen()
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text("Open", fontWeight = FontWeight.Bold)
                    }
                } else if (isActive) {
                    Button(
                        onClick = {
                            onPause()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pause")
                    }
                } else {
                    Button(
                        onClick = {
                            onResume()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (isFailed) Icons.Rounded.Replay else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isFailed) "Retry" else "Resume", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    accent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.merge(TabularStyle),
                color = if (accent) tc.accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun formatReceiptLine(task: DownloadEntity): String {
    val size = if (task.totalBytes > 0L) FilenameUtils.formatBytes(task.totalBytes) else FilenameUtils.formatBytes(task.downloadedBytes)
    val completedAt = task.completedAt
    val elapsedMs = if (completedAt != null && completedAt > task.createdAt) completedAt - task.createdAt else 0L
    val elapsedSec = elapsedMs / 1000.0
    val duration = when {
        elapsedSec >= 60.0 -> "${(elapsedSec / 60).toInt()}m ${(elapsedSec % 60).toInt()}s"
        elapsedSec >= 1.0 -> "${elapsedSec.toInt()}s"
        else -> null
    }
    val avgSpeed = if (elapsedSec >= 1.0 && task.totalBytes > 0L) {
        FilenameUtils.formatSpeed((task.totalBytes / elapsedSec).toLong()) + " avg"
    } else null

    return buildList {
        add(size)
        if (duration != null) add(duration)
        if (task.supportsRanges && task.connectionCount > 1) add("${task.connectionCount} strands")
        if (avgSpeed != null) add(avgSpeed)
    }.joinToString(" · ")
}

private fun computeAverageSpeed(task: DownloadEntity): String {
    val completedAt = task.completedAt ?: return "—"
    val elapsedSec = (completedAt - task.createdAt) / 1000.0
    if (elapsedSec < 0.5 || task.totalBytes <= 0L) return "—"
    return FilenameUtils.formatSpeed((task.totalBytes / elapsedSec).toLong())
}
