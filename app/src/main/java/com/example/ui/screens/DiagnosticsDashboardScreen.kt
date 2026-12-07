package com.example.ui.screens

import android.graphics.Matrix
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.example.model.ActiveDiagnosticAlert
import com.example.model.AppDesignMode
import com.example.model.AppMetricEntry
import com.example.model.BatteryHealthInfo
import com.example.model.DashboardCardId
import com.example.model.DashboardDensity
import com.example.model.MonitoringProfile
import com.example.model.OsThermalLevel
import com.example.model.SystemTelemetry
import com.example.ui.glass.LiquidToggle
import com.example.ui.motion.AppMotionSystem
import com.example.ui.motion.GyroDepthLayer
import com.example.ui.motion.LocalGyroTilt
import com.example.ui.motion.LocalMotionConfig
import com.example.ui.motion.gyro3dLayer
import com.example.ui.theme.AdaptiveDiagnosticCard
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalGlassAmbientBackdrop
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalTelemetryMonoFont
import com.example.util.Formatters
import java.util.Locale

@Composable
fun DiagnosticsDashboardScreen(
    telemetry: SystemTelemetry,
    allApps: List<AppMetricEntry>,
    activeAlerts: List<ActiveDiagnosticAlert>,
    speedHistoryDownKbps: List<Float>,
    speedHistoryUpKbps: List<Float>,
    tempHistoryCelsius: List<Float>,
    batteryHistoryPercent: List<Float>,
    dashboardOrder: List<DashboardCardId>,
    hiddenCards: Set<DashboardCardId>,
    dashboardDensity: DashboardDensity,
    monitoringProfile: MonitoringProfile,
    isTestingPing: Boolean,
    useFahrenheit: Boolean,
    overlayHudEnabled: Boolean,
    liveNotificationEnabled: Boolean,
    onDismissAlert: (String) -> Unit,
    onSelectMonitoringProfile: (MonitoringProfile) -> Unit,
    onToggleOverlayHud: (Boolean) -> Unit,
    onToggleLiveNotification: (Boolean) -> Unit,
    onRunLatencyTest: () -> Unit,
    onExportReport: () -> Unit,
    onInspectStorageApps: () -> Unit,
    topBarExtraPadding: Dp = 0.dp,
    bottomBarExtraPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val diagColors = LocalDiagnosticColors.current
    val topRam = allApps.maxByOrNull { it.ramBytes }
    val topNet = allApps.maxByOrNull { it.netSpeedBytesPerSec.takeIf { s -> s > 0L } ?: it.totalDataBytes }
    val topCache = allApps.maxByOrNull { it.cacheBytes }
    val topStorage = allApps.maxByOrNull { it.totalStorageBytes }
    val topBattery = allApps.maxByOrNull { it.batterySharePercent }

    val visibleCards = remember(dashboardOrder, hiddenCards) {
        dashboardOrder.filter { it !in hiddenCards }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_dashboard_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp + topBarExtraPadding,
            bottom = 16.dp + bottomBarExtraPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(dashboardDensity.spacingDp.dp),
    ) {
        if (activeAlerts.isNotEmpty()) {
            item(key = "smart_alerts") {
                SmartDiagnosticAlertsBanner(
                    alerts = activeAlerts,
                    onDismissAlert = onDismissAlert,
                )
            }
        }

        item(key = "monitoring_profile") {
            MonitoringProfileStrip(
                activeProfile = monitoringProfile,
                onSelectProfile = onSelectMonitoringProfile,
            )
        }

        items(
            items = visibleCards,
            key = { it.name },
        ) { cardId ->
            when (cardId) {
                DashboardCardId.SYSTEM_HEALTH -> SystemPressureOverviewCard(
                    telemetry = telemetry,
                    onExportReport = onExportReport,
                )

                DashboardCardId.CPU_INTELLIGENCE -> CpuIntelligenceCard(
                    telemetry = telemetry,
                )

                DashboardCardId.RAM_INTELLIGENCE -> RamIntelligenceCard(
                    telemetry = telemetry,
                )

                DashboardCardId.FPS_HUD -> FpsAndOverlayHudCard(
                    telemetry = telemetry,
                    overlayHudEnabled = overlayHudEnabled,
                    liveNotificationEnabled = liveNotificationEnabled,
                    onToggleOverlayHud = onToggleOverlayHud,
                    onToggleLiveNotification = onToggleLiveNotification,
                )

                DashboardCardId.BATTERY_HEALTH -> BatteryHealthCard(
                    battery = telemetry.batteryHealth,
                    batteryHistory = batteryHistoryPercent,
                    useFahrenheit = useFahrenheit,
                )

                DashboardCardId.THERMAL_ZONES -> ThermalDiagnosticsCard(
                    telemetry = telemetry,
                    tempHistory = tempHistoryCelsius,
                    useFahrenheit = useFahrenheit,
                )

                DashboardCardId.NETWORK_SPEED -> NetworkSpeedCard(
                    telemetry = telemetry,
                    downHistory = speedHistoryDownKbps,
                    upHistory = speedHistoryUpKbps,
                    isTestingPing = isTestingPing,
                    onRunLatencyTest = onRunLatencyTest,
                )

                DashboardCardId.STORAGE_INTELLIGENCE -> StorageIntelligenceCard(
                    telemetry = telemetry,
                    onInspectTopStorage = onInspectStorageApps,
                )

                DashboardCardId.TOP_CONSUMERS -> TopConsumersSummaryCard(
                    allApps = allApps,
                    topRam = topRam,
                    topNet = topNet,
                    topCache = topCache,
                    topStorage = topStorage,
                    topBattery = topBattery,
                    diagColors = diagColors,
                )
            }
        }
    }
}

