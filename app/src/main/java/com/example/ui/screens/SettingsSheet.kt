package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AlertRuleConfig
import com.example.model.AppDesignMode
import com.example.model.AppStylePreset
import com.example.model.DashboardCardId
import com.example.model.DashboardDensity
import com.example.model.DiagnosticSettings
import com.example.model.MonitoringProfile
import com.example.model.MotionProfile
import com.example.model.ShizukuStatus
import com.example.model.SoundAssetState
import com.example.model.SoundSettings
import com.example.model.ThemeMode
import com.example.ui.glass.GlasmioMotionBottomSheet
import com.example.ui.glass.LiquidButton
import com.example.ui.glass.LiquidSlider
import com.example.ui.glass.LiquidToggle
import com.example.ui.glass.LocalGlassQualityTier
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalGlassAmbientBackdrop
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalTelemetryMonoFont
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: DiagnosticSettings,
    isRootAvailable: Boolean,
    shizukuStatus: ShizukuStatus,
    soundAssetStates: List<SoundAssetState>,
    isConnectingRoot: Boolean,
    canDrawOverlays: Boolean,
    appFootprintMb: Float,
    onDismiss: () -> Unit,
    onDesignModeChange: (AppDesignMode) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onStylePresetChange: (AppStylePreset) -> Unit,
    onCompactModeChange: (Boolean) -> Unit,
    onRefreshIntervalChange: (Long) -> Unit,
    onUseFahrenheitChange: (Boolean) -> Unit,
    onOverlayHudChange: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onLiveNotificationChange: (Boolean) -> Unit,
    onRootEnabledChange: (Boolean) -> Unit,
    onShizukuEnabledChange: (Boolean) -> Unit,
    onConnectShizuku: () -> Unit,
    onOpenSystemHub: () -> Unit,
    onShowSystemAppsChange: (Boolean) -> Unit,
    onGyro3DEnabledChange: (Boolean) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onUseDynamicColorChange: (Boolean) -> Unit,
    onAdaptiveQualityChange: (Boolean) -> Unit,
    onMotionProfileChange: (MotionProfile) -> Unit,
    onAnimationIntensityChange: (Float) -> Unit,
    onGlassOpacityChange: (Float) -> Unit,
    onGlassBlurChange: (Float) -> Unit,
    onDashboardDensityChange: (DashboardDensity) -> Unit,
    onMoveDashboardCard: (DashboardCardId, Int) -> Unit,
    onToggleDashboardCardVisible: (DashboardCardId, Boolean) -> Unit,
    onSoundSettingsChange: (SoundSettings) -> Unit,
    onMonitoringProfileChange: (MonitoringProfile) -> Unit,
    onAlertRulesChange: (AlertRuleConfig) -> Unit,
    onReplayIntro: () -> Unit,
    onOpenAbout: () -> Unit,
    onConnectRoot: () -> Unit,
    onRecheckRoot: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val reduceMotion = LocalReduceMotion.current
    val glassTier = LocalGlassQualityTier.current
    val backdrop = LocalGlassAmbientBackdrop.current
    val monoFont = LocalTelemetryMonoFont.current

    GlasmioMotionBottomSheet(
        onDismissRequest = onDismiss,
        designMode = designMode,
        reduceMotion = reduceMotion,
        modifier = Modifier.testTag("settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (designMode == AppDesignMode.LIQUID_GLASS) glassTier.label else designMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                    )
                }
            }

            // Primary 2-Mode Modern Selector (Ultra Liquid Glass vs Minimalist); Legacy is under Advanced at bottom
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Appearance Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(AppDesignMode.LIQUID_GLASS, AppDesignMode.MINIMALIST).forEach { mode ->
                        DesignModePreviewCard(
                            mode = mode,
                            selected = settings.designMode == mode,
                            onClick = { onDesignModeChange(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("design_mode_${mode.name.lowercase()}"),
                        )
                    }
                }
            }

            // Motion & Glass Studio
            MotionAndGlassStudioSection(
                settings = settings,
                onMotionProfileChange = onMotionProfileChange,
                onAnimationIntensityChange = onAnimationIntensityChange,
                onGlassOpacityChange = onGlassOpacityChange,
                onGlassBlurChange = onGlassBlurChange,
            )

            // Hardware Gyro, Reduce Motion, Adaptive FPS, Replay Intro
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Hardware Motion & Quality",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                SettingsSwitchRow(
                    title = "Gyro 3D Parallax & Reflections",
                    subtitle = "Hardware tilt depth on gauges, glass highlights & 3D logo",
                    checked = settings.gyro3DEnabled,
                    onCheckedChange = onGyro3DEnabledChange,
                    testTag = "gyro_3d_toggle",
                )

                SettingsSwitchRow(
                    title = "Reduce Motion",
                    subtitle = "Disables springs, gyro parallax & intro choreography",
                    checked = settings.reduceMotion,
                    onCheckedChange = onReduceMotionChange,
                    testTag = "reduce_motion_toggle",
                )

                SettingsSwitchRow(
                    title = "Adaptive Frame-Rate Quality",
                    subtitle = "Steps down AGSL lens refraction automatically if device drops below 42 FPS",
                    checked = settings.adaptiveQualityEnabled,
                    onCheckedChange = onAdaptiveQualityChange,
                    testTag = "adaptive_quality_toggle",
                )

                OutlinedButton(
                    onClick = onReplayIntro,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("replay_intro_button"),
                ) {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Replay Launch Motion Graphic")
                }
            }

            HorizontalDivider()

            // Dark Mode & Palette
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Dark Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                        ) {
                            Text(
                                when (mode) {
                                    ThemeMode.SYSTEM -> "System"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.DARK -> "Dark"
                                },
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Color Palette (60/30/10 & Material You)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppStylePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.stylePreset == preset,
                            onClick = { onStylePresetChange(preset) },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("style_preset_${preset.name.lowercase()}"),
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsSwitchRow(
                        title = "Material You Dynamic Wallpaper Colors",
                        subtitle = "Overrides preset with system wallpaper palette (Android 12+)",
                        checked = settings.useDynamicColor,
                        onCheckedChange = onUseDynamicColorChange,
                        testTag = "dynamic_color_toggle",
                    )
                }
            }

            HorizontalDivider()

            // Monitoring Profile & Smart Alerts
            MonitoringAndAlertsSection(
                monitoringProfile = settings.monitoringProfile,
                alertRules = settings.alertRules,
                onSelectMonitoringProfile = onMonitoringProfileChange,
                onAlertRulesChange = onAlertRulesChange,
            )

            // Refresh Interval
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Real-Time Scan Interval", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Text(
                        text = String.format(Locale.US, "%.1fs", settings.refreshIntervalMs / 1000f),
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = monoFont,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                    LiquidSlider(
                        value = { settings.refreshIntervalMs.toFloat().coerceIn(1000f, 5000f) },
                        onValueChange = { raw ->
                            val snapped = ((raw / 500f).roundToLong() * 500L).coerceIn(1000L, 5000L)
                            if (snapped != settings.refreshIntervalMs) onRefreshIntervalChange(snapped)
                        },
                        valueRange = 1000f..5000f,
                        visibilityThreshold = 100f,
                        backdrop = backdrop,
                        modifier = Modifier.testTag("refresh_interval_slider"),
                    )
                }
                val intervals = listOf(1000L to "1s", 2000L to "2s", 5000L to "5s")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    intervals.forEachIndexed { index, (ms, label) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index, intervals.size),
                            selected = settings.refreshIntervalMs == ms,
                            onClick = { onRefreshIntervalChange(ms) },
                            modifier = Modifier.testTag("interval_$label"),
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            HorizontalDivider()

            // Dashboard Customization (Order, Visibility, Density)
            DashboardCustomizationSection(
                dashboardDensity = settings.dashboardDensity,
                dashboardOrder = settings.dashboardOrder,
                hiddenCards = settings.hiddenDashboardCards,
                onDensityChange = onDashboardDensityChange,
                onMoveCard = onMoveDashboardCard,
                onToggleCardVisible = onToggleDashboardCardVisible,
            )

            HorizontalDivider()

            // Sound Studio
            SoundStudioSection(
                soundSettings = settings.soundSettings,
                assetStates = soundAssetStates,
                onSoundSettingsChange = onSoundSettingsChange,
            )

            HorizontalDivider()

            // Floating HUD & Live Notification Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Real-Time HUD & Notifications", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

                SettingsSwitchIconRow(
                    icon = Icons.Rounded.Layers,
                    iconTint = diagColors.ram,
                    title = "Display Over Other Apps HUD",
                    subtitle = if (canDrawOverlays) "Floating pill showing FPS, RAM, Net, Temp & Battery" else "Overlay permission needed",
                    checked = settings.overlayHudEnabled,
                    onCheckedChange = onOverlayHudChange,
                    testTag = "overlay_hud_toggle",
                )
                if (!canDrawOverlays) {
                    OutlinedButton(
                        onClick = onOpenOverlayPermission,
                        modifier = Modifier.fillMaxWidth().testTag("grant_overlay_permission_button"),
                    ) {
                        Text("Grant Display Over Other Apps Permission")
                    }
                }
                SettingsSwitchIconRow(
                    icon = Icons.Rounded.NotificationsActive,
                    iconTint = diagColors.healthy,
                    title = "Real-Time Status Notification",
                    subtitle = "Live FPS, RAM, speed, temp & battery in status shade",
                    checked = settings.liveNotificationEnabled,
                    onCheckedChange = onLiveNotificationChange,
                    testTag = "live_notification_toggle",
                )
            }

            HorizontalDivider()

            SettingsSwitchRow(
                title = "Compact List Density",
                subtitle = "Show tighter rows to view more apps on screen",
                checked = settings.compactMode,
                onCheckedChange = onCompactModeChange,
                testTag = "compact_mode_toggle",
            )
            SettingsSwitchRow(
                title = "Fahrenheit Temperature (°F)",
                subtitle = "Switch thermal and battery temperature units",
                checked = settings.useFahrenheit,
                onCheckedChange = onUseFahrenheitChange,
                testTag = "fahrenheit_toggle",
            )
            SettingsSwitchRow(
                title = "Include System Apps",
                subtitle = "Show Android system packages in app list",
                checked = settings.showSystemApps,
                onCheckedChange = onShowSystemAppsChange,
                testTag = "system_apps_toggle",
            )

            HorizontalDivider()

            // Shizuku & Root (su) Privilege Controls
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Shizuku & Root (su) Privileges", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(onClick = onOpenSystemHub, modifier = Modifier.testTag("open_system_hub_button")) {
                        Text("System Hub", style = MaterialTheme.typography.labelMedium)
                    }
                }

                SettingsSwitchRow(
                    title = "Shizuku Shell Bridge (${shizukuStatus.privilegeLabel})",
                    subtitle = shizukuStatus.lastMessage,
                    checked = settings.shizukuEnabled,
                    onCheckedChange = onShizukuEnabledChange,
                    testTag = "settings_shizuku_toggle",
                )
                OutlinedButton(
                    onClick = onConnectShizuku,
                    modifier = Modifier.fillMaxWidth().testTag("settings_connect_shizuku_button"),
                ) {
                    Text(if (shizukuStatus.isReady) "Refresh Shizuku Connection" else stringResource(R.string.action_connect_shizuku))
                }

                SettingsSwitchRow(
                    title = "Optional Root Deep Control (su)",
                    subtitle = if (settings.rootEnabled && isRootAvailable) "Root active (uid=0)" else "Connect su on Magisk / KernelSU / APatch",
                    checked = settings.rootEnabled,
                    onCheckedChange = onRootEnabledChange,
                    testTag = "root_toggle",
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isRootAvailable) diagColors.healthy.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isRootAvailable) diagColors.healthy.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (isRootAvailable) diagColors.healthy else MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = if (isRootAvailable) "Root Status: Granted (uid=0)" else "Root Status: Standard Mode",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (isRootAvailable) "Connected via su superuser shell" else "Tap Connect to su to trigger superuser prompt",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                                LiquidButton(
                                    onClick = onConnectRoot,
                                    enabled = !isConnectingRoot,
                                    backdrop = backdrop,
                                    surfaceColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f).testTag("connect_root_button"),
                                ) {
                                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = when {
                                            isConnectingRoot -> "Connecting su..."
                                            isRootAvailable -> "Reconnect su"
                                            else -> "Connect to su"
                                        },
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            } else {
                                Button(
                                    onClick = onConnectRoot,
                                    enabled = !isConnectingRoot,
                                    modifier = Modifier.weight(1f).testTag("connect_root_button"),
                                ) {
                                    if (isConnectingRoot) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Connecting su...")
                                    } else {
                                        Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isRootAvailable) "Reconnect su" else "Connect to su")
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = onRecheckRoot,
                                enabled = !isConnectingRoot,
                                modifier = Modifier.testTag("recheck_root_button"),
                            ) {
                                Text(stringResource(R.string.action_check_root))
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Advanced / Compatibility -> Legacy Mode deliberately placed near the bottom
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (settings.designMode == AppDesignMode.LEGACY) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Advanced / Compatibility",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    SettingsSwitchRow(
                        title = "Legacy Mode (Original v1.0 Interface)",
                        subtitle = "Restores original v1.0 flat Material 3 UI, zero shaders (<30 MB RAM), while keeping all v2 telemetry & Shizuku features active.",
                        checked = settings.designMode == AppDesignMode.LEGACY,
                        onCheckedChange = { enabled ->
                            onDesignModeChange(if (enabled) AppDesignMode.LEGACY else AppDesignMode.LIQUID_GLASS)
                        },
                        testTag = "design_mode_legacy",
                    )
                }
            }

            // Live Footprint & About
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
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = diagColors.ram)
                    Column {
                        Text("App Process RAM (${settings.designMode.title})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (settings.designMode == AppDesignMode.LEGACY) "Legacy mode: zero shaders (<30 MB)" else "Includes backdrop pipeline & icon cache",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = String.format(Locale.US, "%.1f MB", appFootprintMb),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = monoFont,
                    fontWeight = FontWeight.Bold,
                    color = diagColors.ram,
                )
            }

            OutlinedButton(
                onClick = onOpenAbout,
                modifier = Modifier.fillMaxWidth().testTag("open_about_button"),
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("About & Open-Source Licenses (Apache-2.0)")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DesignModePreviewCard(
    mode: AppDesignMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        when (mode) {
                            AppDesignMode.LIQUID_GLASS -> Brush.linearGradient(
                                listOf(
                                    Color(0xFF0B0B0C),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.48f),
                                    Color(0xFF1F1F24),
                                ),
                            )
                            AppDesignMode.MINIMALIST -> Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surface,
                                    MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                            )
                            AppDesignMode.LEGACY -> Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                            )
                        },
                    )
                    .border(
                        1.dp,
                        if (mode == AppDesignMode.LIQUID_GLASS) Color.White.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        RoundedCornerShape(10.dp),
                    )
                    .padding(7.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (mode == AppDesignMode.MINIMALIST) MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                else Color.White.copy(alpha = 0.35f),
                            ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchIconRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val designMode = LocalAppDesignMode.current
    val backdrop = LocalGlassAmbientBackdrop.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint)
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
            LiquidToggle(selected = { checked }, onSelect = onCheckedChange, backdrop = backdrop, modifier = Modifier.testTag(testTag))
        } else {
            Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val designMode = LocalAppDesignMode.current
    val backdrop = LocalGlassAmbientBackdrop.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
            LiquidToggle(selected = { checked }, onSelect = onCheckedChange, backdrop = backdrop, modifier = Modifier.testTag(testTag))
        } else {
            Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
        }
    }
}
