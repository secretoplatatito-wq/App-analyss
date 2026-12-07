package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AlertRuleConfig
import com.example.model.AppDesignMode
import com.example.model.DashboardCardId
import com.example.model.DashboardDensity
import com.example.model.DiagnosticSettings
import com.example.model.MonitoringProfile
import com.example.model.MotionProfile
import com.example.model.SoundAssetState
import com.example.model.SoundSettings
import com.example.ui.glass.LiquidSlider
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalGlassAmbientBackdrop
import com.example.ui.theme.LocalTelemetryMonoFont
import java.util.Locale

@Composable
fun MotionAndGlassStudioSection(
    settings: DiagnosticSettings,
    onMotionProfileChange: (MotionProfile) -> Unit,
    onAnimationIntensityChange: (Float) -> Unit,
    onGlassOpacityChange: (Float) -> Unit,
    onGlassBlurChange: (Float) -> Unit,
) {
    val designMode = LocalAppDesignMode.current
    val backdrop = LocalGlassAmbientBackdrop.current
    val monoFont = LocalTelemetryMonoFont.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.MotionPhotosOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = "Motion & Glass Studio",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MotionProfile.entries.forEach { profile ->
                FilterChip(
                    selected = settings.motionProfile == profile,
                    onClick = { onMotionProfileChange(profile) },
                    label = { Text(profile.label) },
                    modifier = Modifier.testTag("motion_profile_${profile.name.lowercase()}"),
                )
            }
        }
        Text(
            text = settings.motionProfile.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        StudioSliderRow(
            label = "Animation Intensity",
            valueText = String.format(Locale.US, "%.2fx", settings.animationIntensity),
            value = settings.animationIntensity,
            valueRange = 0.5f..1.4f,
            onValueChange = onAnimationIntensityChange,
            designMode = designMode,
            backdrop = backdrop,
            monoFont = monoFont,
            testTag = "animation_intensity_slider",
        )

        if (settings.designMode == AppDesignMode.LIQUID_GLASS) {
            StudioSliderRow(
                label = "Glass Surface Opacity",
                valueText = "${(settings.glassSurfaceOpacity * 100).toInt()}%",
                value = settings.glassSurfaceOpacity,
                valueRange = 0.40f..0.92f,
                onValueChange = onGlassOpacityChange,
                designMode = designMode,
                backdrop = backdrop,
                monoFont = monoFont,
                testTag = "glass_opacity_slider",
            )
            StudioSliderRow(
                label = "Glass Blur Intensity",
                valueText = String.format(Locale.US, "%.1fx", settings.glassBlurIntensity),
                value = settings.glassBlurIntensity,
                valueRange = 0.5f..1.4f,
                onValueChange = onGlassBlurChange,
                designMode = designMode,
                backdrop = backdrop,
                monoFont = monoFont,
                testTag = "glass_blur_slider",
            )
        }
    }
}

