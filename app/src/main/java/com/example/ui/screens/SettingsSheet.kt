package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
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
    appFootprintMb: Float,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onStylePresetChange: (AppStylePreset) -> Unit,
    onCompactModeChange: (Boolean) -> Unit,
    onRefreshIntervalChange: (Long) -> Unit,
    onUseFahrenheitChange: (Boolean) -> Unit,
    onRootEnabledChange: (Boolean) -> Unit,
    onShowSystemAppsChange: (Boolean) -> Unit,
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
                        text = "Visual Style Preset",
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

            // Toggles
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
                title = "Root Deep Control (su)",
                subtitle = if (isRootAvailable) {
                    "Root active (uid=0) — direct force-stop, cache wipe & sysfs access"
                } else {
                    "Root not detected — using standard Android diagnostic APIs"
                },
                checked = settings.rootEnabled,
                onCheckedChange = onRootEnabledChange,
                testTag = "root_toggle",
            )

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
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = if (isRootAvailable) diagColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (isRootAvailable) "Root Status: Granted" else "Root Status: Standard",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                FilledTonalButton(
                    onClick = onRecheckRoot,
                    modifier = Modifier.testTag("recheck_root_button"),
                ) {
                    Text(stringResource(R.string.action_check_root))
                }
            }

            HorizontalDivider()

            // App Analysis Own RAM Footprint (< 30 MB verification)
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
                            text = "App Analysis RAM Footprint",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Target: < 30.0 MB lightweight engine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = String.format(Locale.US, "%.1f MB", appFootprintMb),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (appFootprintMb < 30f) diagColors.healthy else diagColors.internet,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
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
