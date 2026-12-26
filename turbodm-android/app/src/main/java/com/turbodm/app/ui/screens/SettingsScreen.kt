package com.turbodm.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.turbodm.app.browser.AdBlockStats
import com.turbodm.app.data.model.AppSettings
import com.turbodm.app.data.model.ThemeMode
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    adBlockStats: AdBlockStats,
    onBack: () -> Unit,
    onDefaultConnectionsChange: (Int) -> Unit,
    onMaxSimultaneousChange: (Int) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onSpeedLimitChange: (Int) -> Unit,
    onPopupBlockerChange: (Boolean) -> Unit,
    onAdBlockerChange: (Boolean) -> Unit,
    onBlockExternalAppsChange: (Boolean) -> Unit,
    onUpdateAdBlockLists: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Download Acceleration Section
            Text(
                text = "Download Engine",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Default connections", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${settings.defaultConnections} threads",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.defaultConnections.toFloat(),
                    onValueChange = { onDefaultConnectionsChange(it.roundToInt().coerceIn(1, 32)) },
                    valueRange = 1f..32f,
                    steps = 30
                )
                Text(
                    text = "Used as the default parallel byte-range thread count for new downloads (1–32).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Max simultaneous downloads", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${settings.maxSimultaneousDownloads} active",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.maxSimultaneousDownloads.toFloat(),
                    onValueChange = { onMaxSimultaneousChange(it.roundToInt().coerceIn(1, 5)) },
                    valueRange = 1f..5f,
                    steps = 3
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Wi-Fi only mode", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Pause downloads automatically on mobile data and resume when back on Wi-Fi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.wifiOnly,
                    onCheckedChange = onWifiOnlyChange
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Speed limiter", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = if (settings.speedLimitKbPerSec == 0) {
                            "Unlimited"
                        } else if (settings.speedLimitKbPerSec >= 1024) {
                            "${settings.speedLimitKbPerSec / 1024} MB/s"
                        } else {
                            "${settings.speedLimitKbPerSec} KB/s"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val presets = listOf(0 to "Off", 512 to "512 KB/s", 2048 to "2 MB/s", 5120 to "5 MB/s", 10240 to "10 MB/s")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (limitKb, label) ->
                        FilterChip(
                            selected = settings.speedLimitKbPerSec == limitKb,
                            onClick = { onSpeedLimitChange(limitKb) },
                            label = { Text(label, maxLines = 1, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Built-in Browser & Shield Section
            Text(
                text = "Built-in Browser & Shield",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Ad & tracker blocker", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Uses EasyList, EasyPrivacy, Peter Lowe, and StevenBlack open-source filter lists.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.adBlockerEnabled,
                    onCheckedChange = onAdBlockerChange
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (adBlockStats.ruleCount > 0) {
                            "${adBlockStats.ruleCount} open-source rules loaded"
                        } else {
                            "Built-in offline starter list active"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = when {
                            adBlockStats.isUpdating -> "Downloading EasyList, EasyPrivacy, Peter Lowe & StevenBlack..."
                            adBlockStats.lastError != null -> adBlockStats.lastError
                            adBlockStats.lastUpdatedMs > 0L ->
                                "Last updated: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(adBlockStats.lastUpdatedMs))}"
                            else -> "Tap below to sync full EasyList + hosts blocklists."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onUpdateAdBlockLists,
                        enabled = !adBlockStats.isUpdating,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (adBlockStats.isUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (adBlockStats.isUpdating) "Updating filters..." else "Update AdBlock Lists")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Popup & redirect blocker", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Blocks automatic popunders and ad traps while allowing clicked download links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.popupBlockerEnabled,
                    onCheckedChange = onPopupBlockerChange
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Block external app redirects", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Stops sketchy sites from hijacking you into Play Store or external apps (intent://, market://).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.blockExternalApps,
                    onCheckedChange = onBlockExternalAppsChange
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Appearance Section
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(mode.label, maxLines = 1) }
                    )
                }
            }
        }
    }
}
