package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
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
            prefs[KEY_GYRO_3D] = settings.gyro3DEnabled
            prefs[KEY_REDUCE_MOTION] = settings.reduceMotion
            prefs[KEY_DYNAMIC_COLOR] = settings.useDynamicColor
            prefs[KEY_ADAPTIVE_QUALITY] = settings.adaptiveQualityEnabled
            prefs[KEY_HAS_SEEN_INTRO] = settings.hasSeenIntro
        }
    }

    private fun mapPreferences(prefs: Preferences): DiagnosticSettings {
        val rawDesign = prefs[KEY_DESIGN_MODE]
        val design = when (rawDesign) {
            "MAXIMALIST" -> AppDesignMode.LIQUID_GLASS
            "MINIMALIST" -> AppDesignMode.EXPRESSIVE
            null -> resolveDefaultDesignMode(context)
            else -> runCatching { AppDesignMode.valueOf(rawDesign) }.getOrElse { resolveDefaultDesignMode(context) }
        }

        val theme = prefs[KEY_THEME]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM

        val style = prefs[KEY_STYLE]?.let {
            runCatching { AppStylePreset.valueOf(it) }.getOrNull()
        } ?: AppStylePreset.SIGNAL_RED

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
            gyro3DEnabled = prefs[KEY_GYRO_3D] ?: true,
            reduceMotion = prefs[KEY_REDUCE_MOTION] ?: false,
            useDynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
            adaptiveQualityEnabled = prefs[KEY_ADAPTIVE_QUALITY] ?: true,
            hasSeenIntro = prefs[KEY_HAS_SEEN_INTRO] ?: false,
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
        private val KEY_GYRO_3D = booleanPreferencesKey("gyro_3d_enabled")
        private val KEY_REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val KEY_ADAPTIVE_QUALITY = booleanPreferencesKey("adaptive_quality_enabled")
        private val KEY_HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")

        fun resolveDefaultDesignMode(context: Context): AppDesignMode {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            return resolveAutoDesignMode(
                sdkInt = Build.VERSION.SDK_INT,
                isLowRamDevice = activityManager?.isLowRamDevice == true,
                isPowerSaveMode = powerManager?.isPowerSaveMode == true,
            )
        }

        fun resolveAutoDesignMode(
            sdkInt: Int,
            isLowRamDevice: Boolean,
            isPowerSaveMode: Boolean,
        ): AppDesignMode {
            return if (sdkInt < Build.VERSION_CODES.S || isLowRamDevice || isPowerSaveMode) {
                AppDesignMode.LEGACY
            } else {
                AppDesignMode.LIQUID_GLASS
            }
        }
    }
}
