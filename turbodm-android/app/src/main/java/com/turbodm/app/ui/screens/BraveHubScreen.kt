package com.turbodm.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodm.app.browser.BraveLauncher
import com.turbodm.app.browser.DownloadInterceptor
import com.turbodm.app.data.db.DownloadWithChunks
import com.turbodm.app.data.db.HistoryEntity
import com.turbodm.app.data.model.SearchEngine
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle

private data class HubShortcut(
    val label: String,
    val url: String,
    val icon: ImageVector
)

private val hubShortcuts = listOf(
    HubShortcut("Brave Search", "https://search.brave.com", Icons.Rounded.Search),
    HubShortcut("GitHub", "https://github.com", Icons.Rounded.Code),
    HubShortcut("APKMirror", "https://www.apkmirror.com", Icons.Rounded.Download),
    HubShortcut("F-Droid", "https://f-droid.org", Icons.Rounded.Android),
    HubShortcut("Archive", "https://archive.org", Icons.Rounded.Archive),
    HubShortcut("Reddit", "https://www.reddit.com", Icons.Rounded.Forum),
    HubShortcut("Wikipedia", "https://www.wikipedia.org", Icons.Rounded.MenuBook),
    HubShortcut("DuckDuckGo", "https://duckduckgo.com", Icons.Rounded.Security)
)

@Composable
fun BraveHubScreen(
    searchEngine: SearchEngine,
    history: List<HistoryEntity>,
    activeDownload: DownloadWithChunks?,
    isVisible: Boolean,
    onRecordHistory: (title: String, url: String) -> Unit,
    onOpenNowTab: () -> Unit,
    onGrabUrl: (String) -> Unit,
    onOpenBuiltInSniffer: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current

    val detectedBrowser = remember(isVisible) { BraveLauncher.detectBrowser(context) }
    val browserLabel = detectedBrowser?.label ?: "Browser"

    var query by remember { mutableStateOf("") }
    var clipboardUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            val clip = runCatching { clipboard.getText()?.text?.trim() }.getOrNull()
            clipboardUrl = clip?.takeIf { DownloadInterceptor.isHttpUrl(it) }
        }
    }

    fun launchQueryOrUrl(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val resolved = resolveHubUrl(trimmed, searchEngine)
        focusManager.clearFocus()
        val host = runCatching { Uri.parse(resolved).host?.removePrefix("www.") }.getOrNull() ?: resolved
        onRecordHistory(host, resolved)
        val ok = BraveLauncher.openInCustomTab(context, resolved)
        if (!ok) {
            onShowMessage("Could not launch $browserLabel")
        } else {
            query = ""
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header + Brave connected badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Browse",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (detectedBrowser?.isBrave == true) tc.accentContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (detectedBrowser?.isBrave == true) tc.accentBorder else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    if (detectedBrowser != null) tc.accent else tc.warning,
                                    CircleShape
                                )
                        )
                        Text(
                            text = if (detectedBrowser != null) "$browserLabel linked" else "No browser found",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (detectedBrowser?.isBrave == true) tc.accent else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Always-visible, never-collapsing search / URL bar that opens directly in real Brave
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = tc.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(tc.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { launchQueryOrUrl(query) }),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text(
                                        text = "Search or enter URL in $browserLabel…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tc.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = tc.textMuted, modifier = Modifier.size(18.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tc.accent,
                            modifier = Modifier
                                .clickable { launchQueryOrUrl(query) }
                                .padding(end = 4.dp)
                        ) {
                            Text(
                                text = "Go",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = tc.onAccent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val clip = clipboard.getText()?.text?.trim().orEmpty()
                                if (clip.isNotEmpty()) query = clip
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = tc.accent, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            // Primary action buttons: Launch full Brave + Grab link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { BraveLauncher.openBraveApp(context) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open $browserLabel", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onGrabUrl(clipboardUrl.orEmpty()) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Paste link")
                }
            }

            // Smart Clipboard Grab Card when user copied a link in Brave
            if (!clipboardUrl.isNullOrBlank()) {
                val clip = clipboardUrl!!
                val host = runCatching { Uri.parse(clip).host?.removePrefix("www.") }.getOrNull() ?: clip
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = tc.accentContainer,
                    border = BorderStroke(1.dp, tc.accentBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onGrabUrl(clip) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tc.accent, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Copied link ready",
                                style = MaterialTheme.typography.titleSmall,
                                color = tc.accent
                            )
                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Grab",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = tc.accent
                        )
                    }
                }
            }

            // Live download mini-card
            if (activeDownload != null) {
                val task = activeDownload.task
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = task.fileName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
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

            // How to grab directly from Brave (super crisp, 1-card tip)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = tc.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "How to download from $browserLabel",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "In $browserLabel, tap Share → TurboDM Grab (or copy any link and come back). You get full Brave speed, Shields & logins — TurboDM accelerates the file over 32 strands.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.textMuted
                        )
                    }
                }
            }

            // Quick launch shortcuts
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("OPEN IN ${browserLabel.uppercase()}", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
                val rows = hubShortcuts.chunked(4)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { launchQueryOrUrl(item.url) },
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
                                                imageVector = item.icon,
                                                contentDescription = item.label,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.label,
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

            // Recent pages launched via Brave Hub
            if (history.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("RECENT", style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        history.take(8).forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(168.dp)
                                    .clickable { launchQueryOrUrl(entry.url) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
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

            // Optional fallback for protected/sniffable pages
            OutlinedButton(
                onClick = onOpenBuiltInSniffer,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open built-in sniffer (for protected links)")
            }
        }
    }
}

private fun resolveHubUrl(input: String, engine: SearchEngine): String {
    if (input.startsWith("http://", ignoreCase = true) || input.startsWith("https://", ignoreCase = true)) {
        return input
    }
    val hasSpaces = input.contains(' ')
    val looksLikeDomain = !hasSpaces && input.contains('.') && !input.endsWith('.')
    return if (looksLikeDomain) {
        "https://$input"
    } else {
        "${engine.searchUrlPrefix}${Uri.encode(input)}"
    }
}
