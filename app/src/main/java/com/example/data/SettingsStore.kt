package com.example.data

import android.content.Context
import androidx.core.content.edit
import com.example.model.DiagnosticSettings
import com.example.model.ThemeMode

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("app_analysis_prefs", Context.MODE_PRIVATE)

    fun load(): DiagnosticSettings {
        val themeName = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM)
        return DiagnosticSettings(
            themeMode = theme,
            refreshIntervalMs = prefs.getLong(KEY_REFRESH_MS, 2000L),
            useFahrenheit = prefs.getBoolean(KEY_FAHRENHEIT, false),
            rootEnabled = prefs.getBoolean(KEY_ROOT_ENABLED, true),
            showSystemApps = prefs.getBoolean(KEY_SYSTEM_APPS, false),
        )
    }

    fun save(settings: DiagnosticSettings) {
        prefs.edit {
            putString(KEY_THEME, settings.themeMode.name)
            putLong(KEY_REFRESH_MS, settings.refreshIntervalMs)
            putBoolean(KEY_FAHRENHEIT, settings.useFahrenheit)
            putBoolean(KEY_ROOT_ENABLED, settings.rootEnabled)
            putBoolean(KEY_SYSTEM_APPS, settings.showSystemApps)
        }
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_REFRESH_MS = "refresh_ms"
        private const val KEY_FAHRENHEIT = "use_fahrenheit"
        private const val KEY_ROOT_ENABLED = "root_enabled"
        private const val KEY_SYSTEM_APPS = "show_system_apps"
    }
}
