package com.example.model

enum class NavTab {
    APPS,
    DIAGNOSTICS,
    SPECS,
}

enum class AppDesignMode(
    val title: String,
    val subtitle: String,
) {
    LIQUID_GLASS(
        title = "Liquid Glass",
        subtitle = "Real-time backdrop refraction, blur & 3D gyro depth",
    ),
    EXPRESSIVE(
        title = "M3 Expressive",
        subtitle = "Material You color, shape morphing & spring physics",
    ),
    LEGACY(
        title = "Legacy",
        subtitle = "Flat classic Material 3, zero shaders & lowest RAM (<30 MB)",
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
    val totalStorageBytes: Long = 0L,
    val freeStorageBytes: Long = 0L,
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val totalSessionRxBytes: Long = 0L,
    val totalSessionTxBytes: Long = 0L,
    val networkType: String = "Checking...",
    val linkDownstreamKbps: Int = 0,
    val signalStrengthDbm: Int? = null,
    val pingLatencyMs: Int? = null,
    val currentFps: Int = 60,
    val frameTimeMs: Float = 16.6f,
    val targetRefreshRateHz: Float = 60f,
    val cpuUsagePercent: Float? = null,
    val cpuLoadAverage: String = "",
    val uptimeMs: Long = 0L,
    val cpuTempCelsius: Float? = null,
    val thermalZones: List<ThermalZoneInfo> = emptyList(),
    val batteryHealth: BatteryHealthInfo = BatteryHealthInfo(),
    val appFootprintMb: Float = 0f,
    val isRootAvailable: Boolean = false,
    val isUsageStatsGranted: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val lastScanTimestampMs: Long = 0L,
) {
    val usedRamBytes: Long
        get() = (totalRamBytes - freeRamBytes).coerceAtLeast(0L)

    val usedRamPercent: Float
        get() = if (totalRamBytes > 0L) (usedRamBytes.toFloat() / totalRamBytes.toFloat()) * 100f else 0f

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
    val securityPatch: String = "",
    val kernelVersion: String = "",
    val seLinuxStatus: String = "Unknown",
    val cameras: List<CameraSpecInfo> = emptyList(),
    val sensorsCount: Int = 0,
    val keySensors: List<String> = emptyList(),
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
    val useFahrenheit: Boolean = false,
    val rootEnabled: Boolean = false,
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
