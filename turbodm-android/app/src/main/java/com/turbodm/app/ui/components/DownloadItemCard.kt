package com.turbodm.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.engine.FilenameUtils

@Composable
fun DownloadItemCard(
    item: DownloadWithChunks,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val task = item.task
    val status = task.status
    val isActive = status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PROBING
    val isCompleted = status == DownloadStatus.COMPLETED
    val isPaused = status == DownloadStatus.PAUSED
    val isQueued = status == DownloadStatus.QUEUED
    val isFailed = status == DownloadStatus.FAILED

    val statusColor = when (status) {
        DownloadStatus.DOWNLOADING, DownloadStatus.PROBING -> MaterialTheme.colorScheme.primary
        DownloadStatus.COMPLETED -> Color(0xFF16A34A)
        DownloadStatus.PAUSED, DownloadStatus.QUEUED -> Color(0xFFD97706)
        DownloadStatus.FAILED, DownloadStatus.CANCELLED -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = categoryIcon(task.category),
                    contentDescription = task.category.label,
                    tint = statusColor,
                    modifier = Modifier.size(24.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(task.category.folderName)
                            append(" · ")
                            append(statusLabel(status))
                            if (isActive && task.activeThreads > 0) {
                                append(" · ${task.activeThreads} conn")
                            } else if (task.supportsRanges && !isCompleted) {
                                append(" · ${task.connectionCount} conn")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Controls
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isActive) {
                        IconButton(onClick = onPause, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel", modifier = Modifier.size(18.dp))
                        }
                    } else if (isPaused || isQueued) {
                        IconButton(onClick = onResume, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(19.dp))
                        }
                    } else if (isFailed) {
                        IconButton(onClick = onResume, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Replay, contentDescription = "Retry", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(19.dp))
                        }
                    } else if (isCompleted) {
                        IconButton(onClick = onOpen, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open file", modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(19.dp))
                        }
                    } else {
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            if (!isCompleted) {
                ChunkProgressBar(
                    chunks = item.chunks.sortedBy { it.chunkIndex },
                    fallbackProgress = task.progressFraction,
                    isCompleted = isCompleted,
                    isPaused = isPaused || isQueued
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sizeText = if (task.totalBytes > 0L) {
                    "${FilenameUtils.formatBytes(task.downloadedBytes)} / ${FilenameUtils.formatBytes(task.totalBytes)}"
                } else {
                    FilenameUtils.formatBytes(task.downloadedBytes)
                }
                Text(
                    text = if (isCompleted) {
                        task.savedDisplayPath ?: sizeText
                    } else {
                        sizeText
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                val rightStat = when {
                    isActive -> "${FilenameUtils.formatSpeed(task.speedBytesPerSec)} · ETA ${FilenameUtils.formatEta(task.etaSeconds)}"
                    isPaused -> "${(task.progressFraction * 100f).toInt()}% saved"
                    isQueued -> "Waiting in queue"
                    isFailed -> task.errorMessage?.take(28) ?: "Failed"
                    isCompleted -> FilenameUtils.formatBytes(task.totalBytes)
                    else -> "Cancelled"
                }
                Text(
                    text = rightStat,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun statusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.QUEUED -> "Queued"
    DownloadStatus.PROBING -> "Probing"
    DownloadStatus.DOWNLOADING -> "Downloading"
    DownloadStatus.PAUSED -> "Paused"
    DownloadStatus.COMPLETED -> "Completed"
    DownloadStatus.FAILED -> "Failed"
    DownloadStatus.CANCELLED -> "Cancelled"
}

private fun categoryIcon(category: DownloadCategory): ImageVector = when (category) {
    DownloadCategory.VIDEOS -> Icons.Rounded.Movie
    DownloadCategory.MUSIC -> Icons.Rounded.MusicNote
    DownloadCategory.APKS -> Icons.Rounded.Android
    DownloadCategory.DOCUMENTS -> Icons.Rounded.Description
    DownloadCategory.ARCHIVES -> Icons.Rounded.FolderZip
    DownloadCategory.OTHER -> Icons.Rounded.Inventory2
}
