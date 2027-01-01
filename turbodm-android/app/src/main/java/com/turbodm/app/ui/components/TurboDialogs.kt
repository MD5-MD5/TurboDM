package com.turbodm.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodm.app.data.db.DownloadEntity
import com.turbodm.app.data.model.DownloadStatus
import com.turbodm.app.ui.theme.LocalTurboColors

@Composable
fun DeleteDownloadDialog(
    task: DownloadEntity,
    onConfirm: (deleteFromDisk: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTurboColors.current
    val hasSavedFile = task.status == DownloadStatus.COMPLETED && !task.savedUri.isNullOrBlank()
    var deleteFromDisk by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Remove download?", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = task.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasSavedFile) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deleteFromDisk = !deleteFromDisk },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = deleteFromDisk,
                            onCheckedChange = { deleteFromDisk = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = tc.danger,
                                checkmarkColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        Text(
                            text = "Also delete file from device",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(deleteFromDisk) },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tc.danger,
                    contentColor = MaterialTheme.colorScheme.background
                )
            ) {
                Text(if (deleteFromDisk) "Delete file" else "Remove", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tc.textMuted)
            }
        }
    )
}

@Composable
fun ClearBrowsingDataDialog(
    activeHost: String?,
    onClearThisSite: (String) -> Unit,
    onClearEverything: () -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTurboColors.current
    val canClearSite = !activeHost.isNullOrBlank() && activeHost.contains('.')

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Clear browsing data?", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (canClearSite) {
                        "Choose whether to wipe cookies & history for $activeHost only, or clear everything."
                    } else {
                        "This removes all cookies, cache, and browsing history. Your downloads and bookmarks stay safe."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.textMuted
                )
                if (canClearSite) {
                    OutlinedButton(
                        onClick = {
                            onClearThisSite(activeHost!!)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear $activeHost only", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onClearEverything()
                    onDismiss()
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tc.danger,
                    contentColor = MaterialTheme.colorScheme.background
                )
            ) {
                Text("Clear all", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tc.textMuted)
            }
        }
    )
}
