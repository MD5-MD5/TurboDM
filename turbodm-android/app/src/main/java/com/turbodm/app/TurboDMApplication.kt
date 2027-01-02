package com.turbodm.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.turbodm.app.browser.AdBlockEngine
import com.turbodm.app.data.db.TurboDMDatabase
import com.turbodm.app.data.preferences.SettingsRepository
import com.turbodm.app.engine.DownloadManager
import com.turbodm.app.util.CrashReporter

class TurboDMApplication : Application() {

    lateinit var database: TurboDMDatabase
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var adBlockEngine: AdBlockEngine
        private set

    lateinit var downloadManager: DownloadManager
        private set

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        createNotificationChannels()
        database = TurboDMDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        adBlockEngine = AdBlockEngine(this)
        downloadManager = DownloadManager(
            context = this,
            dao = database.downloadDao(),
            settingsRepository = settingsRepository
        )
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            val activeChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                getString(R.string.notification_channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_downloads_desc)
                setShowBadge(false)
            }

            val completedChannel = NotificationChannel(
                CHANNEL_COMPLETED,
                getString(R.string.notification_channel_completed),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notification_channel_completed_desc)
            }

            manager.createNotificationChannel(activeChannel)
            manager.createNotificationChannel(completedChannel)
        }
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "turbodm_active_downloads"
        const val CHANNEL_COMPLETED = "turbodm_completed_downloads"
    }
}
