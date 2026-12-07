package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppDesignMode
import com.example.model.AppStylePreset
import com.example.model.DiagnosticSettings
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.diagnosticDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_analysis_datastore",
    produceMigrations = { context ->
        listOf(SharedPreferencesMigration(context, "app_analysis_prefs"))
    },
)

class SettingsStore(private val context: Context) {

    private val dataStore = context.diagnosticDataStore

    val settingsFlow: Flow<DiagnosticSettings> = dataStore.data.map { prefs ->
        mapPreferences(prefs)
    }

    fun loadInitialBlocking(): DiagnosticSettings = runBlocking {
        mapPreferences(dataStore.data.first())
    }

    suspend fun save(settings: DiagnosticSettings) {
        dataStore.edit { prefs ->
            prefs[KEY_DESIGN_MODE] = settings.designMode.name
            prefs[KEY_THEME] = settings.themeMode.name
            prefs[KEY_STYLE] = settings.stylePreset.name
            prefs[KEY_COMPACT] = settings.compactMode
            prefs[KEY_REFRESH_MS] = settings.refreshIntervalMs
            prefs[KEY_FAHRENHEIT] = settings.useFahrenheit
            prefs[KEY_ROOT_ENABLED] = settings.rootEnabled
            prefs[KEY_SYSTEM_APPS] = settings.showSystemApps
            prefs[KEY_OVERLAY_HUD] = settings.overlayHudEnabled
            prefs[KEY_LIVE_NOTIFICATION] = settings.liveNotificationEnabled
            prefs[KEY_PROTECTED_PKGS] = settings.protectedPackages
        }
    }

    private fun mapPreferences(prefs: Preferences): DiagnosticSettings {
        val design = prefs[KEY_DESIGN_MODE]?.let {
            runCatching { AppDesignMode.valueOf(it) }.getOrNull()
        } ?: AppDesignMode.MAXIMALIST

        val theme = prefs[KEY_THEME]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM

        val style = prefs[KEY_STYLE]?.let {
            runCatching { AppStylePreset.valueOf(it) }.getOrNull()
        } ?: AppStylePreset.EXPRESSIVE_VIOLET

        return DiagnosticSettings(
            designMode = design,
            themeMode = theme,
            stylePreset = style,
            compactMode = prefs[KEY_COMPACT] ?: false,
            refreshIntervalMs = prefs[KEY_REFRESH_MS] ?: 2000L,
            useFahrenheit = prefs[KEY_FAHRENHEIT] ?: false,
            rootEnabled = prefs[KEY_ROOT_ENABLED] ?: false,
            showSystemApps = prefs[KEY_SYSTEM_APPS] ?: false,
            overlayHudEnabled = prefs[KEY_OVERLAY_HUD] ?: false,
            liveNotificationEnabled = prefs[KEY_LIVE_NOTIFICATION] ?: false,
            protectedPackages = prefs[KEY_PROTECTED_PKGS] ?: emptySet(),
        )
    }

    companion object {
        private val KEY_DESIGN_MODE = stringPreferencesKey("design_mode")
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_STYLE = stringPreferencesKey("style_preset")
        private val KEY_COMPACT = booleanPreferencesKey("compact_mode")
        private val KEY_REFRESH_MS = longPreferencesKey("refresh_ms")
        private val KEY_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
        private val KEY_ROOT_ENABLED = booleanPreferencesKey("root_enabled")
        private val KEY_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        private val KEY_OVERLAY_HUD = booleanPreferencesKey("overlay_hud_enabled")
        private val KEY_LIVE_NOTIFICATION = booleanPreferencesKey("live_notification_enabled")
        private val KEY_PROTECTED_PKGS = stringSetPreferencesKey("protected_pkgs")
    }
}
