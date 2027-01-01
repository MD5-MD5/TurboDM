package com.turbodm.app.browser

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsService
import com.turbodm.app.QuickGrabActivity

data class DetectedBrowser(
    val packageName: String,
    val label: String,
    val isBrave: Boolean
)

object BraveLauncher {

    private val bravePackages = listOf(
        "com.brave.browser",
        "com.brave.browser_beta",
        "com.brave.browser_nightly"
    )

    fun detectBrowser(context: Context): DetectedBrowser? {
        val pm = context.packageManager
        // Prefer Brave first
        bravePackages.forEach { pkg ->
            if (isCustomTabsSupported(pm, pkg)) {
                return DetectedBrowser(pkg, "Brave", isBrave = true)
            }
            if (isInstalled(pm, pkg)) {
                return DetectedBrowser(pkg, "Brave", isBrave = true)
            }
        }
        // Fallback to any installed Custom Tabs browser (e.g. Chrome, Firefox)
        val serviceIntent = Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION)
        val handlers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentServices(serviceIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(serviceIntent, 0)
        }
        val first = handlers.firstOrNull()?.serviceInfo?.packageName ?: return null
        val appLabel = runCatching {
            val info = pm.getApplicationInfo(first, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault("Browser")
        return DetectedBrowser(first, appLabel, isBrave = false)
    }

    /**
     * Opens a URL inside the user's real installed Brave Browser via Custom Tabs,
     * styled in Obsidian #090A0D with a "Download with TurboDM" menu item that hands
     * the active page straight to QuickGrabActivity.
     */
    fun openInCustomTab(context: Context, url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val detected = detectBrowser(context)

        val grabIntent = Intent(context, QuickGrabActivity::class.java).apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val grabPending = PendingIntent.getActivity(
            context,
            2001,
            grabIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val darkParams = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(Color.parseColor("#090A0D"))
            .setSecondaryToolbarColor(Color.parseColor("#111318"))
            .setNavigationBarColor(Color.parseColor("#090A0D"))
            .build()

        val customTabsIntent = CustomTabsIntent.Builder()
            .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
            .setDefaultColorSchemeParams(darkParams)
            .setShowTitle(true)
            .setShareState(CustomTabsIntent.SHARE_STATE_ON)
            .setUrlBarHidingEnabled(true)
            .addMenuItem("Download with TurboDM", grabPending)
            .build()

        if (detected != null) {
            customTabsIntent.intent.setPackage(detected.packageName)
        }
        customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return runCatching {
            customTabsIntent.launchUrl(context, uri)
            true
        }.getOrElse {
            openInExternalBrowser(context, url, detected?.packageName)
        }
    }

    /** Opens the full Brave Browser app directly (or a URL inside it). */
    fun openBraveApp(context: Context, url: String? = null): Boolean {
        val detected = detectBrowser(context)
        if (!url.isNullOrBlank()) {
            return openInExternalBrowser(context, url, detected?.packageName)
        }
        if (detected != null) {
            val launch = context.packageManager.getLaunchIntentForPackage(detected.packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching { context.startActivity(launch); true }.getOrDefault(false)
            }
        }
        return openInExternalBrowser(context, "https://search.brave.com", null)
    }

    private fun openInExternalBrowser(context: Context, url: String, pkg: String?): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!pkg.isNullOrBlank()) setPackage(pkg)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun isInstalled(pm: PackageManager, pkg: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
        }
        true
    }.getOrDefault(false)

    private fun isCustomTabsSupported(pm: PackageManager, pkg: String): Boolean {
        val serviceIntent = Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION).setPackage(pkg)
        val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentServices(serviceIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(serviceIntent, 0)
        }
        return services.isNotEmpty()
    }
}
