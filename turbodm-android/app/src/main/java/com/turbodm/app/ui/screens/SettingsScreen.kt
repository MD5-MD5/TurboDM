package com.turbodm.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.turbodm.app.BuildConfig
import com.turbodm.app.browser.AdBlockStats
import com.turbodm.app.data.model.AppSettings
import com.turbodm.app.data.model.DefaultLaunchTab
import com.turbodm.app.data.model.SearchEngine
import com.turbodm.app.data.model.SpeedPreset
import com.turbodm.app.data.model.ThemeMode
import com.turbodm.app.engine.UpdateChecker
import com.turbodm.app.ui.components.ClearBrowsingDataDialog
import com.turbodm.app.ui.state.UpdateCheckState
import com.turbodm.app.ui.theme.LocalTurboColors
import com.turbodm.app.ui.theme.TabularStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    adBlockStats: AdBlockStats,
    updateState: UpdateCheckState,
    onDefaultConnectionsChange: (Int) -> Unit,
    onMaxSimultaneousChange: (Int) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onSpeedLimitChange: (Int) -> Unit,
    onPopupBlockerChange: (Boolean) -> Unit,
    onAdBlockerChange: (Boolean) -> Unit,
    onBlockExternalAppsChange: (Boolean) -> Unit,
    onVideoDownloadButtonChange: (Boolean) -> Unit,
    onUpdateAdBlockLists: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onLaunchTabChange: (DefaultLaunchTab) -> Unit,
    onClearDesktopHosts: () -> Unit,
    onClearAllBrowsingData: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onInstallDownloadedUpdate: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit,
    lastCrashLog: String? = null,
    onCopyCrashLog: () -> Unit = {},
    onClearCrashLog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    val clipboard = LocalClipboardManager.current
    var showAdvancedStrands by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
        Text(
            text = "You",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Speed & Engine Card
        SettingsCard(label = "SPEED") {
            Text("Default preset", style = MaterialTheme.typography.bodyMedium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeedPreset.entries.forEach { preset ->
                    val selected = settings.defaultConnections == preset.strands
                    VoltChip(
                        label = "${preset.label} · ${preset.strands}",
                        selected = selected,
                        onClick = { onDefaultConnectionsChange(preset.strands) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvancedStrands = !showAdvancedStrands }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Custom strands (${settings.defaultConnections})",
                    style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                    color = tc.textMuted
                )
                Icon(
                    imageVector = if (showAdvancedStrands) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = tc.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = showAdvancedStrands) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Slider(
                        value = settings.defaultConnections.toFloat(),
                        onValueChange = { onDefaultConnectionsChange(it.roundToInt().coerceIn(1, 32)) },
                        valueRange = 1f..32f,
                        steps = 30,
                        colors = SliderDefaults.colors(thumbColor = tc.accent, activeTrackColor = tc.accent)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Simultaneous downloads", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "${settings.maxSimultaneousDownloads}",
                            style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                            color = tc.accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = settings.maxSimultaneousDownloads.toFloat(),
                        onValueChange = { onMaxSimultaneousChange(it.roundToInt().coerceIn(1, 5)) },
                        valueRange = 1f..5f,
                        steps = 3,
                        colors = SliderDefaults.colors(thumbColor = tc.accent, activeTrackColor = tc.accent)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsToggleRow(
                title = "Wi-Fi only",
                subtitle = "Wait for Wi-Fi before downloading",
                checked = settings.wifiOnly,
                onCheckedChange = onWifiOnlyChange
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Speed cap", style = MaterialTheme.typography.bodyMedium)
                val presets = listOf(0 to "Off", 2048 to "2 MB/s", 5120 to "5 MB/s", 10240 to "10 MB/s")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (kb, label) ->
                        VoltChip(
                            label = label,
                            selected = settings.speedLimitKbPerSec == kb,
                            onClick = { onSpeedLimitChange(kb) }
                        )
                    }
                }
            }
        }

        // Shield & Privacy Card
        SettingsCard(label = "SHIELD & PRIVACY") {
            SettingsToggleRow("Ads & trackers", "Blocks trackers with EasyList & hosts", settings.adBlockerEnabled, onAdBlockerChange)
            SettingsToggleRow("Popups & redirects", "Stops automatic popunders", settings.popupBlockerEnabled, onPopupBlockerChange)
            SettingsToggleRow("Block app hijacks", "Stops intent:// and Store redirects", settings.blockExternalApps, onBlockExternalAppsChange)

            OutlinedButton(
                onClick = onUpdateAdBlockLists,
                enabled = !adBlockStats.isUpdating,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (adBlockStats.isUpdating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = tc.accent)
                } else {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (adBlockStats.isUpdating) "Updating filters…"
                    else if (adBlockStats.ruleCount > 0) "Refresh rules (${adBlockStats.ruleCount})"
                    else "Sync filter lists"
                )
            }

            OutlinedButton(
                onClick = { showClearDialog = true },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.DeleteSweep, null, tint = tc.danger, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear browsing data", color = tc.danger)
            }
        }

        // Browser Card
        SettingsCard(label = "BROWSER") {
            SettingsToggleRow(
                title = "Video download button",
                subtitle = "Shows a floating Grab button when a video plays",
                checked = settings.videoDownloadButtonEnabled,
                onCheckedChange = onVideoDownloadButtonChange
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Search engine", style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SearchEngine.entries.forEach { engine ->
                        VoltChip(
                            label = engine.label,
                            selected = settings.searchEngine == engine,
                            onClick = { onSearchEngineChange(engine) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Open app on", style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DefaultLaunchTab.entries.forEach { tab ->
                        VoltChip(
                            label = tab.label,
                            selected = settings.launchTab == tab,
                            onClick = { onLaunchTabChange(tab) }
                        )
                    }
                }
            }

            if (settings.desktopHosts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${settings.desktopHosts.size} desktop site${if (settings.desktopHosts.size == 1) "" else "s"} saved",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.textMuted
                    )
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelMedium,
                        color = tc.accent,
                        modifier = Modifier.clickable { onClearDesktopHosts() }
                    )
                }
            }
        }

        // Appearance Card
        SettingsCard(label = "APPEARANCE") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    VoltChip(
                        label = mode.label,
                        selected = settings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) }
                    )
                }
            }
        }

        // About & Updates Card
        SettingsCard(label = "ABOUT") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("TurboDM v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = when {
                            updateState.isDownloading -> "Downloading ${updateState.info?.latestTag.orEmpty()}… ${updateState.downloadProgress}%"
                            updateState.downloadedApkPath != null -> "Ready to install ${updateState.info?.latestTag.orEmpty()}"
                            updateState.isChecking -> "Checking GitHub Releases…"
                            updateState.info?.hasUpdate == true -> "Update available: ${updateState.info.latestTag}"
                            updateState.info != null -> "Up to date (${updateState.info.latestTag})"
                            updateState.error != null -> updateState.error
                            else -> "Build ${BuildConfig.VERSION_CODE} · MD5-MD5/TurboDM"
                        },
                        style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                        color = if (updateState.info?.hasUpdate == true || updateState.isDownloading) tc.accent else tc.textMuted
                    )
                }
            }

            if (updateState.isDownloading) {
                LinearProgressIndicator(
                    progress = { (updateState.downloadProgress / 100f).coerceIn(0f, 1f) },
                    color = tc.accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )
            }

            when {
                updateState.downloadedApkPath != null -> {
                    Button(
                        onClick = onInstallDownloadedUpdate,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Install ${updateState.info?.latestTag.orEmpty()}", fontWeight = FontWeight.Bold)
                    }
                }
                updateState.info?.hasUpdate == true -> {
                    Button(
                        onClick = onDownloadAndInstallUpdate,
                        enabled = !updateState.isDownloading,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.accent, contentColor = tc.onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (updateState.isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = tc.onAccent)
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (updateState.isDownloading) "Downloading… ${updateState.downloadProgress}%"
                            else "Update to ${updateState.info.latestTag}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                else -> {
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = !updateState.isChecking,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (updateState.isChecking) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = tc.accent)
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (updateState.isChecking) "Checking…" else "Check for updates")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "View releases on GitHub",
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.textMuted,
                    modifier = Modifier
                        .clickable {
                            onOpenReleaseUrl(updateState.info?.releaseUrl ?: UpdateChecker.RELEASES_PAGE)
                        }
                        .padding(top = 2.dp)
                )
            }

            if (!lastCrashLog.isNullOrBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Last crash log available",
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.warning
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(lastCrashLog))
                                onCopyCrashLog()
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp), tint = tc.accent)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy", color = tc.accent)
                        }
                        TextButton(onClick = onClearCrashLog) {
                            Text("Clear", color = tc.textMuted)
                        }
                    }
                }
            }
        }
        }
    }

    if (showClearDialog) {
        ClearBrowsingDataDialog(
            activeHost = null,
            onClearThisSite = {},
            onClearEverything = onClearAllBrowsingData,
            onDismiss = { showClearDialog = false }
        )
    }
}

@Composable
private fun SettingsCard(
    label: String,
    content: @Composable () -> Unit
) {
    val tc = LocalTurboColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tc.textMuted)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun VoltChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTurboColors.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) tc.accent else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) tc.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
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
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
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
