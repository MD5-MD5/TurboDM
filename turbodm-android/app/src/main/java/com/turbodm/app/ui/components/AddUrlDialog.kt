package com.turbodm.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import com.turbodm.app.browser.DownloadInterceptor

@Composable
fun AddUrlDialog(
    initialUrl: String = "",
    onConfirm: (url: String, customFileName: String?, referer: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var fileNameInput by remember { mutableStateOf("") }
    var refererInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Add Download URL") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        validationError = null
                    },
                    label = { Text("Download URL") },
                    placeholder = { Text("https://example.com/file.zip") },
                    isError = validationError != null,
                    supportingText = validationError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotEmpty()) {
                                    urlInput = pasted
                                    validationError = null
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Paste URL"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = { fileNameInput = it },
                    label = { Text("File name (optional)") },
                    placeholder = { Text("Auto-detected from server") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = refererInput,
                    onValueChange = { refererInput = it },
                    label = { Text("Referer URL (optional)") },
                    placeholder = { Text("For protected download links") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Text(
                        text = "Tip: Paste any direct http/https file link. TurboDM will probe size & resume support automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = urlInput.trim()
                    val normalized = if (
                        trimmed.startsWith("http://", ignoreCase = true) ||
                        trimmed.startsWith("https://", ignoreCase = true)
                    ) {
                        trimmed
                    } else if (trimmed.contains('.') && !trimmed.contains(' ')) {
                        "https://$trimmed"
                    } else {
                        trimmed
                    }

                    if (!DownloadInterceptor.isHttpUrl(normalized)) {
                        validationError = "Enter a valid http:// or https:// URL"
                        return@Button
                    }

                    onConfirm(
                        normalized,
                        fileNameInput.trim().takeIf { it.isNotEmpty() },
                        refererInput.trim().takeIf { it.isNotEmpty() }
                    )
                }
            ) {
                Icon(imageVector = Icons.Rounded.Link, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Fetch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
