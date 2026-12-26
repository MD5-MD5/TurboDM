package com.turbodm.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.components.DownloadItemCard

@Composable
fun DownloadsScreen(
    downloads: List<DownloadWithChunks>,
    onAddUrl: () -> Unit,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onCancel: (Long) -> Unit,
    onOpen: (DownloadEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onPauseAll: () -> Unit,
    onClearCompleted: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableIntStateOf(0) }
    val filters = listOf("Active", "Paused", "Queued", "Done")

    val activeItems = remember(downloads) {
        downloads.filter {
            it.task.status == DownloadStatus.DOWNLOADING || it.task.status == DownloadStatus.PROBING
        }
    }
    val pausedItems = remember(downloads) {
        downloads.filter {
            it.task.status == DownloadStatus.PAUSED || it.task.status == DownloadStatus.FAILED
        }
    }
    val queuedItems = remember(downloads) {
        downloads.filter { it.task.status == DownloadStatus.QUEUED }
    }
    val completedItems = remember(downloads) {
        downloads.filter {
            it.task.status == DownloadStatus.COMPLETED || it.task.status == DownloadStatus.CANCELLED
        }
    }

    val displayed = when (selectedFilter) {
        0 -> activeItems
        1 -> pausedItems
        2 -> queuedItems
        else -> completedItems
    }

    val totalSpeed = activeItems.sumOf { it.task.speedBytesPerSec }
    val totalThreads = activeItems.sumOf { it.task.activeThreads }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Downloads",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (activeItems.isNotEmpty()) {
                                    "${FilenameUtils.formatSpeed(totalSpeed)} · $totalThreads active threads"
                                } else {
                                    "${downloads.size} total items · Downloads/TurboDM"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onAddUrl) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add download URL")
                            }
                            if (activeItems.isNotEmpty()) {
                                IconButton(onClick = onPauseAll) {
                                    Icon(Icons.Rounded.Pause, contentDescription = "Pause all")
                                }
                            }
                            if (completedItems.isNotEmpty()) {
                                IconButton(onClick = onClearCompleted) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear completed")
                                }
                            }
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                            }
                        }
                    }

                    TabRow(
                        selectedTabIndex = selectedFilter,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        val counts = listOf(activeItems.size, pausedItems.size, queuedItems.size, completedItems.size)
                        filters.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedFilter == index,
                                onClick = { selectedFilter = index },
                                text = {
                                    Text(
                                        text = "$title (${counts[index]})",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selectedFilter == index) FontWeight.SemiBold else FontWeight.Medium
                                        )
                                    )
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            if (displayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when (selectedFilter) {
                                0 -> "No active downloads"
                                1 -> "No paused downloads"
                                2 -> "Queue is empty"
                                else -> "No completed files yet"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Paste a direct download link or browse inside the Browser tab to capture and accelerate files automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onAddUrl) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text("Paste Download URL", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayed, key = { it.task.id }) { item ->
                        DownloadItemCard(
                            item = item,
                            onPause = { onPause(item.task.id) },
                            onResume = { onResume(item.task.id) },
                            onCancel = { onCancel(item.task.id) },
                            onOpen = { onOpen(item.task) },
                            onDelete = { onDelete(item.task.id) }
                        )
                    }
                }
            }
        }

        if (displayed.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = onAddUrl,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add URL") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            )
        }
    }
}
