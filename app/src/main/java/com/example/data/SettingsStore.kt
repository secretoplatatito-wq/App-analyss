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
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AlertRuleConfig
import com.example.model.AppDesignMode
import com.example.model.AppStylePreset
import com.example.model.DashboardCardId
import com.example.model.DashboardDensity
import com.example.model.DiagnosticSettings
import com.example.model.MonitoringProfile
import com.example.model.MotionProfile
import com.example.model.SoundSettings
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
            prefs[KEY_MONITORING_PROFILE] = settings.monitoringProfile.name
            prefs[KEY_MOTION_PROFILE] = settings.motionProfile.name
            prefs[KEY_ANIMATION_INTENSITY] = settings.animationIntensity
            prefs[KEY_GLASS_OPACITY] = settings.glassSurfaceOpacity
            prefs[KEY_GLASS_BLUR] = settings.glassBlurIntensity
            prefs[KEY_DASHBOARD_DENSITY] = settings.dashboardDensity.name
            prefs[KEY_DASHBOARD_ORDER] = settings.dashboardOrder.joinToString(",") { it.name }
            prefs[KEY_HIDDEN_CARDS] = settings.hiddenDashboardCards.map { it.name }.toSet()

            prefs[KEY_SOUND_ENABLED] = settings.soundSettings.enabled
            prefs[KEY_SOUND_VOLUME] = settings.soundSettings.masterVolume
            prefs[KEY_SOUND_TAPS] = settings.soundSettings.uiTapsEnabled
            prefs[KEY_SOUND_NAV] = settings.soundSettings.navigationEnabled
            prefs[KEY_SOUND_ACTIONS] = settings.soundSettings.telemetryActionsEnabled
            prefs[KEY_SOUND_ALERTS] = settings.soundSettings.alertsEnabled

            prefs[KEY_ALERTS_ENABLED] = settings.alertRules.enabled
            prefs[KEY_ALERT_RAM_PCT] = settings.alertRules.ramThresholdPercent
            prefs[KEY_ALERT_TEMP_C] = settings.alertRules.tempThresholdCelsius
            prefs[KEY_ALERT_LOW_BAT_PCT] = settings.alertRules.lowBatteryThresholdPercent
            prefs[KEY_ALERT_HEALTH_WARN_PCT] = settings.alertRules.batteryHealthWarnPercent

            prefs[KEY_FAHRENHEIT] = settings.useFahrenheit
            prefs[KEY_ROOT_ENABLED] = settings.rootEnabled
            prefs[KEY_SHIZUKU_ENABLED] = settings.shizukuEnabled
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
            "EXPRESSIVE", "MINIMALIST" -> AppDesignMode.MINIMALIST
            null -> resolveDefaultDesignMode(context)
            else -> runCatching { AppDesignMode.valueOf(rawDesign) }.getOrElse { resolveDefaultDesignMode(context) }
        }

        val theme = prefs[KEY_THEME]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM

        val style = prefs[KEY_STYLE]?.let {
            runCatching { AppStylePreset.valueOf(it) }.getOrNull()
        } ?: AppStylePreset.SIGNAL_RED

        val monitoringProfile = prefs[KEY_MONITORING_PROFILE]?.let {
            runCatching { MonitoringProfile.valueOf(it) }.getOrNull()
        } ?: MonitoringProfile.BALANCED

        val motionProfile = prefs[KEY_MOTION_PROFILE]?.let {
            runCatching { MotionProfile.valueOf(it) }.getOrNull()
        } ?: MotionProfile.EXPRESSIVE

        val dashboardDensity = prefs[KEY_DASHBOARD_DENSITY]?.let {
            runCatching { DashboardDensity.valueOf(it) }.getOrNull()
        } ?: DashboardDensity.BALANCED

        val parsedOrder = prefs[KEY_DASHBOARD_ORDER]
            ?.split(',')
            ?.mapNotNull { token -> runCatching { DashboardCardId.valueOf(token.trim()) }.getOrNull() }
            .orEmpty()
        val completeOrder = normalizeDashboardOrder(parsedOrder)

        val hiddenCards = prefs[KEY_HIDDEN_CARDS]
            ?.mapNotNull { token -> runCatching { DashboardCardId.valueOf(token) }.getOrNull() }
            ?.toSet()
            .orEmpty()

        return DiagnosticSettings(
            designMode = design,
            themeMode = theme,
            stylePreset = style,
            compactMode = prefs[KEY_COMPACT] ?: false,
            refreshIntervalMs = prefs[KEY_REFRESH_MS] ?: 2000L,
            monitoringProfile = monitoringProfile,
            motionProfile = motionProfile,
            animationIntensity = (prefs[KEY_ANIMATION_INTENSITY] ?: 1.0f).coerceIn(0.4f, 1.4f),
            glassSurfaceOpacity = (prefs[KEY_GLASS_OPACITY] ?: 0.72f).coerceIn(0.35f, 0.95f),
            glassBlurIntensity = (prefs[KEY_GLASS_BLUR] ?: 1.0f).coerceIn(0.4f, 1.5f),
            dashboardDensity = dashboardDensity,
            dashboardOrder = completeOrder,
            hiddenDashboardCards = hiddenCards,
            soundSettings = SoundSettings(
                enabled = prefs[KEY_SOUND_ENABLED] ?: false,
                masterVolume = (prefs[KEY_SOUND_VOLUME] ?: 0.65f).coerceIn(0f, 1f),
                uiTapsEnabled = prefs[KEY_SOUND_TAPS] ?: true,
                navigationEnabled = prefs[KEY_SOUND_NAV] ?: true,
                telemetryActionsEnabled = prefs[KEY_SOUND_ACTIONS] ?: true,
                alertsEnabled = prefs[KEY_SOUND_ALERTS] ?: true,
            ),
            alertRules = AlertRuleConfig(
                enabled = prefs[KEY_ALERTS_ENABLED] ?: true,
                ramThresholdPercent = (prefs[KEY_ALERT_RAM_PCT] ?: 88).coerceIn(60, 98),
                tempThresholdCelsius = (prefs[KEY_ALERT_TEMP_C] ?: 44).coerceIn(35, 65),
                lowBatteryThresholdPercent = (prefs[KEY_ALERT_LOW_BAT_PCT] ?: 15).coerceIn(5, 40),
                batteryHealthWarnPercent = (prefs[KEY_ALERT_HEALTH_WARN_PCT] ?: 78).coerceIn(50, 95),
            ),
            useFahrenheit = prefs[KEY_FAHRENHEIT] ?: false,
            rootEnabled = prefs[KEY_ROOT_ENABLED] ?: false,
            shizukuEnabled = prefs[KEY_SHIZUKU_ENABLED] ?: true,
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
        private val KEY_MONITORING_PROFILE = stringPreferencesKey("monitoring_profile")
        private val KEY_MOTION_PROFILE = stringPreferencesKey("motion_profile")
        private val KEY_ANIMATION_INTENSITY = floatPreferencesKey("animation_intensity")
        private val KEY_GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        private val KEY_GLASS_BLUR = floatPreferencesKey("glass_blur")
        private val KEY_DASHBOARD_DENSITY = stringPreferencesKey("dashboard_density")
        private val KEY_DASHBOARD_ORDER = stringPreferencesKey("dashboard_order")
        private val KEY_HIDDEN_CARDS = stringSetPreferencesKey("hidden_cards")

        private val KEY_SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        private val KEY_SOUND_VOLUME = floatPreferencesKey("sound_volume")
        private val KEY_SOUND_TAPS = booleanPreferencesKey("sound_taps")
        private val KEY_SOUND_NAV = booleanPreferencesKey("sound_nav")
        private val KEY_SOUND_ACTIONS = booleanPreferencesKey("sound_actions")
        private val KEY_SOUND_ALERTS = booleanPreferencesKey("sound_alerts")

        private val KEY_ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
        private val KEY_ALERT_RAM_PCT = intPreferencesKey("alert_ram_pct")
        private val KEY_ALERT_TEMP_C = intPreferencesKey("alert_temp_c")
        private val KEY_ALERT_LOW_BAT_PCT = intPreferencesKey("alert_low_bat_pct")
        private val KEY_ALERT_HEALTH_WARN_PCT = intPreferencesKey("alert_health_warn_pct")

        private val KEY_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
        private val KEY_ROOT_ENABLED = booleanPreferencesKey("root_enabled")
        private val KEY_SHIZUKU_ENABLED = booleanPreferencesKey("shizuku_enabled")
        private val KEY_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        private val KEY_OVERLAY_HUD = booleanPreferencesKey("overlay_hud_enabled")
        private val KEY_LIVE_NOTIFICATION = booleanPreferencesKey("live_notification_enabled")
        private val KEY_PROTECTED_PKGS = stringSetPreferencesKey("protected_pkgs")
        private val KEY_GYRO_3D = booleanPreferencesKey("gyro_3d_enabled")
        private val KEY_REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val KEY_ADAPTIVE_QUALITY = booleanPreferencesKey("adaptive_quality_enabled")
        private val KEY_HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")

        fun normalizeDashboardOrder(saved: List<DashboardCardId>): List<DashboardCardId> {
            val distinct = saved.distinct()
            val missing = DashboardCardId.entries.filter { it !in distinct }
            return distinct + missing
        }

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
