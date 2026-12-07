package com.example

import android.os.Build
import com.example.audio.SoundEffectsManager
import com.example.data.DiagnosticReportFormatter
import com.example.data.RootShellExecutor
import com.example.data.SettingsStore
import com.example.data.SystemTelemetryParsers
import com.example.model.AppDesignMode
import com.example.model.AppMetricEntry
import com.example.model.AppStylePreset
import com.example.model.BatteryHealthInfo
import com.example.model.DashboardCardId
import com.example.model.DeviceSpecsInfo
import com.example.model.DiagnosticSettings
import com.example.model.MonitoringProfile
import com.example.model.MotionProfile
import com.example.model.ReportExportConfig
import com.example.model.ReportFormat
import com.example.model.SortFilterMode
import com.example.model.SoundCategory
import com.example.model.SoundSettings
import com.example.model.SystemTelemetry
import com.example.service.ShizukuShellUserService
import com.example.ui.glass.GlassPerformanceGovernor
import com.example.ui.glass.GlassQualityTier
import com.example.ui.glass.GlasmioAlertMotion
import com.example.ui.glass.GlasmioSheetMotion
import com.example.util.Formatters
import com.example.viewmodel.AppAnalysisViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppAnalysisUnitTest {

    @Test
    fun diagnosticSettings_defaultsToLiquidGlassSignalRedAndV2Defaults() {
        val defaults = DiagnosticSettings()
        assertEquals(AppDesignMode.LIQUID_GLASS, defaults.designMode)
        assertEquals(AppStylePreset.SIGNAL_RED, defaults.stylePreset)
        assertEquals(MotionProfile.EXPRESSIVE, defaults.motionProfile)
        assertEquals(MonitoringProfile.BALANCED, defaults.monitoringProfile)
        assertTrue(defaults.gyro3DEnabled)
        assertTrue(defaults.adaptiveQualityEnabled)
        assertTrue(defaults.shizukuEnabled)
        assertFalse(defaults.reduceMotion)
        assertFalse(defaults.rootEnabled)
        assertFalse(defaults.overlayHudEnabled)
        assertFalse(defaults.liveNotificationEnabled)
        assertFalse(defaults.soundSettings.enabled)
        assertEquals(DashboardCardId.entries, defaults.dashboardOrder)
    }

    @Test
    fun glassPerformanceGovernor_andAutoDesignMode_handleApiMinimalistAndLegacy() {
        assertEquals(
            AppDesignMode.LEGACY,
            SettingsStore.resolveAutoDesignMode(
                sdkInt = Build.VERSION_CODES.Q,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
        assertEquals(
            AppDesignMode.LEGACY,
            SettingsStore.resolveAutoDesignMode(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                isLowRamDevice = true,
                isPowerSaveMode = false,
            ),
        )
        assertEquals(
            AppDesignMode.LIQUID_GLASS,
            SettingsStore.resolveAutoDesignMode(
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )

        assertEquals(
            GlassQualityTier.FULL_REFRACTION,
            GlassPerformanceGovernor.resolveTier(sdkInt = 33, designMode = AppDesignMode.LIQUID_GLASS),
        )
        assertEquals(
            GlassQualityTier.FROSTED_ONLY,
            GlassPerformanceGovernor.resolveTier(sdkInt = 31, designMode = AppDesignMode.LIQUID_GLASS),
        )
        assertEquals(
            GlassQualityTier.FROSTED_ONLY,
            GlassPerformanceGovernor.resolveTier(sdkInt = 35, designMode = AppDesignMode.LIQUID_GLASS, fpsStepDown = true),
        )
        assertEquals(
            GlassQualityTier.LEGACY_FLAT,
            GlassPerformanceGovernor.resolveTier(sdkInt = 29, designMode = AppDesignMode.LIQUID_GLASS),
        )
        assertEquals(
            GlassQualityTier.LEGACY_FLAT,
            GlassPerformanceGovernor.resolveTier(sdkInt = 35, designMode = AppDesignMode.MINIMALIST),
        )
        assertEquals(
            GlassQualityTier.LEGACY_FLAT,
            GlassPerformanceGovernor.resolveTier(sdkInt = 35, designMode = AppDesignMode.LEGACY),
        )
    }

    @Test
    fun settingsStore_normalizeDashboardOrder_preservesCustomOrderAndAppendsMissingCards() {
        val saved = listOf(
            DashboardCardId.BATTERY_HEALTH,
            DashboardCardId.CPU_INTELLIGENCE,
            DashboardCardId.BATTERY_HEALTH, // duplicate should be dropped
        )
        val normalized = SettingsStore.normalizeDashboardOrder(saved)
        assertEquals(DashboardCardId.entries.size, normalized.size)
        assertEquals(DashboardCardId.BATTERY_HEALTH, normalized[0])
        assertEquals(DashboardCardId.CPU_INTELLIGENCE, normalized[1])
        assertTrue(normalized.containsAll(DashboardCardId.entries))
    }

    @Test
    fun systemTelemetryParsers_parseProcMeminfoAndThermalZonesCleanly() {
        val meminfo = """
            MemTotal:        8192000 kB
            MemFree:          512000 kB
            MemAvailable:    3072000 kB
            Buffers:          128000 kB
            Cached:          1024000 kB
            SReclaimable:     256000 kB
            SwapTotal:       4096000 kB
            SwapFree:        3072000 kB
        """.trimIndent()

        val ram = SystemTelemetryParsers.parseProcMeminfo(meminfo)
        assertTrue(ram.isDetailedFromProcMeminfo)
        assertEquals(8_192_000L * 1024L, ram.totalBytes)
        assertEquals(3_072_000L * 1024L, ram.availableBytes)
        assertEquals(128_000L * 1024L, ram.buffersBytes)
        assertEquals(1_280_000L * 1024L, ram.cachedBytes)
        assertEquals(4_096_000L * 1024L, ram.swapTotalBytes)
        assertEquals(1_024_000L * 1024L, ram.swapUsedBytes)

        val zones = SystemTelemetryParsers.parseThermalZonesOutput(
            "cpu-0:43500\nbattery:342\nskin:36.4\nbad:9999999\n",
        )
        assertEquals(3, zones.size)
        assertEquals("cpu-0", zones[0].name)
        assertEquals(43.5f, zones[0].tempCelsius, 0.05f)
        assertEquals(34.2f, zones[1].tempCelsius, 0.05f)
        assertEquals(36.4f, zones[2].tempCelsius, 0.05f)
    }

    @Test
    fun diagnosticReportFormatter_formatsPlainTextAndValidJsonWithoutHardwareSerials() {
        val telemetry = SystemTelemetry(
            totalRamBytes = 8L * 1024L * 1024L * 1024L,
            freeRamBytes = 3L * 1024L * 1024L * 1024L,
            totalStorageBytes = 128L * 1024L * 1024L * 1024L,
            freeStorageBytes = 64L * 1024L * 1024L * 1024L,
            cpuUsagePercent = 24.5f,
            batteryHealth = BatteryHealthInfo(levelPercent = 82, statusLabel = "Discharging", temperatureCelsius = 33.4f),
        )
        val specs = DeviceSpecsInfo(
            deviceName = "Pixel Test",
            manufacturer = "Google",
            model = "Pixel Test",
            androidVersion = "16",
            apiLevel = 36,
            buildId = "BP2A.250605",
            cpuCores = 8,
            cpuMaxMhz = 3200,
        )
        val apps = listOf(
            sampleApp("com.active.heavy", ramMb = 300, isActive = true, isBgInactive = false, netBps = 2048),
        )

        val txt = DiagnosticReportFormatter.format(
            telemetry = telemetry,
            specs = specs,
            apps = apps,
            config = ReportExportConfig(format = ReportFormat.TEXT),
            useFahrenheit = false,
            generatedAtMs = 1_700_000_000_000L,
        )
        assertTrue(txt.contains("App Analysis v2 Diagnostic Report"))
        assertTrue(txt.contains("[CPU & RAM Intelligence]"))
        assertTrue(txt.contains("com.active.heavy"))
        assertFalse(txt.contains("IMEI", ignoreCase = true))

        val jsonStr = DiagnosticReportFormatter.format(
            telemetry = telemetry,
            specs = specs,
            apps = apps,
            config = ReportExportConfig(format = ReportFormat.JSON, includeDeviceSpecs = false),
            useFahrenheit = true,
            generatedAtMs = 1_700_000_000_000L,
        )
        assertTrue(jsonStr.startsWith("{") && jsonStr.trim().endsWith("}"))
        assertTrue(jsonStr.contains("\"schemaVersion\": 2"))
        assertTrue(jsonStr.contains("\"temperatureUnit\": \"F\""))
        assertFalse(jsonStr.contains("\"deviceSpecs\""))
        assertTrue(jsonStr.contains("\"cpuRam\""))
        assertTrue(jsonStr.contains("\"topApps\""))
        assertTrue(jsonStr.contains("\"com.active.heavy\""))
    }

    @Test
    fun soundEffectsManager_shouldPlaySound_respectsMuteCategoryAndCooldown() {
        val disabled = SoundSettings(enabled = false)
        assertFalse(
            SoundEffectsManager.shouldPlaySound(
                settings = disabled,
                category = SoundCategory.UI_TAP,
                isNormalRinger = true,
                lastPlayedMs = 0L,
                nowMs = 10_000L,
            ),
        )

        val enabled = SoundSettings(enabled = true, masterVolume = 0.7f, navigationEnabled = false)
        // Silent/vibrate ringer mode blocked
        assertFalse(
            SoundEffectsManager.shouldPlaySound(
                settings = enabled,
                category = SoundCategory.UI_TAP,
                isNormalRinger = false,
                lastPlayedMs = 0L,
                nowMs = 10_000L,
            ),
        )
        // Disabled category blocked
        assertFalse(
            SoundEffectsManager.shouldPlaySound(
                settings = enabled,
                category = SoundCategory.NAVIGATION,
                isNormalRinger = true,
                lastPlayedMs = 0L,
                nowMs = 10_000L,
            ),
        )
        // Cooldown gate blocks rapid repeats
        assertFalse(
            SoundEffectsManager.shouldPlaySound(
                settings = enabled,
                category = SoundCategory.UI_TAP,
                isNormalRinger = true,
                lastPlayedMs = 10_000L,
                nowMs = 10_050L,
            ),
        )
        // Allowed once cooldown elapses
        assertTrue(
            SoundEffectsManager.shouldPlaySound(
                settings = enabled,
                category = SoundCategory.UI_TAP,
                isNormalRinger = true,
                lastPlayedMs = 10_000L,
                nowMs = 10_200L,
            ),
        )
    }

    @Test
    fun glasmioMotionCurves_clampAndRubberBandCleanly() {
        assertEquals(0f, GlasmioAlertMotion.Timing.transform(0f), 0.0001f)
        assertEquals(1f, GlasmioAlertMotion.Timing.transform(1f), 0.0001f)
        val mid = GlasmioAlertMotion.Timing.transform(0.5f)
        assertTrue(mid > 0.8f && mid < 1.0f)

        val clampedDrag = GlasmioSheetMotion.rubberBand(excess = -200f, extent = 120f)
        assertTrue(clampedDrag < 0f && clampedDrag > -120f)
    }

    @Test
    fun parseDumpsysMeminfoOutput_extractsPerPackagePss() {
        val sample = """
            Applications Memory Usage (in Kilobytes):
            Uptime: 123456 Realtime: 123456

            Total PSS by process:
                142,320K: com.android.chrome (pid 4122 / activities)
                 45,100K: com.example.app:remote (pid 5001)
                 10,000K: com.example.app (pid 5000 / activities)
                  8,500K: surfaceflinger (pid 412)

            Total PSS by OOM adjustment:
                100,000K: Native
        """.trimIndent()

        val parsed = RootShellExecutor.parseDumpsysMeminfoOutput(sample)
        assertEquals(142_320L, parsed["com.android.chrome"])
        assertEquals(55_100L, parsed["com.example.app"])
        assertNull(parsed["surfaceflinger"])
    }

    @Test
    fun parseAndroidUidToken_handlesU0aFormat() {
        assertEquals(10123, RootShellExecutor.parseAndroidUidToken("u0a123"))
        assertEquals(1000, RootShellExecutor.parseAndroidUidToken("1000"))
        assertNull(RootShellExecutor.parseAndroidUidToken("invalid_uid"))
    }

    @Test
    fun sanitizePackageName_rejectsShellInjectionAcrossRootAndShizuku() {
        assertEquals("com.example.app", RootShellExecutor.sanitizePackageName("com.example.app"))
        assertNull(RootShellExecutor.sanitizePackageName("com.example; rm -rf /"))
        assertNull(RootShellExecutor.sanitizePackageName("com.example && id"))

        assertEquals("com.example.app", ShizukuShellUserService.sanitizePackage("com.example.app"))
        assertNull(ShizukuShellUserService.sanitizePackage("com.example | id"))
        assertNull(ShizukuShellUserService.sanitizePackage(""))
    }

    @Test
    fun applyFilterAndSort_hidesStoppedInactiveAppsAndIncludesActiveNonRootApps() {
        val apps = listOf(
            sampleApp("com.active.heavy", ramMb = 250, isActive = true, isBgInactive = false, netBps = 0),
            sampleApp("com.inactive.zero", ramMb = 0, isActive = false, isBgInactive = true, netBps = 0),
            sampleApp("com.active.net", ramMb = 80, isActive = true, isBgInactive = true, netBps = 50_000),
            sampleApp("com.active.nonroot", ramMb = 0, isActive = true, isBgInactive = true, netBps = 12_000),
        )

        val activeOnly = AppAnalysisViewModel.applyFilterAndSort(apps, "", SortFilterMode.ACTIVE_RAM, ascending = false)
        assertEquals(3, activeOnly.size)
        assertEquals("com.active.heavy", activeOnly[0].packageName)
        assertEquals("com.active.net", activeOnly[1].packageName)
        assertEquals("com.active.nonroot", activeOnly[2].packageName)

        val activeAsc = AppAnalysisViewModel.applyFilterAndSort(apps, "", SortFilterMode.ACTIVE_RAM, ascending = true)
        assertEquals("com.active.nonroot", activeAsc[0].packageName)
        assertEquals("com.active.net", activeAsc[1].packageName)
        assertEquals("com.active.heavy", activeAsc[2].packageName)

        val killable = AppAnalysisViewModel.applyFilterAndSort(apps, "", SortFilterMode.KILLABLE)
        assertEquals(2, killable.size)
        assertEquals("com.active.net", killable[0].packageName)
        assertEquals("com.active.nonroot", killable[1].packageName)

        val internetOnly = AppAnalysisViewModel.applyFilterAndSort(apps, "", SortFilterMode.INTERNET)
        assertEquals(2, internetOnly.size)
        assertEquals("com.active.net", internetOnly[0].packageName)
    }

    @Test
    fun formatters_formatBytesSpeedTempAndDurationCorrectly() {
        assertEquals("0 MB", Formatters.formatBytes(0L))
        assertEquals("512 B", Formatters.formatBytes(512L))
        assertEquals("2.00 GB", Formatters.formatBytes(2L * 1024L * 1024L * 1024L))
        assertEquals("1.50 MB/s", Formatters.formatSpeed((1.5 * 1024 * 1024).toLong()))
        assertTrue(Formatters.formatTemperature(36.5f, false).contains("36.5°C"))
        assertTrue(Formatters.formatTemperature(0f, true).contains("32.0°F"))
        assertEquals("1h 1m", Formatters.formatDuration(3_660_000L))
    }

    private fun sampleApp(
        pkg: String,
        ramMb: Long,
        isActive: Boolean,
        isBgInactive: Boolean,
        netBps: Long,
    ): AppMetricEntry = AppMetricEntry(
        packageName = pkg,
        appName = pkg,
        uid = 10001,
        isSystemApp = false,
        isActive = isActive,
        isBackgroundInactive = isBgInactive,
        ramBytes = ramMb * 1024L * 1024L,
        ramPercent = ramMb / 40f,
        netRxBytesPerSec = netBps,
        netTxBytesPerSec = 0L,
        totalDataBytes = netBps * 10,
        cacheBytes = 1024L * 1024L,
        appSizeBytes = 10L * 1024L * 1024L,
        dataSizeBytes = 2L * 1024L * 1024L,
        batterySharePercent = 1.5f,
    )
}