@Composable
fun DashboardCustomizationSection(
    dashboardDensity: DashboardDensity,
    dashboardOrder: List<DashboardCardId>,
    hiddenCards: Set<DashboardCardId>,
    onDensityChange: (DashboardDensity) -> Unit,
    onMoveCard: (DashboardCardId, Int) -> Unit,
    onToggleCardVisible: (DashboardCardId, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = "Dashboard Layout & Density",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            DashboardDensity.entries.forEachIndexed { idx, density ->
                SegmentedButton(
                    shape = SegmentedButtonDefaults.itemShape(idx, DashboardDensity.entries.size),
                    selected = dashboardDensity == density,
                    onClick = { onDensityChange(density) },
                    modifier = Modifier.testTag("density_${density.name.lowercase()}"),
                ) {
                    Text(density.label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            dashboardOrder.forEachIndexed { index, cardId ->
                val visible = cardId !in hiddenCards
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = cardId.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onMoveCard(cardId, -1) },
                                enabled = index > 0,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move ${cardId.title} up", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { onMoveCard(cardId, 1) },
                                enabled = index < dashboardOrder.lastIndex,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move ${cardId.title} down", modifier = Modifier.size(16.dp))
                            }
                            Switch(
                                checked = visible,
                                onCheckedChange = { onToggleCardVisible(cardId, it) },
                                modifier = Modifier.testTag("card_visibility_${cardId.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SoundStudioSection(
    soundSettings: SoundSettings,
    assetStates: List<SoundAssetState>,
    onSoundSettingsChange: (SoundSettings) -> Unit,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val backdrop = LocalGlassAmbientBackdrop.current
    val monoFont = LocalTelemetryMonoFont.current
    val loadedCount = assetStates.count { it.isLoaded }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "Sound Studio (SoundPool)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "$loadedCount / ${assetStates.size} MP3 cues loaded · Respects silent/vibrate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = soundSettings.enabled,
                onCheckedChange = { onSoundSettingsChange(soundSettings.copy(enabled = it)) },
                modifier = Modifier.testTag("sound_master_toggle"),
            )
        }

        if (soundSettings.enabled) {
            StudioSliderRow(
                label = "Master Cue Volume",
                valueText = "${(soundSettings.masterVolume * 100).toInt()}%",
                value = soundSettings.masterVolume,
                valueRange = 0.1f..1.0f,
                onValueChange = { onSoundSettingsChange(soundSettings.copy(masterVolume = it)) },
                designMode = designMode,
                backdrop = backdrop,
                monoFont = monoFont,
                testTag = "sound_volume_slider",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = soundSettings.uiTapsEnabled,
                    onClick = { onSoundSettingsChange(soundSettings.copy(uiTapsEnabled = !soundSettings.uiTapsEnabled)) },
                    label = { Text("Taps") },
                )
                FilterChip(
                    selected = soundSettings.navigationEnabled,
                    onClick = { onSoundSettingsChange(soundSettings.copy(navigationEnabled = !soundSettings.navigationEnabled)) },
                    label = { Text("Tabs") },
                )
                FilterChip(
                    selected = soundSettings.telemetryActionsEnabled,
                    onClick = { onSoundSettingsChange(soundSettings.copy(telemetryActionsEnabled = !soundSettings.telemetryActionsEnabled)) },
                    label = { Text("Actions") },
                )
                FilterChip(
                    selected = soundSettings.alertsEnabled,
                    onClick = { onSoundSettingsChange(soundSettings.copy(alertsEnabled = !soundSettings.alertsEnabled)) },
                    label = { Text("Alerts") },
                )
            }
        }

        if (assetStates.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    assetStates.forEach { asset ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = asset.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = asset.sourceNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = if (asset.isLoaded) "Loaded" else "Awaiting MP3",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (asset.isLoaded) diagColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonitoringAndAlertsSection(
    monitoringProfile: MonitoringProfile,
    alertRules: AlertRuleConfig,
    onSelectMonitoringProfile: (MonitoringProfile) -> Unit,
    onAlertRulesChange: (AlertRuleConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "Monitoring Profile & Smart Alerts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Alerts: RAM >= ${alertRules.ramThresholdPercent}% · Temp >= ${alertRules.tempThresholdCelsius}°C · Batt <= ${alertRules.lowBatteryThresholdPercent}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = alertRules.enabled,
                onCheckedChange = { onAlertRulesChange(alertRules.copy(enabled = it)) },
                modifier = Modifier.testTag("smart_alerts_toggle"),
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
                    selected = monitoringProfile == profile,
                    onClick = { onSelectMonitoringProfile(profile) },
                    label = { Text(profile.label) },
                    modifier = Modifier.testTag("settings_profile_${profile.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    designMode: AppDesignMode,
    backdrop: com.kyant.backdrop.Backdrop?,
    monoFont: androidx.compose.ui.text.font.FontFamily,
    testTag: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = monoFont,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
            LiquidSlider(
                value = { value.coerceIn(valueRange) },
                onValueChange = onValueChange,
                valueRange = valueRange,
                visibilityThreshold = 0.02f,
                backdrop = backdrop,
                modifier = Modifier.testTag(testTag),
            )
        } else {
            Slider(
                value = value.coerceIn(valueRange),
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}
