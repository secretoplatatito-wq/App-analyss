package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.example.model.AppDesignMode
import com.example.model.AppStylePreset
import com.example.model.DiagnosticSettings
import com.example.model.ThemeMode
import com.example.ui.theme.LocalDiagnosticColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: DiagnosticSettings,
    isRootAvailable: Boolean,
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
    onShowSystemAppsChange: (Boolean) -> Unit,
    onConnectRoot: () -> Unit,
    onRecheckRoot: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    val diagColors = LocalDiagnosticColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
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

            // Interface Experience Selector with Visual Previews
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Interface Experience",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DesignModePreviewCard(
                        mode = AppDesignMode.MAXIMALIST,
                        selected = settings.designMode == AppDesignMode.MAXIMALIST,
                        onClick = { onDesignModeChange(AppDesignMode.MAXIMALIST) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("design_mode_maximalist"),
                    )
                    DesignModePreviewCard(
                        mode = AppDesignMode.MINIMALIST,
                        selected = settings.designMode == AppDesignMode.MINIMALIST,
                        onClick = { onDesignModeChange(AppDesignMode.MINIMALIST) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("design_mode_minimalist"),
                    )
                }
            }

            // Simple Dark Mode Toggle & Mode Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Dark Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ThemeMode.entries.size,
                            ),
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

            // Style Accent Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Color & Material You",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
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
            }

            HorizontalDivider()

            // Floating HUD & Live Notification Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Real-Time HUD & Notifications",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = diagColors.ram,
                        )
                        Column {
                            Text(
                                text = "Display Over Other Apps HUD",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (canDrawOverlays) {
                                    "Floating pill showing FPS, RAM, Net, Temp & Battery"
                                } else {
                                    "Overlay permission needed to draw over other apps"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.overlayHudEnabled,
                        onCheckedChange = onOverlayHudChange,
                        modifier = Modifier.testTag("overlay_hud_toggle"),
                    )
                }

                if (!canDrawOverlays) {
                    OutlinedButton(
                        onClick = onOpenOverlayPermission,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_overlay_permission_button"),
                    ) {
                        Text("Grant Display Over Other Apps Permission")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = diagColors.healthy,
                        )
                        Column {
                            Text(
                                text = "Real-Time Status Notification",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Live FPS, RAM, speed, temp & battery in status shade",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = settings.liveNotificationEnabled,
                        onCheckedChange = onLiveNotificationChange,
                        modifier = Modifier.testTag("live_notification_toggle"),
                    )
                }
            }

            HorizontalDivider()

            // Refresh Rate
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Real-Time Scan Interval",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
                val intervals = listOf(1000L to "1s", 2000L to "2s", 5000L to "5s")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    intervals.forEachIndexed { index, (ms, label) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = intervals.size,
                            ),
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

            // Diagnostic Toggles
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

            SettingsSwitchRow(
                title = "Optional Root Deep Control (su)",
                subtitle = if (settings.rootEnabled && isRootAvailable) {
                    "Root active (uid=0) — direct force-stop, cache wipe & sysfs access"
                } else if (settings.rootEnabled) {
                    "Root enabled in app — tap Connect to su below to trigger superuser prompt"
                } else {
                    "Works cleanly without root; tap Connect to su below on Magisk / KernelSU / APatch"
                },
                checked = settings.rootEnabled,
                onCheckedChange = onRootEnabledChange,
                testTag = "root_toggle",
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isRootAvailable) {
                    diagColors.healthy.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    1.dp,
                    if (isRootAvailable) {
                        diagColors.healthy.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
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
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (isRootAvailable) diagColors.healthy else MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = if (isRootAvailable) {
                                        "Root Status: Granted (uid=0)"
                                    } else {
                                        "Root Status: Standard Mode"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (isRootAvailable) {
                                        "Connected via su superuser shell"
                                    } else {
                                        "Tap Connect to su to open Magisk / KernelSU prompt"
                                    },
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
                        Button(
                            onClick = onConnectRoot,
                            enabled = !isConnectingRoot,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("connect_root_button"),
                        ) {
                            if (isConnectingRoot) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Connecting su...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isRootAvailable) "Reconnect su" else "Connect to su")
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

            HorizontalDivider()

            // Live App Memory Usage (Unrestricted)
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
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = diagColors.ram,
                    )
                    Column {
                        Text(
                            text = "App Memory Usage",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Unrestricted — Liquid Glass shaders & full icon cache",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = String.format(Locale.US, "%.1f MB", appFootprintMb),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = diagColors.ram,
                )
            }

            HorizontalDivider()

            // Advanced / Compatibility — Legacy Mode
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("advanced_compatibility_section"),
            ) {
                Text(
                    text = "Advanced / Compatibility",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (settings.designMode == AppDesignMode.LEGACY) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        if (settings.designMode == AppDesignMode.LEGACY) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        text = "Legacy Mode",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Return to the original App Analysis appearance.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = settings.designMode == AppDesignMode.LEGACY,
                                onCheckedChange = { enabled ->
                                    onDesignModeChange(
                                        if (enabled) AppDesignMode.LEGACY else AppDesignMode.MAXIMALIST,
                                    )
                                },
                                modifier = Modifier.testTag("design_mode_legacy_toggle"),
                            )
                        }

                        if (settings.designMode == AppDesignMode.LEGACY) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = { onDesignModeChange(AppDesignMode.MAXIMALIST) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Switch to Maximalist")
                                }
                                OutlinedButton(
                                    onClick = { onDesignModeChange(AppDesignMode.MINIMALIST) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Minimalist")
                                }
                            }
                        }
                    }
                }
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
    val diagColors = LocalDiagnosticColors.current
    val isMax = mode == AppDesignMode.MAXIMALIST
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Mini Visual Thumbnail Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isMax) {
                            Brush.linearGradient(
                                colors = listOf(
                                    diagColors.ram.copy(alpha = 0.28f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                    diagColors.healthy.copy(alpha = 0.22f),
                                ),
                            )
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surface,
                                    MaterialTheme.colorScheme.surface,
                                ),
                            )
                        },
                    )
                    .border(
                        1.dp,
                        if (isMax) Color.White.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        RoundedCornerShape(10.dp),
                    )
                    .padding(8.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isMax) 10.dp else 7.dp)
                                .clip(CircleShape)
                                .background(diagColors.ram),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isMax) 8.dp else 5.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(0.55f)
                                .height(if (isMax) 6.dp else 3.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(diagColors.ram),
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.25f)
                                .height(if (isMax) 6.dp else 3.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(diagColors.internet),
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.20f)
                                .height(if (isMax) 6.dp else 3.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(diagColors.cache),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Text(
                text = if (isMax) "M3 Expressive Violet & Liquid Glass" else "True Minimalist, zero-box hairline UI",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
