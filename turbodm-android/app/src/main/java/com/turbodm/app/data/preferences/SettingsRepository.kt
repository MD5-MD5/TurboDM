package com.turbodm.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.turbodm.app.data.model.AppSettings
import com.turbodm.app.data.model.DefaultLaunchTab
import com.turbodm.app.data.model.SearchEngine
import com.turbodm.app.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "turbodm_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_CONNECTIONS = intPreferencesKey("default_connections")
        val MAX_SIMULTANEOUS = intPreferencesKey("max_simultaneous")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val SPEED_LIMIT_KB = intPreferencesKey("speed_limit_kb")
        val POPUP_BLOCKER = booleanPreferencesKey("popup_blocker")
        val AD_BLOCKER = booleanPreferencesKey("ad_blocker")
        val BLOCK_EXTERNAL_APPS = booleanPreferencesKey("block_external_apps")
        val VIDEO_DOWNLOAD_BUTTON = booleanPreferencesKey("video_download_button")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val LAUNCH_TAB = stringPreferencesKey("launch_tab")
        val DESKTOP_HOSTS = stringSetPreferencesKey("desktop_hosts")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            defaultConnections = (prefs[Keys.DEFAULT_CONNECTIONS] ?: 16).coerceIn(1, 32),
            maxSimultaneousDownloads = (prefs[Keys.MAX_SIMULTANEOUS] ?: 2).coerceIn(1, 5),
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            speedLimitKbPerSec = (prefs[Keys.SPEED_LIMIT_KB] ?: 0).coerceAtLeast(0),
            popupBlockerEnabled = prefs[Keys.POPUP_BLOCKER] ?: true,
            adBlockerEnabled = prefs[Keys.AD_BLOCKER] ?: true,
            blockExternalApps = prefs[Keys.BLOCK_EXTERNAL_APPS] ?: true,
            videoDownloadButtonEnabled = prefs[Keys.VIDEO_DOWNLOAD_BUTTON] ?: true,
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name),
            searchEngine = SearchEngine.fromName(prefs[Keys.SEARCH_ENGINE] ?: SearchEngine.GOOGLE.name),
            launchTab = DefaultLaunchTab.fromName(prefs[Keys.LAUNCH_TAB] ?: DefaultLaunchTab.SMART.name),
            desktopHosts = prefs[Keys.DESKTOP_HOSTS] ?: emptySet()
        )
    }

    suspend fun currentSettings(): AppSettings = settingsFlow.first()

    suspend fun setDefaultConnections(count: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_CONNECTIONS] = count.coerceIn(1, 32) }
    }

    suspend fun setMaxSimultaneousDownloads(count: Int) {
        context.dataStore.edit { it[Keys.MAX_SIMULTANEOUS] = count.coerceIn(1, 5) }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setSpeedLimitKbPerSec(limitKb: Int) {
        context.dataStore.edit { it[Keys.SPEED_LIMIT_KB] = limitKb.coerceAtLeast(0) }
    }

    suspend fun setPopupBlockerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.POPUP_BLOCKER] = enabled }
    }

    suspend fun setAdBlockerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AD_BLOCKER] = enabled }
    }

    suspend fun setBlockExternalApps(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_EXTERNAL_APPS] = enabled }
    }

    suspend fun setVideoDownloadButtonEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIDEO_DOWNLOAD_BUTTON] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.dataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setLaunchTab(tab: DefaultLaunchTab) {
        context.dataStore.edit { it[Keys.LAUNCH_TAB] = tab.name }
    }

    suspend fun setHostDesktopMode(host: String, enabled: Boolean) {
        val clean = host.trim().lowercase()
        if (clean.isBlank() || !clean.contains('.')) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DESKTOP_HOSTS]?.toMutableSet() ?: mutableSetOf()
            if (enabled) current.add(clean) else current.remove(clean)
            prefs[Keys.DESKTOP_HOSTS] = current
        }
    }

    suspend fun clearDesktopHosts() {
        context.dataStore.edit { it[Keys.DESKTOP_HOSTS] = emptySet() }
    }
}
