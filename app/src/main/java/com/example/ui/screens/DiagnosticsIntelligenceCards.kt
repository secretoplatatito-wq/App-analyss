package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ActiveDiagnosticAlert
import com.example.model.AlertSeverity
import com.example.model.AppDesignMode
import com.example.model.MonitoringProfile
import com.example.model.SystemTelemetry
import com.example.ui.theme.AdaptiveDiagnosticCard
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalTelemetryMonoFont
import com.example.util.Formatters

@Composable
fun SmartDiagnosticAlertsBanner(
    alerts: List<ActiveDiagnosticAlert>,
    onDismissAlert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (alerts.isEmpty()) return
    val diagColors = LocalDiagnosticColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("smart_alerts_banner"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        alerts.forEach { alert ->
            val tint = when (alert.severity) {
                AlertSeverity.CRITICAL -> MaterialTheme.colorScheme.error
                AlertSeverity.WARNING -> diagColors.cache
                AlertSeverity.INFO -> diagColors.ram
            }
            val icon = when (alert.severity) {
                AlertSeverity.CRITICAL -> Icons.Rounded.ErrorOutline
                AlertSeverity.WARNING -> Icons.Rounded.WarningAmber
                AlertSeverity.INFO -> Icons.Rounded.Info
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = tint.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = alert.severity.label,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = alert.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tint,
                        )
                        Text(
                            text = alert.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = { onDismissAlert(alert.id) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss alert",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonitoringProfileStrip(
    activeProfile: MonitoringProfile,
    onSelectProfile: (MonitoringProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(14.dp),
        maximalistRadius = 20.dp,
        modifier = modifier.testTag("monitoring_profile_strip"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Monitoring Profile",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${activeProfile.defaultIntervalMs / 1000f}s · ${activeProfile.historyWindowSize} pts",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MonitoringProfile.entries.forEach { profile ->
                    FilterChip(
                        selected = activeProfile == profile,
                        onClick = { onSelectProfile(profile) },
                        label = { Text(profile.label) },
                        modifier = Modifier.testTag("profile_chip_${profile.name.lowercase()}"),
                    )
                }
            }
            Text(
                text = activeProfile.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun CpuIntelligenceCard(
    telemetry: SystemTelemetry,
    modifier: Modifier = Modifier,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
        modifier = modifier.testTag("cpu_intelligence_card"),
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
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = diagColors.healthy,
                    )
                    Column {
                        Text(
                            text = "CPU Core Intelligence",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Governor ${telemetry.cpuGovernor}" +
                                if (telemetry.cpuLoadAverage.isNotBlank()) " · Load ${telemetry.cpuLoadAverage}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = telemetry.cpuUsagePercent?.let { Formatters.formatPercent(it) } ?: "Restricted",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                    fontWeight = FontWeight.Bold,
                    color = if (telemetry.cpuUsagePercent != null) diagColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (telemetry.cpuCores.isNotEmpty()) {
                val chunked = telemetry.cpuCores.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    chunked.forEach { rowCores ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowCores.forEach { core ->
                                val freqText = core.curMhz?.let { "$it MHz" }
                                    ?: if (core.isOnline) "Online" else "Offline"
                                val rangeText = if (core.minMhz != null && core.maxMhz != null) {
                                    "${core.minMhz}–${core.maxMhz}"
                                } else {
                                    core.governor
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                        alpha = if (designMode == AppDesignMode.LIQUID_GLASS) 0.60f else 1f,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "CPU ${core.coreIndex}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = rangeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = freqText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (core.isOnline) diagColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            if (rowCores.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            telemetry.cpuRestrictionNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun RamIntelligenceCard(
    telemetry: SystemTelemetry,
    modifier: Modifier = Modifier,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current
    val usedFraction = (telemetry.usedRamPercent / 100f).coerceIn(0f, 1f)
    val breakdown = telemetry.ramBreakdown

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
        modifier = modifier.testTag("ram_intelligence_card"),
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
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = diagColors.ram,
                    )
                    Column {
                        Text(
                            text = "RAM & ZRAM Pressure",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${Formatters.formatBytes(telemetry.freeRamBytes)} free / ${Formatters.formatBytes(telemetry.totalRamBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (telemetry.usedRamPercent >= 88f) diagColors.internetContainer else diagColors.ramContainer,
                ) {
                    Text(
                        text = "${telemetry.ramPressureLabel} · ${telemetry.usedRamPercent.toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                        fontWeight = FontWeight.Bold,
                        color = if (telemetry.usedRamPercent >= 88f) diagColors.internet else diagColors.ram,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(diagColors.ramContainer.copy(alpha = 0.6f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(usedFraction.coerceAtLeast(0.03f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (designMode == AppDesignMode.LIQUID_GLASS) {
                                Brush.horizontalGradient(listOf(diagColors.ram, MaterialTheme.colorScheme.primary))
                            } else {
                                Brush.horizontalGradient(listOf(diagColors.ram, diagColors.ram))
                            },
                        ),
                )
            }

            if (breakdown.isDetailedFromProcMeminfo) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiniStatBox(
                        label = "Buffers / Cached",
                        value = "${Formatters.formatBytes(breakdown.buffersBytes)} / ${Formatters.formatBytes(breakdown.cachedBytes)}",
                        modifier = Modifier.weight(1f),
                    )
                    MiniStatBox(
                        label = "ZRAM / Swap",
                        value = if (breakdown.swapTotalBytes > 0L) {
                            "${Formatters.formatBytes(breakdown.swapUsedBytes)} / ${Formatters.formatBytes(breakdown.swapTotalBytes)}"
                        } else {
                            "0 MB"
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Text(
                    text = "Connect Shizuku or Root if /proc/meminfo buffers & ZRAM swap breakdown are protected on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun StorageIntelligenceCard(
    telemetry: SystemTelemetry,
    onInspectTopStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current
    val usedPct = (telemetry.usedStoragePercent / 100f).coerceIn(0f, 1f)

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
        modifier = modifier.testTag("storage_intelligence_card"),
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
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = diagColors.cache,
                    )
                    Column {
                        Text(
                            text = "Storage Intelligence",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${Formatters.formatBytes(telemetry.freeStorageBytes)} free / ${Formatters.formatBytes(telemetry.totalStorageBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                androidx.compose.material3.OutlinedButton(
                    onClick = onInspectTopStorage,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("inspect_storage_apps_button"),
                ) {
                    Text("Inspect Apps", style = MaterialTheme.typography.labelMedium)
                }
            }

            LinearProgressIndicator(
                progress = { usedPct },
                color = diagColors.cache,
                trackColor = diagColors.cacheContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniStatBox(
                    label = "Measured Apps + Data",
                    value = if (telemetry.totalAppBytesEstimate > 0L) Formatters.formatBytes(telemetry.totalAppBytesEstimate) else "Grant Usage Access",
                    modifier = Modifier.weight(1f),
                )
                MiniStatBox(
                    label = "Measured App Caches",
                    value = if (telemetry.totalCacheBytesEstimate > 0L) Formatters.formatBytes(telemetry.totalCacheBytesEstimate) else "Grant Usage Access",
                    valueColor = diagColors.cache,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MiniStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
            alpha = if (designMode == AppDesignMode.LIQUID_GLASS) 0.62f else 1f,
        ),
        shape = RoundedCornerShape(if (designMode == AppDesignMode.LEGACY) 10.dp else 14.dp),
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
                fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
