package com.example.data

import android.os.PowerManager
import com.example.model.OsThermalLevel
import com.example.model.RamBreakdownInfo
import com.example.model.ThermalZoneInfo

object SystemTelemetryParsers {

    fun parseProcMeminfo(raw: String, fallbackTotalBytes: Long = 0L, fallbackAvailBytes: Long = 0L): RamBreakdownInfo {
        if (raw.isBlank()) {
            return RamBreakdownInfo(
                totalBytes = fallbackTotalBytes,
                availableBytes = fallbackAvailBytes,
                isDetailedFromProcMeminfo = false,
            )
        }
        val valuesKb = HashMap<String, Long>()
        for (line in raw.lineSequence()) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val key = line.substring(0, colonIdx).trim()
            val num = line.substring(colonIdx + 1).trim().takeWhile { it.isDigit() }.toLongOrNull() ?: continue
            valuesKb[key] = num
        }
        val totalKb = valuesKb["MemTotal"] ?: (fallbackTotalBytes / 1024L)
        val availKb = valuesKb["MemAvailable"] ?: valuesKb["MemFree"] ?: (fallbackAvailBytes / 1024L)
        val buffersKb = valuesKb["Buffers"] ?: 0L
        val cachedKb = (valuesKb["Cached"] ?: 0L) + (valuesKb["SReclaimable"] ?: 0L)
        val swapTotalKb = valuesKb["SwapTotal"] ?: 0L
        val swapFreeKb = valuesKb["SwapFree"] ?: 0L

        return RamBreakdownInfo(
            totalBytes = totalKb * 1024L,
            availableBytes = availKb * 1024L,
            buffersBytes = buffersKb * 1024L,
            cachedBytes = cachedKb * 1024L,
            swapTotalBytes = swapTotalKb * 1024L,
            swapFreeBytes = swapFreeKb * 1024L,
            zramTotalBytes = swapTotalKb * 1024L,
            isDetailedFromProcMeminfo = valuesKb.containsKey("MemTotal"),
        )
    }

    fun parseThermalZonesOutput(raw: String, maxZones: Int = 12): List<ThermalZoneInfo> {
        if (raw.isBlank()) return emptyList()
        val zones = mutableListOf<ThermalZoneInfo>()
        raw.lineSequence().take(maxZones).forEach { line ->
            val parts = line.split(':')
            if (parts.size == 2) {
                val rawTemp = parts[1].trim().toFloatOrNull() ?: return@forEach
                val celsius = normalizeThermalReading(rawTemp)
                if (celsius in 5f..120f) {
                    zones += ThermalZoneInfo(
                        name = parts[0].trim().ifBlank { "Zone" },
                        tempCelsius = celsius,
                    )
                }
            }
        }
        return zones
    }

    fun normalizeThermalReading(rawTemp: Float): Float = when {
        rawTemp > 1000f -> rawTemp / 1000f
        rawTemp > 150f -> rawTemp / 10f
        else -> rawTemp
    }

    fun mapOsThermalStatus(status: Int): OsThermalLevel = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> OsThermalLevel.NONE
        PowerManager.THERMAL_STATUS_LIGHT -> OsThermalLevel.LIGHT
        PowerManager.THERMAL_STATUS_MODERATE -> OsThermalLevel.MODERATE
        PowerManager.THERMAL_STATUS_SEVERE -> OsThermalLevel.SEVERE
        PowerManager.THERMAL_STATUS_CRITICAL -> OsThermalLevel.CRITICAL
        PowerManager.THERMAL_STATUS_EMERGENCY -> OsThermalLevel.EMERGENCY
        PowerManager.THERMAL_STATUS_SHUTDOWN -> OsThermalLevel.SHUTDOWN
        else -> OsThermalLevel.UNKNOWN
    }
}
