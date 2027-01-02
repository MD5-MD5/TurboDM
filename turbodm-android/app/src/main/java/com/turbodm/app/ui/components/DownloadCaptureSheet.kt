package com.turbodm.app.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.turbodm.app.browser.MediaSniffer
import com.turbodm.app.data.model.CapturedDownload
import com.turbodm.app.data.model.DownloadCategory
import com.turbodm.app.data.model.SpeedPreset
import com.turbodm.app.data.model.VideoVariantOption
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadCaptureSheet(
    captured: CapturedDownload,
    defaultConnections: Int,
    onStart: (fileName: String, connectionCount: Int) -> Unit,
    onOpenInBrowser: (url: String) -> Unit,
    onDismiss: () -> Unit,
    onVariantSelected: (VideoVariantOption) -> Unit = {},
    onCopyStreamUrl: (String) -> Unit = {}
) {
    val tc = LocalTurboColors.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val directVariants = remember(captured.videoVariants) {
        captured.videoVariants.filter { !it.isStreamPlaylist }
    }
    val streamVariants = remember(captured.videoVariants) {
        captured.videoVariants.filter { it.isStreamPlaylist }
    }
    val hasVideoVariants = captured.videoVariants.isNotEmpty()
    val isStreamOnly = hasVideoVariants && directVariants.isEmpty()

    val sheetKey = remember(hasVideoVariants, captured.videoVariants.map { it.url }, if (hasVideoVariants) "" else captured.url) {
        if (hasVideoVariants) {
            captured.videoVariants.joinToString("|") { it.url }
        } else {
            captured.url
        }
    }

    var fileName by remember(sheetKey) { mutableStateOf(captured.suggestedFileName) }
    var userEditedName by remember(sheetKey) { mutableStateOf(false) }
    var strands by remember(sheetKey) { mutableIntStateOf(defaultConnections.coerceIn(1, 32)) }
    var showDetails by remember(sheetKey) { mutableStateOf(false) }

    LaunchedEffect(captured.suggestedFileName) {
        if (!userEditedName && captured.suggestedFileName.isNotBlank()) {
            fileName = captured.suggestedFileName
        }
    }

    val detectedCategory = remember(fileName, captured.mimeType) {
        DownloadCategory.detect(fileName, captured.mimeType)
    }
    val looksLikeHtmlPage = remember(captured.mimeType, captured.isProbing, isStreamOnly) {
        val m = captured.mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        !captured.isProbing && !isStreamOnly && (m == "text/html" || m == "application/xhtml+xml")
    }
    val hostLabel = remember(captured.url) {
        runCatching { Uri.parse(captured.url).host }.getOrNull().orEmpty().ifBlank { captured.url }
    }
    val durationLabel = remember(captured.videoVariants, captured.url) {
        val dur = captured.videoVariants.firstOrNull { it.url == captured.url }?.durationSec
            ?: captured.videoVariants.firstOrNull { it.durationSec > 0 }?.durationSec
            ?: 0
        MediaSniffer.formatDuration(dur)
    }
    val canAccelerate = !isStreamOnly && (captured.supportsRanges || captured.isProbing)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            // File header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isStreamOnly) Icons.Rounded.Stream else captureCategoryIcon(detectedCategory),
                            contentDescription = null,
                            tint = if (isStreamOnly) tc.warning else tc.accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isStreamOnly) "Adaptive stream detected" else fileName.ifBlank { captured.suggestedFileName },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = buildString {
                                append(hostLabel)
                                append(" · ")
                                append(if (isStreamOnly) "Stream" else detectedCategory.label)
                                if (!durationLabel.isNullOrBlank()) {
                                    append(" · ")
                                    append(durationLabel)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tc.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!isStreamOnly) {
                            if (captured.isProbing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(11.dp),
                                    strokeWidth = 1.5.dp,
                                    color = tc.accent
                                )
                            } else if (captured.contentLength > 0L) {
                                Text(
                                    text = "· ${FilenameUtils.formatBytes(captured.contentLength)}",
                                    style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Video format & resolution picker
            if (directVariants.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "FORMAT & RESOLUTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.textMuted
                        )
                        Text(
                            text = "${directVariants.size} available",
                            style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                            color = tc.textMuted
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        directVariants.forEach { variant ->
                            val isSelected = variant.url == captured.url
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) tc.accentContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) tc.accent else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (userEditedName) {
                                            val customBase = fileName.substringBeforeLast('.', fileName)
                                                .ifBlank { "video" }
                                            val nextExt = variant.formatLabel.lowercase()
                                                .takeIf { it in setOf("mp4", "webm", "mkv", "mov", "m4v", "avi", "flv", "3gp") }
                                                ?: variant.suggestedFileName?.substringAfterLast('.', "mp4").orEmpty().ifBlank { "mp4" }
                                            fileName = "$customBase.$nextExt"
                                        } else if (!variant.suggestedFileName.isNullOrBlank()) {
                                            fileName = variant.suggestedFileName
                                        }
                                        onVariantSelected(variant)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) tc.accent else MaterialTheme.colorScheme.background
                                    ) {
                                        Text(
                                            text = variant.resolutionLabel ?: "Auto",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularStyle).copy(fontWeight = FontWeight.Bold),
                                            color = if (isSelected) tc.onAccent else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = variant.formatLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (isSelected) tc.accent else MaterialTheme.colorScheme.onSurface
                                            )
                                            val dur = MediaSniffer.formatDuration(variant.durationSec)
                                            if (!dur.isNullOrBlank()) {
                                                Text(
                                                    text = "· $dur",
                                                    style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                                                    color = tc.textMuted
                                                )
                                            }
                                        }
                                        Text(
                                            text = variant.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tc.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = when {
                                            isSelected && captured.isProbing && variant.sizeBytes <= 0L -> "…"
                                            isSelected && captured.contentLength > 0L -> FilenameUtils.formatBytes(captured.contentLength)
                                            variant.sizeBytes > 0L -> FilenameUtils.formatBytes(variant.sizeBytes)
                                            else -> "Size N/A"
                                        },
                                        style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else tc.textMuted,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = tc.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Phase 1 honest adaptive stream list (HLS .m3u8 / DASH .mpd) — Copy link only
            if (streamVariants.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isStreamOnly) "DETECTED STREAM LINKS" else "ADAPTIVE STREAMS (LINK ONLY)",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.textMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tc.warning.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, tc.warning.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "HLS/DASH playlists can't be saved as a single MP4 directly. Copy the stream link below to open or save it in an external player.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.textMuted
                            )
                            streamVariants.forEach { stream ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = tc.warning.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = "Stream (.${stream.formatLabel.lowercase()})",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = tc.warning,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stream.resolutionLabel ?: stream.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(stream.url))
                                            onCopyStreamUrl(stream.url)
                                        },
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Copy")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Calm single-line HTML warning
            if (looksLikeHtmlPage) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tc.warning.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, tc.warning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = tc.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "This is a page, not a file.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { onOpenInBrowser(captured.url) },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open")
                        }
                    }
                }
            }

            if (!isStreamOnly) {
                // Inline rename field when choosing from detected video formats/resolutions
                if (directVariants.isNotEmpty()) {
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = {
                            userEditedName = true
                            fileName = it
                        },
                        label = { Text("File name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                // Eco / Balanced / Turbo presets
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ACCELERATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.textMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpeedPreset.entries.forEach { preset ->
                            val isSelected = canAccelerate && strands == preset.strands
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) tc.accentContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) tc.accent else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = canAccelerate) { strands = preset.strands }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) tc.accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = tc.accent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${preset.strands} strands",
                                        style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                                        color = tc.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Collapsible Details row (filename for non-video grabs, 1-32 strand slider, folder, referer)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDetails = !showDetails }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val rangeLabel = when {
                                captured.isProbing -> "Checking resume"
                                captured.supportsRanges -> "Resumable"
                                else -> "Single strand"
                            }
                            Text(
                                text = "Details · ${if (canAccelerate) "$strands strands" else "1 strand"} · ${detectedCategory.folderName} · $rangeLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = tc.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle details",
                                tint = tc.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(visible = showDetails) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (directVariants.isEmpty()) {
                                    OutlinedTextField(
                                        value = fileName,
                                        onValueChange = {
                                            userEditedName = true
                                            fileName = it
                                        },
                                        label = { Text("File name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }

                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Strands", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = if (canAccelerate) "$strands" else "1 (server limit)",
                                            style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                                            color = tc.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Slider(
                                        value = strands.toFloat(),
                                        onValueChange = { strands = it.roundToInt().coerceIn(1, 32) },
                                        valueRange = 1f..32f,
                                        steps = 30,
                                        enabled = canAccelerate,
                                        colors = SliderDefaults.colors(
                                            thumbColor = tc.accent,
                                            activeTrackColor = tc.accent
                                        )
                                    )
                                }

                                Text(
                                    text = "Saves to Downloads/TurboDM/${detectedCategory.folderName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tc.textMuted
                                )
                                if (!captured.referer.isNullOrBlank()) {
                                    Text(
                                        text = "Referer: ${captured.referer}",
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

            Spacer(modifier = Modifier.height(2.dp))

            // Primary decision row
            if (isStreamOnly) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Text("Cancel", color = tc.textMuted)
                    }
                    Button(
                        onClick = {
                            val effective = if (canAccelerate) strands else 1
                            onStart(fileName.ifBlank { captured.suggestedFileName }, effective)
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tc.accent,
                            contentColor = tc.onAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Accelerate",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

private fun captureCategoryIcon(category: DownloadCategory) = when (category) {
    DownloadCategory.VIDEOS -> Icons.Rounded.Movie
    DownloadCategory.MUSIC -> Icons.Rounded.MusicNote
    DownloadCategory.APKS -> Icons.Rounded.Android
    DownloadCategory.DOCUMENTS -> Icons.Rounded.Description
    DownloadCategory.ARCHIVES -> Icons.Rounded.FolderZip
    DownloadCategory.OTHER -> Icons.Rounded.Inventory2
}
