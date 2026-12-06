package com.example.data

import android.content.Context
import androidx.core.content.edit
import com.example.model.AppStylePreset
import com.example.model.DiagnosticSettings
import com.example.model.ThemeMode

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("app_analysis_prefs", Context.MODE_PRIVATE)

    fun load(): DiagnosticSettings {
        val themeName = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM)

        val styleName = prefs.getString(KEY_STYLE, AppStylePreset.GOOGLE.name) ?: AppStylePreset.GOOGLE.name
        val style = runCatching { AppStylePreset.valueOf(styleName) }.getOrDefault(AppStylePreset.GOOGLE)

        val protected = prefs.getStringSet(KEY_PROTECTED_PKGS, emptySet())?.toSet() ?: emptySet()

        return DiagnosticSettings(
            themeMode = theme,
            stylePreset = style,
            compactMode = prefs.getBoolean(KEY_COMPACT, false),
            refreshIntervalMs = prefs.getLong(KEY_REFRESH_MS, 2000L),
            useFahrenheit = prefs.getBoolean(KEY_FAHRENHEIT, false),
            rootEnabled = prefs.getBoolean(KEY_ROOT_ENABLED, true),
            showSystemApps = prefs.getBoolean(KEY_SYSTEM_APPS, false),
            protectedPackages = protected,
        )
    }

    fun save(settings: DiagnosticSettings) {
        prefs.edit {
            putString(KEY_THEME, settings.themeMode.name)
            putString(KEY_STYLE, settings.stylePreset.name)
            putBoolean(KEY_COMPACT, settings.compactMode)
            putLong(KEY_REFRESH_MS, settings.refreshIntervalMs)
            putBoolean(KEY_FAHRENHEIT, settings.useFahrenheit)
            putBoolean(KEY_ROOT_ENABLED, settings.rootEnabled)
            putBoolean(KEY_SYSTEM_APPS, settings.showSystemApps)
            putStringSet(KEY_PROTECTED_PKGS, settings.protectedPackages)
        }
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_STYLE = "style_preset"
        private const val KEY_COMPACT = "compact_mode"
        private const val KEY_REFRESH_MS = "refresh_ms"
        private const val KEY_FAHRENHEIT = "use_fahrenheit"
        private const val KEY_ROOT_ENABLED = "root_enabled"
        private const val KEY_SYSTEM_APPS = "show_system_apps"
        private const val KEY_PROTECTED_PKGS = "protected_pkgs"
    }
}
