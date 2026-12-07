package com.example.data

import com.example.model.AppMetricEntry
import com.example.model.DeviceSpecsInfo
import com.example.model.ReportExportConfig
import com.example.model.ReportFormat
import com.example.model.SystemTelemetry
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticReportFormatter {

    fun format(
        telemetry: SystemTelemetry,
        specs: DeviceSpecsInfo,
        apps: List<AppMetricEntry>,
        config: ReportExportConfig,
        useFahrenheit: Boolean,
        generatedAtMs: Long = System.currentTimeMillis(),
    ): String {
        return when (config.format) {
            ReportFormat.TEXT -> formatPlainText(telemetry, specs, apps, config, useFahrenheit, generatedAtMs)
            ReportFormat.JSON -> formatJson(telemetry, specs, apps, config, useFahrenheit, generatedAtMs)
        }
    }

    private fun formatPlainText(
        telemetry: SystemTelemetry,
        specs: DeviceSpecsInfo,
        apps: List<AppMetricEntry>,
        config: ReportExportConfig,
        useFahrenheit: Boolean,
        generatedAtMs: Long,
    ): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date(generatedAtMs))
        val topRamApps = apps.sortedByDescending { it.ramBytes }.take(config.topAppLimit)
        val topNetApps = apps.sortedByDescending { it.netSpeedBytesPerSec.takeIf { s -> s > 0L } ?: it.totalDataBytes }.take(5)

        return buildString {
            appendLine("=== App Analysis v2 Diagnostic Report ===")
            appendLine("Generated: $stamp")
            appendLine("Privilege Mode: ${privilegeSummary(telemetry)} · App Footprint: ${String.format(Locale.US, "%.1f MB", telemetry.appFootprintMb)}")

            if (config.includeDeviceSpecs) {
                appendLine()
                appendLine("[Device Specifications]")
                appendLine("Device: ${specs.deviceName} (Android ${specs.androidVersion} / API ${specs.apiLevel})")
                if (specs.buildId.isNotBlank()) appendLine("Build ID: ${specs.buildId}")
                appendLine("SoC: ${specs.socManufacturer} ${specs.socModel} (${specs.cpuCores} cores, max ${specs.cpuMaxMhz} MHz)")
                appendLine("Governor: ${specs.cpuGovernor} · SELinux: ${specs.seLinuxStatus}")
                appendLine("Display: ${specs.displayResolution} (${specs.displayDpi}) @ ${specs.refreshRateHz.toInt()} Hz · ${specs.hdrCapabilities}")
                appendLine("Hardware Sensors: ${specs.sensorsCount} · Cameras: ${specs.cameras.size}")
            }

            if (config.includeCpuRam) {
                appendLine()
                appendLine("[CPU & RAM Intelligence]")
                appendLine(
                    "RAM: ${Formatters.formatBytes(telemetry.freeRamBytes)} free / ${Formatters.formatBytes(telemetry.totalRamBytes)} (${Formatters.formatPercent(telemetry.usedRamPercent)} used · ${telemetry.ramPressureLabel})",
                )
                if (telemetry.ramBreakdown.isDetailedFromProcMeminfo) {
                    appendLine(
                        "Meminfo: Buffers ${Formatters.formatBytes(telemetry.ramBreakdown.buffersBytes)} · Cached ${Formatters.formatBytes(telemetry.ramBreakdown.cachedBytes)} · Swap/ZRAM ${Formatters.formatBytes(telemetry.ramBreakdown.swapUsedBytes)} / ${Formatters.formatBytes(telemetry.ramBreakdown.swapTotalBytes)}",
                    )
                }
                appendLine(
                    "CPU Usage: ${telemetry.cpuUsagePercent?.let { Formatters.formatPercent(it) } ?: "Restricted (Android 8+ SELinux)"} · Uptime: ${Formatters.formatDuration(telemetry.uptimeMs)}",
                )
                if (telemetry.cpuLoadAverage.isNotBlank()) {
                    appendLine("Load Avg: ${telemetry.cpuLoadAverage}")
                }
                if (telemetry.cpuCores.isNotEmpty()) {
                    val coreSummary = telemetry.cpuCores.joinToString(", ") { core ->
                        val freq = core.curMhz?.let { "${it}MHz" } ?: if (core.isOnline) "On" else "Off"
                        "C${core.coreIndex}:$freq"
                    }
                    appendLine("Core Clocks: $coreSummary")
                }
            }

            if (config.includeBatteryThermal) {
                appendLine()
                appendLine("[Battery & Thermal Intelligence]")
                val b = telemetry.batteryHealth
                appendLine(
                    "Battery: ${b.levelPercent}% (${b.statusLabel} via ${b.pluggedType}) · Health: ${b.healthPercent?.let { "$it%" } ?: b.healthLabel} · Cycles: ${b.cycleCount ?: "N/A"}",
                )
                appendLine(
                    "Power: ${b.voltageMv} mV${b.currentMa?.let { " · $it mA" }.orEmpty()}${b.wattageWatts?.let { " (${String.format(Locale.US, "%.1fW", it)})" }.orEmpty()}",
                )
                appendLine(
                    "Thermal: ${Formatters.formatTemperature(telemetry.cpuTempCelsius ?: b.temperatureCelsius, useFahrenheit)} · OS Thermal State: ${telemetry.osThermalLevel.label}",
                )
            }

            if (config.includeNetworkStorage) {
                appendLine()
                appendLine("[Network & Storage Intelligence]")
                appendLine(
                    "Network: ${telemetry.networkType} · Link ${telemetry.linkDownstreamKbps / 1000} Mbps · Down ${Formatters.formatSpeed(telemetry.downloadBytesPerSec)} · Up ${Formatters.formatSpeed(telemetry.uploadBytesPerSec)}",
                )
                appendLine(
                    "Session Traffic: ↓ ${Formatters.formatBytes(telemetry.totalSessionRxBytes)} · ↑ ${Formatters.formatBytes(telemetry.totalSessionTxBytes)}${telemetry.pingLatencyMs?.let { " · Ping ${it}ms" }.orEmpty()}",
                )
                appendLine(
                    "Storage: ${Formatters.formatBytes(telemetry.freeStorageBytes)} free / ${Formatters.formatBytes(telemetry.totalStorageBytes)} (${Formatters.formatPercent(telemetry.usedStoragePercent)} used)",
                )
                if (telemetry.totalCacheBytesEstimate > 0L || telemetry.totalAppBytesEstimate > 0L) {
                    appendLine(
                        "Measured App Footprint: Apps ${Formatters.formatBytes(telemetry.totalAppBytesEstimate)} · Caches ${Formatters.formatBytes(telemetry.totalCacheBytesEstimate)}",
                    )
                }
            }

            if (config.includeTopApps) {
                appendLine()
                appendLine("[Top RAM Consumers (${topRamApps.size})]")
                topRamApps.forEachIndexed { idx, app ->
                    val ramText = if (app.ramBytes > 0L) {
                        "${Formatters.formatBytes(app.ramBytes)} (${Formatters.formatPercent(app.ramPercent)})"
                    } else {
                        app.importanceLabel
                    }
                    appendLine("${idx + 1}. ${app.appName} (${app.packageName}) — $ramText · Cache ${Formatters.formatBytes(app.cacheBytes)}")
                }
                if (topNetApps.isNotEmpty()) {
                    appendLine()
                    appendLine("[Top Network Consumers]")
                    topNetApps.forEachIndexed { idx, app ->
                        appendLine("${idx + 1}. ${app.appName} (${app.packageName}) — Live ${Formatters.formatSpeed(app.netSpeedBytesPerSec)} · 24h ${Formatters.formatBytes(app.totalDataBytes)}")
                    }
                }
            }
        }
    }

    private fun formatJson(
        telemetry: SystemTelemetry,
        specs: DeviceSpecsInfo,
        apps: List<AppMetricEntry>,
        config: ReportExportConfig,
        useFahrenheit: Boolean,
        generatedAtMs: Long,
    ): String {
        val fields = mutableListOf<Pair<String, String>>()
        fields += "schemaVersion" to "2"
        fields += "generatedAtMs" to generatedAtMs.toString()
        fields += "privilegeMode" to jsonQuote(privilegeSummary(telemetry))
        fields += "appFootprintMb" to jsonFloat(telemetry.appFootprintMb)
        fields += "temperatureUnit" to jsonQuote(if (useFahrenheit) "F" else "C")

        if (config.includeDeviceSpecs) {
            fields += "deviceSpecs" to jsonObject(
                "deviceName" to jsonQuote(specs.deviceName),
                "manufacturer" to jsonQuote(specs.manufacturer),
                "model" to jsonQuote(specs.model),
                "androidVersion" to jsonQuote(specs.androidVersion),
                "apiLevel" to specs.apiLevel.toString(),
                "buildId" to jsonQuote(specs.buildId),
                "soc" to jsonQuote("${specs.socManufacturer} ${specs.socModel}".trim()),
                "cpuCores" to specs.cpuCores.toString(),
                "cpuMaxMhz" to specs.cpuMaxMhz.toString(),
                "cpuGovernor" to jsonQuote(specs.cpuGovernor),
                "seLinuxStatus" to jsonQuote(specs.seLinuxStatus),
                "display" to jsonQuote("${specs.displayResolution} (${specs.displayDpi}) @ ${specs.refreshRateHz.toInt()}Hz"),
                "sensorsCount" to specs.sensorsCount.toString(),
                "cameraCount" to specs.cameras.size.toString(),
            )
        }

        if (config.includeCpuRam) {
            fields += "cpuRam" to jsonObject(
                "totalRamBytes" to telemetry.totalRamBytes.toString(),
                "freeRamBytes" to telemetry.freeRamBytes.toString(),
                "usedRamPercent" to jsonFloat(telemetry.usedRamPercent),
                "ramPressureLabel" to jsonQuote(telemetry.ramPressureLabel),
                "buffersBytes" to telemetry.ramBreakdown.buffersBytes.toString(),
                "cachedBytes" to telemetry.ramBreakdown.cachedBytes.toString(),
                "swapTotalBytes" to telemetry.ramBreakdown.swapTotalBytes.toString(),
                "swapUsedBytes" to telemetry.ramBreakdown.swapUsedBytes.toString(),
                "cpuUsagePercent" to (telemetry.cpuUsagePercent?.let { jsonFloat(it) } ?: "null"),
                "cpuLoadAverage" to jsonQuote(telemetry.cpuLoadAverage),
                "uptimeMs" to telemetry.uptimeMs.toString(),
                "currentFps" to telemetry.currentFps.toString(),
            )
        }

        if (config.includeBatteryThermal) {
            val b = telemetry.batteryHealth
            fields += "batteryThermal" to jsonObject(
                "levelPercent" to b.levelPercent.toString(),
                "status" to jsonQuote(b.statusLabel),
                "pluggedType" to jsonQuote(b.pluggedType),
                "healthLabel" to jsonQuote(b.healthLabel),
                "healthPercent" to (b.healthPercent?.toString() ?: "null"),
                "cycleCount" to (b.cycleCount?.toString() ?: "null"),
                "voltageMv" to b.voltageMv.toString(),
                "currentMa" to (b.currentMa?.toString() ?: "null"),
                "wattageWatts" to (b.wattageWatts?.let { jsonFloat(it) } ?: "null"),
                "batteryTempC" to jsonFloat(b.temperatureCelsius),
                "cpuTempC" to (telemetry.cpuTempCelsius?.let { jsonFloat(it) } ?: "null"),
                "osThermalLevel" to jsonQuote(telemetry.osThermalLevel.name),
            )
        }

        if (config.includeNetworkStorage) {
            fields += "networkStorage" to jsonObject(
                "networkType" to jsonQuote(telemetry.networkType),
                "linkDownstreamKbps" to telemetry.linkDownstreamKbps.toString(),
                "downloadBytesPerSec" to telemetry.downloadBytesPerSec.toString(),
                "uploadBytesPerSec" to telemetry.uploadBytesPerSec.toString(),
                "sessionRxBytes" to telemetry.totalSessionRxBytes.toString(),
                "sessionTxBytes" to telemetry.totalSessionTxBytes.toString(),
                "pingLatencyMs" to (telemetry.pingLatencyMs?.toString() ?: "null"),
                "totalStorageBytes" to telemetry.totalStorageBytes.toString(),
                "freeStorageBytes" to telemetry.freeStorageBytes.toString(),
                "usedStoragePercent" to jsonFloat(telemetry.usedStoragePercent),
            )
        }

        if (config.includeTopApps) {
            val topList = apps.sortedByDescending { it.ramBytes }.take(config.topAppLimit).map { app ->
                jsonObject(
                    "appName" to jsonQuote(app.appName),
                    "packageName" to jsonQuote(app.packageName),
                    "importance" to jsonQuote(app.importanceLabel),
                    "ramBytes" to app.ramBytes.toString(),
                    "ramPercent" to jsonFloat(app.ramPercent),
                    "netSpeedBytesPerSec" to app.netSpeedBytesPerSec.toString(),
                    "totalData24hBytes" to app.totalDataBytes.toString(),
                    "cacheBytes" to app.cacheBytes.toString(),
                    "totalStorageBytes" to app.totalStorageBytes.toString(),
                    indent = "    ",
                )
            }
            val arrayJson = if (topList.isEmpty()) {
                "[]"
            } else {
                "[\n${topList.joinToString(",\n") { "    $it" }}\n  ]"
            }
            fields += "topApps" to arrayJson
        }

        return "{\n${fields.joinToString(",\n") { (k, v) -> "  ${jsonQuote(k)}: $v" }}\n}"
    }

    private fun jsonObject(vararg pairs: Pair<String, String>, indent: String = "  "): String {
        val innerIndent = "$indent  "
        val body = pairs.joinToString(",\n") { (k, v) -> "$innerIndent${jsonQuote(k)}: $v" }
        return "{\n$body\n$indent}"
    }

    private fun jsonFloat(value: Float): String {
        if (!value.isFinite()) return "0.0"
        return String.format(Locale.US, "%.2f", value)
    }

    private fun jsonQuote(raw: String): String = buildString(raw.length + 4) {
        append('"')
        for (ch in raw) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append(String.format(Locale.US, "\\u%04x", ch.code))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    private fun privilegeSummary(telemetry: SystemTelemetry): String = when {
        telemetry.isRootAvailable -> "Root (su uid=0)"
        telemetry.shizukuStatus.isReady -> telemetry.shizukuStatus.privilegeLabel
        else -> "Standard Android"
    }
}