@Composable
private fun TopConsumersSummaryCard(
    allApps: List<AppMetricEntry>,
    topRam: AppMetricEntry?,
    topNet: AppMetricEntry?,
    topCache: AppMetricEntry?,
    topStorage: AppMetricEntry?,
    topBattery: AppMetricEntry?,
    diagColors: com.example.ui.theme.DiagnosticColors,
) {
    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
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
                appName = topRam?.takeIf { it.ramBytes > 0L }?.appName ?: (allApps.firstOrNull { it.isActive }?.appName ?: "None active"),
                metric = topRam?.takeIf { it.ramBytes > 0L }?.let {
                    "${Formatters.formatBytes(it.ramBytes)} (${Formatters.formatPercent(it.ramPercent)})"
                } ?: "Protected (Standard)",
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
                appName = topBattery?.takeIf { it.batterySharePercent > 0f }?.appName ?: "Connect Shizuku / Root",
                metric = topBattery?.takeIf { it.batterySharePercent > 0f }?.let { Formatters.formatPercent(it.batterySharePercent) } ?: "—",
                accent = diagColors.healthy,
            )
        }
    }
}

@Composable
private fun SystemPressureOverviewCard(
    telemetry: SystemTelemetry,
    onExportReport: () -> Unit,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val reduceMotion = LocalReduceMotion.current
    val monoFont = LocalTelemetryMonoFont.current

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 24.dp,
        modifier = if (designMode == AppDesignMode.LIQUID_GLASS) {
            Modifier.gyro3dLayer(tilt = LocalGyroTilt.current, depthLayer = GyroDepthLayer.FRONT)
        } else {
            Modifier
        },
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (designMode == AppDesignMode.LIQUID_GLASS) {
                        ExpressiveMorphBadge(
                            tint = MaterialTheme.colorScheme.primaryContainer,
                            reduceMotion = reduceMotion,
                        )
                    }
                    Column {
                        Text(
                            text = "System Health Overview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = buildString {
                                append("Uptime ${Formatters.formatDuration(telemetry.uptimeMs)}")
                                if (telemetry.cpuLoadAverage.isNotBlank()) {
                                    append(" · Load ${telemetry.cpuLoadAverage}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onExportReport,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("export_report_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                RadialGauge(
                    title = "RAM Used",
                    percent = telemetry.usedRamPercent,
                    centerText = "${telemetry.usedRamPercent.toInt()}%",
                    color = diagColors.ram,
                )
                RadialGauge(
                    title = "Storage",
                    percent = telemetry.usedStoragePercent,
                    centerText = "${telemetry.usedStoragePercent.toInt()}%",
                    color = diagColors.cache,
                )
                RadialGauge(
                    title = "CPU Load",
                    percent = telemetry.cpuUsagePercent ?: 0f,
                    centerText = telemetry.cpuUsagePercent?.let { "${it.toInt()}%" } ?: "N/A",
                    color = diagColors.healthy,
                )
            }
        }
    }
}

@Composable
private fun ExpressiveMorphBadge(
    tint: Color,
    reduceMotion: Boolean,
) {
    val morph = remember {
        val polyA = RoundedPolygon(
            numVertices = 8,
            radius = 1f,
            rounding = CornerRounding(radius = 0.25f),
        )
        val polyB = RoundedPolygon(
            numVertices = 12,
            radius = 1f,
            rounding = CornerRounding(radius = 0.65f),
        )
        Morph(polyA, polyB)
    }
    val matrix = remember { Matrix() }
    val androidPath = remember { android.graphics.Path() }

    val progress = if (reduceMotion) {
        0.5f
    } else {
        val inf = rememberInfiniteTransition(label = "expressive_morph")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "morph_t",
        )
        p
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(34.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            androidPath.reset()
            morph.toPath(progress = progress, path = androidPath)
            matrix.reset()
            matrix.setScale(size.width * 0.45f, size.height * 0.45f)
            matrix.postTranslate(size.width * 0.5f, size.height * 0.5f)
            androidPath.transform(matrix)
            drawPath(
                path = androidPath.asComposePath(),
                color = tint,
            )
        }
        Icon(
            imageVector = Icons.Rounded.Speed,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun FpsAndOverlayHudCard(
    telemetry: SystemTelemetry,
    overlayHudEnabled: Boolean,
    liveNotificationEnabled: Boolean,
    onToggleOverlayHud: (Boolean) -> Unit,
    onToggleLiveNotification: (Boolean) -> Unit,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current
    val backdrop = LocalGlassAmbientBackdrop.current

    val fpsRatio = (telemetry.currentFps.toFloat() / telemetry.targetRefreshRateHz.coerceAtLeast(60f)).coerceIn(0f, 1f)
    val fpsColor = when {
        telemetry.currentFps >= 50 -> diagColors.healthy
        telemetry.currentFps >= 30 -> diagColors.cache
        else -> diagColors.internet
    }

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
        modifier = Modifier.testTag("fps_hud_card"),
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
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = fpsColor,
                    )
                    Column {
                        Text(
                            text = "Real-Time FPS & Overlay HUD",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f ms frame time · Panel %.0f Hz",
                                telemetry.frameTimeMs,
                                telemetry.targetRefreshRateHz,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                RadialGauge(
                    title = "Live FPS",
                    percent = fpsRatio * 100f,
                    centerText = "${telemetry.currentFps}",
                    color = fpsColor,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = diagColors.ram,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Display Over Other Apps HUD",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (telemetry.canDrawOverlays) {
                                "Floating pill: FPS, RAM, Net, Temp, Battery"
                            } else {
                                "Requires Display Over Other Apps permission"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                    LiquidToggle(
                        selected = { overlayHudEnabled },
                        onSelect = onToggleOverlayHud,
                        backdrop = backdrop,
                        modifier = Modifier.testTag("dashboard_overlay_hud_toggle"),
                    )
                } else {
                    Switch(
                        checked = overlayHudEnabled,
                        onCheckedChange = onToggleOverlayHud,
                        modifier = Modifier.testTag("dashboard_overlay_hud_toggle"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = diagColors.healthy,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Live Status Notification",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Ongoing notification bar telemetry monitor",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                    LiquidToggle(
                        selected = { liveNotificationEnabled },
                        onSelect = onToggleLiveNotification,
                        backdrop = backdrop,
                        modifier = Modifier.testTag("dashboard_live_notification_toggle"),
                    )
                } else {
                    Switch(
                        checked = liveNotificationEnabled,
                        onCheckedChange = onToggleLiveNotification,
                        modifier = Modifier.testTag("dashboard_live_notification_toggle"),
                    )
                }
            }
        }
    }
}

@Composable
private fun RadialGauge(
    title: String,
    percent: Float,
    centerText: String,
    color: Color,
) {
    val designMode = LocalAppDesignMode.current
    val motionConfig = LocalMotionConfig.current
    val monoFont = LocalTelemetryMonoFont.current
    val track = MaterialTheme.colorScheme.surfaceContainerHigh

    val animatedPercent by animateFloatAsState(
        targetValue = percent.coerceIn(0f, 100f),
        animationSpec = AppMotionSystem.gaugeSpring(motionConfig),
        label = "gauge_anim",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(72.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 7.dp.toPx()
                drawArc(
                    color = track,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = color,
                    startAngle = 135f,
                    sweepAngle = 270f * (animatedPercent / 100f),
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Text(
                text = centerText,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                fontWeight = FontWeight.Bold,
                color = color,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BatteryHealthCard(
    battery: BatteryHealthInfo,
    batteryHistory: List<Float>,
    useFahrenheit: Boolean,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current
    val sparkPath = remember { Path() }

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

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
        modifier = Modifier.testTag("battery_health_card"),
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
                            text = "Battery Intelligence",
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
                        fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                        fontWeight = FontWeight.Bold,
                        color = healthColor,
                    )
                }
            }

            if (batteryHistory.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                ) {
                    sparkPath.reset()
                    val stepX = size.width / (batteryHistory.size - 1).coerceAtLeast(1)
                    batteryHistory.forEachIndexed { idx, lvl ->
                        val x = idx * stepX
                        val norm = (lvl / 100f).coerceIn(0f, 1f)
                        val y = size.height - norm * (size.height - 6f) - 3f
                        if (idx == 0) sparkPath.moveTo(x, y) else sparkPath.lineTo(x, y)
                    }
                    drawPath(
                        path = sparkPath,
                        color = healthColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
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
                    label = "Power Draw",
                    value = buildString {
                        append("${battery.voltageMv} mV")
                        if (battery.currentMa != null) append(" · ${battery.currentMa} mA")
                        if (battery.wattageWatts != null) append(" (${String.format(Locale.US, "%.1fW", battery.wattageWatts)})")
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
    tempHistory: List<Float>,
    useFahrenheit: Boolean,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current

    val primaryTemp = telemetry.cpuTempCelsius ?: telemetry.batteryHealth.temperatureCelsius
    val tempColor = when {
        primaryTemp >= 45f || telemetry.osThermalLevel >= OsThermalLevel.SEVERE -> diagColors.internet
        primaryTemp >= 38f || telemetry.osThermalLevel == OsThermalLevel.MODERATE -> diagColors.cache
        else -> diagColors.healthy
    }
    val sparkPath = remember { Path() }

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
        modifier = Modifier.testTag("thermal_card"),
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
                    Column {
                        Text(
                            text = "Thermal Intelligence",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "OS Thermal State: ${telemetry.osThermalLevel.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = Formatters.formatTemperature(primaryTemp, useFahrenheit),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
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

            if (tempHistory.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    val minT = (tempHistory.minOrNull() ?: 25f) - 2f
                    val maxT = ((tempHistory.maxOrNull() ?: 45f) + 2f).coerceAtLeast(minT + 4f)
                    sparkPath.reset()
                    val stepX = size.width / (tempHistory.size - 1).coerceAtLeast(1)
                    tempHistory.forEachIndexed { idx, t ->
                        val x = idx * stepX
                        val norm = ((t - minT) / (maxT - minT)).coerceIn(0f, 1f)
                        val y = size.height - norm * (size.height - 6f) - 3f
                        if (idx == 0) sparkPath.moveTo(x, y) else sparkPath.lineTo(x, y)
                    }
                    drawPath(
                        path = sparkPath,
                        color = tempColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }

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
                            fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                Text(
                    text = "Battery thermal sensor active: ${Formatters.formatTemperature(telemetry.batteryHealth.temperatureCelsius, useFahrenheit)}. Connect Shizuku or Root for kernel /sys/class/thermal zone readings.",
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
    isTestingPing: Boolean,
    onRunLatencyTest: () -> Unit,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current
    val strokePath = remember { Path() }
    val areaPath = remember { Path() }
    val wifi = telemetry.wifiDetails

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
        modifier = Modifier.testTag("network_speed_card"),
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
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NetworkCheck,
                        contentDescription = null,
                        tint = diagColors.internet,
                    )
                    Column {
                        Text(
                            text = "Network Intelligence",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = buildString {
                                append(telemetry.networkType)
                                if (wifi.ssid != null) append(" (${wifi.ssid})")
                                val speedMbps = wifi.linkSpeedMbps ?: (telemetry.linkDownstreamKbps / 1000)
                                append(" · $speedMbps Mbps")
                                if (wifi.frequencyMhz != null) append(" · ${wifi.frequencyMhz} MHz")
                                if (telemetry.signalStrengthDbm != null) append(" · ${telemetry.signalStrengthDbm} dBm")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onRunLatencyTest,
                    enabled = !isTestingPing,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("ping_test_button"),
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            isTestingPing -> "..."
                            telemetry.pingLatencyMs != null -> "${telemetry.pingLatencyMs} ms"
                            else -> "Ping"
                        },
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(
                    label = "Device Download",
                    value = Formatters.formatSpeed(telemetry.downloadBytesPerSec),
                    valueColor = diagColors.internet,
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = "Device Upload",
                    value = Formatters.formatSpeed(telemetry.uploadBytesPerSec),
                    valueColor = diagColors.ram,
                    modifier = Modifier.weight(1f),
                )
            }

            if (downHistory.size >= 2) {
                val downColor = diagColors.internet
                val upColor = diagColors.ram
                val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp),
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

                    fun drawSeries(values: List<Float>, color: Color, fillArea: Boolean) {
                        if (values.size < 2) return
                        strokePath.reset()
                        areaPath.reset()
                        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
                        values.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val y = size.height - ((v / maxVal).coerceIn(0f, 1f) * (size.height - 8f)) - 4f
                            if (idx == 0) {
                                strokePath.moveTo(x, y)
                                areaPath.moveTo(x, size.height)
                                areaPath.lineTo(x, y)
                            } else {
                                strokePath.lineTo(x, y)
                                areaPath.lineTo(x, y)
                            }
                        }
                        if (fillArea) {
                            areaPath.lineTo(size.width, size.height)
                            areaPath.close()
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(color.copy(alpha = 0.22f), Color.Transparent),
                                ),
                            )
                        }
                        drawPath(
                            path = strokePath,
                            color = color,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    drawSeries(downHistory, downColor, fillArea = true)
                    drawSeries(upHistory, upColor, fillArea = false)
                }
            }

            Text(
                text = "Device session: ↓ ${Formatters.formatBytes(telemetry.totalSessionRxBytes)} · ↑ ${Formatters.formatBytes(telemetry.totalSessionTxBytes)}" +
                    if (telemetry.totalUidRxBytesEstimate > 0L) {
                        " · App UIDs since boot: ↓ ${Formatters.formatBytes(telemetry.totalUidRxBytesEstimate)}"
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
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
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current

    Surface(
        color = when (designMode) {
            AppDesignMode.LIQUID_GLASS -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
            AppDesignMode.MINIMALIST -> MaterialTheme.colorScheme.surfaceContainerHigh
            AppDesignMode.LEGACY -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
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

@Composable
private fun TopConsumerRow(
    icon: ImageVector,
    category: String,
    appName: String,
    metric: String,
    accent: Color,
) {
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current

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
            fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }
}
