package com.turbodm.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.turbodm.app.service.DownloadForegroundService
import com.turbodm.app.ui.TurboDMApp
import com.turbodm.app.ui.state.MainViewModel
import com.turbodm.app.ui.theme.TurboDMTheme

class MainActivity : ComponentActivity() {

    private val openDownloadsRequested = mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Downloads still proceed normally even if notifications are denied.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openDownloadsRequested.value =
            intent?.getStringExtra(DownloadForegroundService.EXTRA_OPEN_TAB) == "downloads"
        requestPostNotificationsIfNeeded()

        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsState()
            val shouldOpenDownloads by openDownloadsRequested

            LaunchedEffect(shouldOpenDownloads) {
                if (shouldOpenDownloads) {
                    viewModel.selectTab(1)
                    openDownloadsRequested.value = false
                }
            }

            TurboDMTheme(themeMode = settings.themeMode) {
                TurboDMApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getStringExtra(DownloadForegroundService.EXTRA_OPEN_TAB) == "downloads") {
            openDownloadsRequested.value = true
        }
    }

    private fun requestPostNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
