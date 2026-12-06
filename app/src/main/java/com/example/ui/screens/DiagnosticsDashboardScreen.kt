package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppMetricEntry
import com.example.model.BatteryHealthInfo
import com.example.model.SystemTelemetry
import com.example.ui.theme.LocalDiagnosticColors
import com.example.util.Formatters

@Composable
fun DiagnosticsDashboardScreen(
    telemetry: SystemTelemetry,
    allApps: List<AppMetricEntry>,
    speedHistoryDownKbps: List<Float>,
    speedHistoryUpKbps: List<Float>,
    useFahrenheit: Boolean,
    modifier: Modifier = Modifier,
) {
    val diagColors = LocalDiagnosticColors.current

    val topRam = allApps.maxByOrNull { it.ramBytes }
    val topNet = allApps.maxByOrNull { it.netSpeedBytesPerSec.takeIf { s -> s > 0L } ?: it.totalDataBytes }
    val topCache = allApps.maxByOrNull { it.cacheBytes }
    val topStorage = allApps.maxByOrNull { it.totalStorageBytes }
    val topBattery = allApps.maxByOrNull { it.batterySharePercent }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Battery Health Card (Apple-style Capacity % + Cycle Count)
        item(key = "battery_health") {
            BatteryHealthCard(
                battery = telemetry.batteryHealth,
                useFahrenheit = useFahrenheit,
            )
        }

        // 2. Thermal & Temperature Zones Card
        item(key = "thermal_zones") {
            ThermalDiagnosticsCard(
                telemetry = telemetry,
                useFahrenheit = useFahrenheit,
            )
        }

        // 3. Real-Time Internet Speed & Throughput Graph
        item(key = "network_speed") {
            NetworkSpeedCard(
                telemetry = telemetry,
                downHistory = speedHistoryDownKbps,
                upHistory = speedHistoryUpKbps,
            )
        }

        // 4. Top Resource Consumers Summary
        item(key = "top_consumers") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Top Resource Consumers",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    TopConsumerRow(
                        icon = Icons.Rounded.Memory,
                        category = "Highest RAM",
                        appName = topRam?.appName ?: "None active",
                        metric = topRam?.let { "${Formatters.formatBytes(it.ramBytes)} (${Formatters.formatPercent(it.ramPercent)})" } ?: "—",
                        accent = diagColors.ram,
                    )
                    TopConsumerRow(
                        icon = Icons.Rounded.NetworkCheck,
                        category = "Highest Internet",
                        appName = topNet?.appName ?: "No data recorded",
                        metric = topNet?.let {
                            if (it.isUsingInternet) Formatters.formatSpeed(it.netSpeedBytesPerSec)
                            else Formatters.formatBytes(it.totalDataBytes)
                        } ?: "—",
                        accent = diagColors.internet,
                    )
                    TopConsumerRow(
                        icon = Icons.Rounded.CleaningServices,
                        category = "Highest Cache",
                        appName = topCache?.takeIf { it.cacheBytes > 0L }?.appName ?: "Grant Usage Access / Root",
                        metric = topCache?.takeIf { it.cacheBytes > 0L }?.let { Formatters.formatBytes(it.cacheBytes) } ?: "—",
                        accent = diagColors.cache,
                    )
                    TopConsumerRow(
                        icon = Icons.Rounded.Storage,
                        category = "Highest Storage",
                        appName = topStorage?.takeIf { it.totalStorageBytes > 0L }?.appName ?: "Grant Usage Access",
                        metric = topStorage?.takeIf { it.totalStorageBytes > 0L }?.let { Formatters.formatBytes(it.totalStorageBytes) } ?: "—",
                        accent = MaterialTheme.colorScheme.primary,
                    )
                    TopConsumerRow(
                        icon = Icons.Rounded.BatteryStd,
                        category = "Highest Battery",
                        appName = topBattery?.takeIf { it.batterySharePercent > 0f }?.appName ?: "Requires Root BatteryStats",
                        metric = topBattery?.takeIf { it.batterySharePercent > 0f }?.let { Formatters.formatPercent(it.batterySharePercent) } ?: "—",
                        accent = diagColors.healthy,
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryHealthCard(
    battery: BatteryHealthInfo,
    useFahrenheit: Boolean,
) {
    val diagColors = LocalDiagnosticColors.current
    val displayHealthPct = battery.healthPercent ?: when (battery.healthLabel) {
        "Good" -> 100
        "Overheat", "Cold" -> 85
        else -> 70
    }
    val healthColor = when {
        displayHealthPct >= 85 -> diagColors.healthy
        displayHealthPct >= 70 -> diagColors.cache
        else -> diagColors.internet
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("battery_health_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (battery.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = null,
                        tint = healthColor,
                    )
                    Column {
                        Text(
                            text = "Battery Health",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${battery.levelPercent}% · ${battery.statusLabel} (${battery.pluggedType})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Circular Capacity Gauge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(64.dp),
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 7.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = healthColor,
                            startAngle = -90f,
                            sweepAngle = 360f * (displayHealthPct / 100f),
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        text = if (battery.healthPercent != null) "${battery.healthPercent}%" else battery.healthLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = healthColor,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(
                    label = "Cycle Count",
                    value = battery.cycleCount?.toString() ?: "N/A (API <34/Kernel)",
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "Temperature",
                    value = Formatters.formatTemperature(battery.temperatureCelsius, useFahrenheit),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(
                    label = "Voltage / Current",
                    value = buildString {
                        append("${battery.voltageMv} mV")
                        if (battery.currentMa != null) append(" · ${battery.currentMa} mA")
                    },
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "Capacity (Full/Design)",
                    value = if (battery.currentFullCapacityMah != null && battery.designCapacityMah != null) {
                        "${battery.currentFullCapacityMah} / ${battery.designCapacityMah} mAh"
                    } else {
                        "${battery.technology} · ${battery.healthLabel}"
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ThermalDiagnosticsCard(
    telemetry: SystemTelemetry,
    useFahrenheit: Boolean,
) {
    val diagColors = LocalDiagnosticColors.current
    val primaryTemp = telemetry.cpuTempCelsius ?: telemetry.batteryHealth.temperatureCelsius
    val tempColor = when {
        primaryTemp >= 45f -> diagColors.internet
        primaryTemp >= 38f -> diagColors.cache
        else -> diagColors.healthy
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("thermal_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        tint = tempColor,
                    )
                    Text(
                        text = "Phone & Thermal Sensors",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = Formatters.formatTemperature(primaryTemp, useFahrenheit),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tempColor,
                )
            }

            LinearProgressIndicator(
                progress = { ((primaryTemp - 20f) / 50f).coerceIn(0.05f, 1f) },
                color = tempColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )

            if (telemetry.thermalZones.isNotEmpty()) {
                telemetry.thermalZones.take(6).forEach { zone ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = zone.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = Formatters.formatTemperature(zone.tempCelsius, useFahrenheit),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                Text(
                    text = "Battery thermal sensor active: ${Formatters.formatTemperature(telemetry.batteryHealth.temperatureCelsius, useFahrenheit)}. Grant root for direct SoC /sys/class/thermal zone telemetry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NetworkSpeedCard(
    telemetry: SystemTelemetry,
    downHistory: List<Float>,
    upHistory: List<Float>,
) {
    val diagColors = LocalDiagnosticColors.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("network_speed_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NetworkCheck,
                        contentDescription = null,
                        tint = diagColors.internet,
                    )
                    Column {
                        Text(
                            text = "Real-Time Internet Speed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${telemetry.networkType} · Link ${telemetry.linkDownstreamKbps / 1000} Mbps",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(
                    label = "Download",
                    value = Formatters.formatSpeed(telemetry.downloadBytesPerSec),
                    valueColor = diagColors.internet,
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "Upload",
                    value = Formatters.formatSpeed(telemetry.uploadBytesPerSec),
                    valueColor = diagColors.ram,
                    modifier = Modifier.weight(1f),
                )
            }

            // Live Throughput Sparkline
            if (downHistory.size >= 2) {
                val downColor = diagColors.internet
                val upColor = diagColors.ram
                val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                ) {
                    val maxVal = (downHistory.maxOrNull() ?: 1f)
                        .coerceAtLeast(upHistory.maxOrNull() ?: 1f)
                        .coerceAtLeast(10f)

                    drawLine(
                        color = gridColor,
                        start = Offset(0f, size.height * 0.5f),
                        end = Offset(size.width, size.height * 0.5f),
                        strokeWidth = 1.dp.toPx(),
                    )

                    fun drawSeries(values: List<Float>, color: Color) {
                        if (values.size < 2) return
                        val path = Path()
                        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
                        values.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val y = size.height - ((v / maxVal).coerceIn(0f, 1f) * (size.height - 8f)) - 4f
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    drawSeries(downHistory, downColor)
                    drawSeries(upHistory, upColor)
                }
            }

            Text(
                text = "Session total: ↓ ${Formatters.formatBytes(telemetry.totalSessionRxBytes)} · ↑ ${Formatters.formatBytes(telemetry.totalSessionTxBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TopConsumerRow(
    icon: ImageVector,
    category: String,
    appName: String,
    metric: String,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = appName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = metric,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }
}
