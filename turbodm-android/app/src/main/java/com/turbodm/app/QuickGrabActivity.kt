package com.turbodm.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.turbodm.app.browser.BraveLauncher
import com.turbodm.app.browser.DownloadInterceptor
import com.turbodm.app.data.model.CapturedDownload
import com.turbodm.app.engine.FilenameUtils
import com.turbodm.app.ui.components.DownloadCaptureSheet
import com.turbodm.app.ui.theme.TurboDMTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Translucent overlay activity invoked via Share -> TurboDM (or Brave Custom Tab menu).
 * Floats the Grab sheet directly over Brave, probes the URL live, enqueues the download
 * on tap, and returns you right back to Brave without interrupting browsing.
 */
class QuickGrabActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedUrl = extractUrl(intent)
        if (sharedUrl.isNullOrBlank()) {
            Toast.makeText(this, "No valid link found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val app = application as TurboDMApplication
        val defaultUa =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        setContent {
            val settings by app.settingsRepository.settingsFlow.collectAsState(
                initial = com.turbodm.app.data.model.AppSettings()
            )
            var captured by remember {
                mutableStateOf(
                    DownloadInterceptor.buildCapturedDownload(
                        url = sharedUrl,
                        userAgent = defaultUa,
                        contentDisposition = null,
                        mimeType = null,
                        contentLength = -1L,
                        referer = null
                    )
                )
            }

            LaunchedEffect(sharedUrl) {
                val probe = withContext(Dispatchers.IO) {
                    runCatching { app.downloadManager.probeCaptured(captured) }.getOrNull()
                }
                val updatedName = probe?.suggestedFileName?.let { FilenameUtils.sanitize(it) }
                    ?: captured.suggestedFileName
                captured = captured.copy(
                    url = probe?.finalUrl ?: captured.url,
                    suggestedFileName = updatedName,
                    mimeType = probe?.mimeType ?: captured.mimeType,
                    contentLength = if (probe != null && probe.contentLength > 0L) probe.contentLength else captured.contentLength,
                    supportsRanges = probe?.supportsRanges ?: false,
                    isProbing = false
                )
            }

            TurboDMTheme(themeMode = settings.themeMode) {
                DownloadCaptureSheet(
                    captured = captured,
                    defaultConnections = settings.defaultConnections,
                    onStart = { fileName, strands ->
                        app.downloadManager.enqueueDownload(
                            captured = captured,
                            fileName = fileName,
                            connectionCount = strands
                        )
                        val msg = if (app.downloadManager.isWifiOnlyBlocked()) {
                            "Queued for Wi-Fi · $fileName"
                        } else {
                            "Downloading · $fileName"
                        }
                        Toast.makeText(this@QuickGrabActivity, msg, Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    onOpenInBrowser = { url ->
                        BraveLauncher.openInCustomTab(this@QuickGrabActivity, url)
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun extractUrl(intent: Intent?): String? {
        if (intent == null) return null
        val raw = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> intent.dataString ?: intent.getStringExtra(Intent.EXTRA_TEXT)
        } ?: return null
        val match = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(raw)
        val cleaned = match?.value?.trimEnd('.', ',', ';', ')', ']') ?: return null
        return cleaned.takeIf { DownloadInterceptor.isHttpUrl(it) }
    }
}
