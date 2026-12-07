package com.example.model

enum class NavTab {
    APPS,
    DIAGNOSTICS,
    SPECS,
    SYSTEM,
}

enum class AppDesignMode(
    val title: String,
    val subtitle: String,
) {
    LIQUID_GLASS(
        title = "Ultra Liquid Glass",
        subtitle = "Expressive M3 + live backdrop refraction, blur & 3D gyro depth",
    ),
    MINIMALIST(
        title = "Minimalist",
        subtitle = "Flat studio precision, 1dp hairlines & zero heavy shaders",
    ),
    LEGACY(
        title = "Legacy",
        subtitle = "Original v1.0 Material 3 look, zero shaders & lowest RAM (<30 MB)",
    ),
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class AppStylePreset(val label: String) {
    SIGNAL_RED("Signal Red (60/30/10)"),
    EXPRESSIVE_VIOLET("Expressive Violet"),
    GOOGLE("Google Clean"),
    CYBER("Cyber Cyan"),
    EMERALD("Emerald Pulse"),
    DYNAMIC("Material You"),
}

enum class MotionProfile(val label: String, val description: String) {
    EXPRESSIVE("M3 Expressive", "Lively spring curves with responsive overshoot"),
    CUSTOM_LIQUID_GLASS("Liquid Glass", "Fluid damped physics synced with specular highlights"),
    STANDARD("Standard", "Crisp decelerated transitions with minimal overshoot"),
}

enum class MonitoringProfile(
    val label: String,
    val defaultIntervalMs: Long,
    val historyWindowSize: Int,
    val description: String,
) {
    BALANCED("Balanced", 2000L, 24, "2.0s scan cadence with 24-sample sparkline history"),
    PERFORMANCE("Performance", 1000L, 36, "1.0s fast telemetry cadence for live profiling"),
    BATTERY_CONSCIOUS("Battery-Conscious", 5000L, 16, "5.0s low-overhead polling to preserve battery"),
    DIAGNOSTIC("Diagnostic Deep", 1500L, 48, "1.5s high-resolution polling with 48-sample history"),
}

enum class DashboardCardId(val title: String, val defaultOrder: Int) {
    SYSTEM_HEALTH("System Health Overview", 0),
    CPU_INTELLIGENCE("CPU Core Intelligence", 1),
    RAM_INTELLIGENCE("RAM & ZRAM Pressure", 2),
    FPS_HUD("FPS & Overlay HUD", 3),
    BATTERY_HEALTH("Battery Intelligence", 4),
    THERMAL_ZONES("Thermal Intelligence", 5),
    NETWORK_SPEED("Network Intelligence", 6),
    STORAGE_INTELLIGENCE("Storage Intelligence", 7),
    TOP_CONSUMERS("Top Resource Consumers", 8),
}

enum class DashboardDensity(val label: String, val spacingDp: Int) {
    COMFORTABLE("Comfortable", 14),
    BALANCED("Balanced", 12),
    COMPACT("Compact", 8),
}

enum class SoundCategory(val label: String) {
    UI_TAP("Control Taps"),
    NAVIGATION("Navigation"),
    TELEMETRY_ACTION("Actions & Boosts"),
    ALERT("Diagnostic Alerts"),
}

data class SoundAssetState(
    val key: String,
    val label: String,
    val category: SoundCategory,
    val isLoaded: Boolean,
    val sourceNote: String,
)

data class SoundSettings(
    val enabled: Boolean = false,
    val masterVolume: Float = 0.65f,
    val uiTapsEnabled: Boolean = true,
    val navigationEnabled: Boolean = true,
    val telemetryActionsEnabled: Boolean = true,
    val alertsEnabled: Boolean = true,
)

enum class ReportFormat(val label: String, val extension: String, val mimeType: String) {
    TEXT("Plain Text (.txt)", "txt", "text/plain"),
    JSON("Structured JSON (.json)", "json", "application/json"),
}

data class ReportExportConfig(
    val format: ReportFormat = ReportFormat.TEXT,
    val includeCpuRam: Boolean = true,
    val includeBatteryThermal: Boolean = true,
    val includeNetworkStorage: Boolean = true,
    val includeTopApps: Boolean = true,
    val includeDeviceSpecs: Boolean = true,
    val topAppLimit: Int = 10,
)

enum class AlertSeverity(val label: String) {
    INFO("Info"),
    WARNING("Warning"),
    CRITICAL("Critical"),
}

data class AlertRuleConfig(
    val enabled: Boolean = true,
    val ramThresholdPercent: Int = 88,
    val tempThresholdCelsius: Int = 44,
    val lowBatteryThresholdPercent: Int = 15,
    val batteryHealthWarnPercent: Int = 78,
)

data class ActiveDiagnosticAlert(
    val id: String,
    val title: String,
    val detail: String,
    val severity: AlertSeverity,
    val timestampMs: Long,
)

enum class CapabilityTier(val label: String) {
    STANDARD("Standard Android"),
    SHIZUKU("Shizuku Bridge"),
    ROOT("Root (su)"),
}

data class SystemCapabilityEntry(
    val id: String,
    val title: String,
    val description: String,
    val activeTier: CapabilityTier?,
    val requiredTier: CapabilityTier,
    val isReady: Boolean,
    val remediationActionLabel: String? = null,
)

data class ShizukuStatus(
    val isInstalled: Boolean = false,
    val isBinderAlive: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val isServiceBound: Boolean = false,
    val shellUid: Int? = null,
    val privilegeLabel: String = "Not Connected",
    val lastMessage: String = "Install or start Shizuku to unlock ADB/Shell diagnostics without root.",
) {
    val isReady: Boolean
        get() = isBinderAlive && isPermissionGranted && isServiceBound
}

enum class SortFilterMode(val label: String) {
    ACTIVE_RAM("Active Apps"),
    INTERNET("Internet"),
    KILLABLE("Killable"),
    TOP_RAM("Top RAM"),
    CACHE("Cache"),
    STORAGE("Storage"),
    BATTERY("Battery"),
}

enum class BatchActionType(val title: String) {
    CLEAR_CACHE("Clear Cache"),
    CLEAR_RAM("Clear RAM"),
    FORCE_STOP("Force Stop"),
    UNINSTALL("Uninstall"),
}

data class AppMetricEntry(
    val packageName: String,
    val appName: String,
    val uid: Int,
    val isSystemApp: Boolean,
    val isActive: Boolean,
    val isBackgroundInactive: Boolean,
    val importanceLabel: String = "Active",
    val ramBytes: Long,
    val ramPercent: Float,
    val netRxBytesPerSec: Long,
    val netTxBytesPerSec: Long,
    val totalDataBytes: Long,
    val cacheBytes: Long,
    val appSizeBytes: Long,
    val dataSizeBytes: Long,
    val batterySharePercent: Float,
    val pidList: List<Int> = emptyList(),
    val lastTimeUsedMs: Long = 0L,
    val versionName: String = "",
    val versionCode: Long = 0L,
    val targetSdk: Int = 0,
    val minSdk: Int = 0,
    val firstInstallTimeMs: Long = 0L,
    val lastUpdateTimeMs: Long = 0L,
) {
    val netSpeedBytesPerSec: Long
        get() = netRxBytesPerSec + netTxBytesPerSec

    val isUsingInternet: Boolean
        get() = netSpeedBytesPerSec > 0L

    val totalStorageBytes: Long
        get() = appSizeBytes + dataSizeBytes + cacheBytes
}

data class ThermalZoneInfo(
    val name: String,
    val tempCelsius: Float,
)

enum class OsThermalLevel(val label: String) {
    NONE("Nominal"),
    LIGHT("Light Warmth"),
    MODERATE("Moderate Load"),
    SEVERE("Severe Throttling"),
    CRITICAL("Critical"),
    EMERGENCY("Emergency"),
    SHUTDOWN("Thermal Shutdown"),
    UNKNOWN("Unavailable"),
}

data class CpuCoreInfo(
    val coreIndex: Int,
    val isOnline: Boolean,
    val curMhz: Int?,
    val minMhz: Int?,
    val maxMhz: Int?,
    val governor: String,
)

data class RamBreakdownInfo(
    val totalBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val buffersBytes: Long = 0L,
    val cachedBytes: Long = 0L,
    val swapTotalBytes: Long = 0L,
    val swapFreeBytes: Long = 0L,
    val zramTotalBytes: Long = 0L,
    val isDetailedFromProcMeminfo: Boolean = false,
) {
    val swapUsedBytes: Long
        get() = (swapTotalBytes - swapFreeBytes).coerceAtLeast(0L)
}

data class WifiDetailsInfo(
    val ssid: String? = null,
    val linkSpeedMbps: Int? = null,
    val frequencyMhz: Int? = null,
    val rssiDbm: Int? = null,
)

data class BatteryHealthInfo(
    val levelPercent: Int = 0,
    val statusLabel: String = "Unknown",
    val healthLabel: String = "Unknown",
    val healthPercent: Int? = null,
    val cycleCount: Int? = null,
    val designCapacityMah: Int? = null,
    val currentFullCapacityMah: Int? = null,
    val voltageMv: Int = 0,
    val currentMa: Int? = null,
    val wattageWatts: Float? = null,
    val temperatureCelsius: Float = 0f,
    val isCharging: Boolean = false,
    val pluggedType: String = "Battery",
    val technology: String = "Li-ion",
)

data class SystemTelemetry(
    val totalRamBytes: Long = 0L,
    val freeRamBytes: Long = 0L,
    val ramBreakdown: RamBreakdownInfo = RamBreakdownInfo(),
    val totalStorageBytes: Long = 0L,
    val freeStorageBytes: Long = 0L,
    val totalAppBytesEstimate: Long = 0L,
    val totalCacheBytesEstimate: Long = 0L,
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val totalSessionRxBytes: Long = 0L,
    val totalSessionTxBytes: Long = 0L,
    val totalUidRxBytesEstimate: Long = 0L,
    val totalUidTxBytesEstimate: Long = 0L,
    val networkType: String = "Checking...",
    val linkDownstreamKbps: Int = 0,
    val signalStrengthDbm: Int? = null,
    val wifiDetails: WifiDetailsInfo = WifiDetailsInfo(),
    val pingLatencyMs: Int? = null,
    val currentFps: Int = 60,
    val frameTimeMs: Float = 16.6f,
    val targetRefreshRateHz: Float = 60f,
    val cpuUsagePercent: Float? = null,
    val cpuLoadAverage: String = "",
    val cpuCores: List<CpuCoreInfo> = emptyList(),
    val cpuGovernor: String = "Unknown",
    val cpuRestrictionNote: String? = null,
    val uptimeMs: Long = 0L,
    val cpuTempCelsius: Float? = null,
    val osThermalLevel: OsThermalLevel = OsThermalLevel.UNKNOWN,
    val thermalZones: List<ThermalZoneInfo> = emptyList(),
    val batteryHealth: BatteryHealthInfo = BatteryHealthInfo(),
    val appFootprintMb: Float = 0f,
    val isRootAvailable: Boolean = false,
    val shizukuStatus: ShizukuStatus = ShizukuStatus(),
    val isUsageStatsGranted: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val lastScanTimestampMs: Long = 0L,
) {
    val usedRamBytes: Long
        get() = (totalRamBytes - freeRamBytes).coerceAtLeast(0L)

    val usedRamPercent: Float
        get() = if (totalRamBytes > 0L) (usedRamBytes.toFloat() / totalRamBytes.toFloat()) * 100f else 0f

    val ramPressureLabel: String
        get() = when {
            usedRamPercent >= 88f -> "High Pressure"
            usedRamPercent >= 70f -> "Elevated"
            else -> "Healthy"
        }

    val usedStorageBytes: Long
        get() = (totalStorageBytes - freeStorageBytes).coerceAtLeast(0L)

    val usedStoragePercent: Float
        get() = if (totalStorageBytes > 0L) (usedStorageBytes.toFloat() / totalStorageBytes.toFloat()) * 100f else 0f
}

data class CameraSpecInfo(
    val id: String,
    val facing: String,
    val megapixels: String,
    val resolution: String,
    val apertures: String,
    val focalLengths: String,
    val hardwareLevel: String,
    val hasFlash: Boolean,
)

data class DeviceSpecsInfo(
    val deviceName: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val board: String = "",
    val hardware: String = "",
    val socManufacturer: String = "",
    val socModel: String = "",
    val abis: String = "",
    val cpuCores: Int = 0,
    val cpuFrequenciesMhz: List<Int> = emptyList(),
    val cpuMaxMhz: Int = 0,
    val cpuGovernor: String = "Unknown",
    val glEsVersion: String = "3.2",
    val totalRamLabel: String = "",
    val zramSwapLabel: String = "N/A",
    val internalStorageLabel: String = "",
    val displayResolution: String = "",
    val displayDpi: String = "",
    val refreshRateHz: Float = 60f,
    val hdrCapabilities: String = "Standard",
    val androidVersion: String = "",
    val apiLevel: Int = 0,
    val buildId: String = "",
    val securityPatch: String = "",
    val kernelVersion: String = "",
    val seLinuxStatus: String = "Unknown",
    val cameras: List<CameraSpecInfo> = emptyList(),
    val sensorsCount: Int = 0,
    val keySensors: List<String> = emptyList(),
    val allSensors: List<String> = emptyList(),
)

sealed interface ConfirmDialogState {
    data class SingleForceStop(val app: AppMetricEntry) : ConfirmDialogState
    data class SingleKill(val app: AppMetricEntry) : ConfirmDialogState
    data class QuickRamBoost(val killableCount: Int, val reclaimableBytes: Long) : ConfirmDialogState
    data class BatchConfirm(
        val action: BatchActionType,
        val apps: List<AppMetricEntry>,
    ) : ConfirmDialogState

    data class TripleUninstall(
        val apps: List<AppMetricEntry>,
        val step: Int,
        val acknowledgedFinalWarning: Boolean = false,
    ) : ConfirmDialogState
}

data class DiagnosticSettings(
    val designMode: AppDesignMode = AppDesignMode.LIQUID_GLASS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val stylePreset: AppStylePreset = AppStylePreset.SIGNAL_RED,
    val compactMode: Boolean = false,
    val refreshIntervalMs: Long = 2000L,
    val monitoringProfile: MonitoringProfile = MonitoringProfile.BALANCED,
    val motionProfile: MotionProfile = MotionProfile.EXPRESSIVE,
    val animationIntensity: Float = 1.0f,
    val glassSurfaceOpacity: Float = 0.72f,
    val glassBlurIntensity: Float = 1.0f,
    val dashboardDensity: DashboardDensity = DashboardDensity.BALANCED,
    val dashboardOrder: List<DashboardCardId> = DashboardCardId.entries,
    val hiddenDashboardCards: Set<DashboardCardId> = emptySet(),
    val soundSettings: SoundSettings = SoundSettings(),
    val alertRules: AlertRuleConfig = AlertRuleConfig(),
    val useFahrenheit: Boolean = false,
    val rootEnabled: Boolean = false,
    val shizukuEnabled: Boolean = true,
    val showSystemApps: Boolean = false,
    val overlayHudEnabled: Boolean = false,
    val liveNotificationEnabled: Boolean = false,
    val protectedPackages: Set<String> = emptySet(),
    val gyro3DEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val useDynamicColor: Boolean = false,
    val adaptiveQualityEnabled: Boolean = true,
    val hasSeenIntro: Boolean = false,
)
