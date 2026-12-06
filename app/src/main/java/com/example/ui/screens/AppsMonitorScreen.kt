package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppMetricEntry
import com.example.model.BatchActionType
import com.example.model.SortFilterMode
import com.example.model.SystemTelemetry
import com.example.ui.theme.LocalDiagnosticColors
import com.example.util.Formatters

@Composable
fun AppsMonitorScreen(
    telemetry: SystemTelemetry,
    apps: List<AppMetricEntry>,
    searchQuery: String,
    sortMode: SortFilterMode,
    useFahrenheit: Boolean,
    isMultiSelectActive: Boolean,
    selectedPackages: Set<String>,
    getAppIcon: (String) -> ImageBitmap?,
    onSearchQueryChange: (String) -> Unit,
    onSortModeChange: (SortFilterMode) -> Unit,
    onToggleMultiSelect: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleAppSelection: (String) -> Unit,
    onForceStopApp: (AppMetricEntry) -> Unit,
    onKillApp: (AppMetricEntry) -> Unit,
    onBatchAction: (BatchActionType) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isMultiSelectActive) {
        BackHandler(onBack = onClearSelection)
    }

    val diagColors = LocalDiagnosticColors.current

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Compact System Summary Strip (Free RAM, Storage, Internet Speed, Temp)
            item(key = "telemetry_strip") {
                CompactTelemetrySummaryCard(
                    telemetry = telemetry,
                    useFahrenheit = useFahrenheit,
                )
            }

            // Usage Access Prompt if not granted yet
            if (!telemetry.isUsageStatsGranted) {
                item(key = "usage_banner") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Enable Deep App Telemetry",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Grant Usage Access for exact cache, storage, and per-app network stats.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            FilledTonalButton(
                                onClick = onOpenUsageAccessSettings,
                                modifier = Modifier.testTag("grant_usage_button"),
                            ) {
                                Text("Grant")
                            }
                        }
                    }
                }
            }

            // Search + Multi-Select Toggle
            item(key = "search_and_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search active apps...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = stringResource(R.string.cd_search),
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_search_input"),
                        )
                        FilledTonalButton(
                            onClick = onToggleMultiSelect,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("toggle_multiselect_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checklist,
                                contentDescription = stringResource(R.string.cd_select_mode),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isMultiSelectActive) "Done" else "Select")
                        }
                    }

                    // Sort / Resource Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SortFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { onSortModeChange(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("filter_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    // Color Legend Strip (Blue=RAM, Red=Internet, Yellow=Cache)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ColorLegendDot(color = diagColors.ram, label = "RAM")
                            ColorLegendDot(color = diagColors.internet, label = "Internet")
                            ColorLegendDot(color = diagColors.cache, label = "Cache")
                        }
                        Text(
                            text = "${apps.size} active",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Selection Header when Multi-Select is active
            if (isMultiSelectActive) {
                item(key = "selection_bar") {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${selectedPackages.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row {
                                TextButton(
                                    onClick = onSelectAll,
                                    modifier = Modifier.testTag("select_all_button"),
                                ) {
                                    Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.action_select_all))
                                }
                                TextButton(
                                    onClick = onClearSelection,
                                    modifier = Modifier.testTag("clear_selection_button"),
                                ) {
                                    Text(stringResource(R.string.action_clear_selection))
                                }
                            }
                        }
                    }
                }
            }

            if (apps.isEmpty()) {
                item(key = "empty_state") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = diagColors.ram,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "No matching active processes",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Inactive apps using 0 MB RAM are hidden. Try clearing search, switching filter tabs, or granting Usage Access / Root.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = apps,
                    key = { it.packageName },
                ) { app ->
                    val iconBitmap = remember(app.packageName) { getAppIcon(app.packageName) }
                    AppProcessRowCard(
                        app = app,
                        iconBitmap = iconBitmap,
                        isMultiSelectActive = isMultiSelectActive,
                        isSelected = selectedPackages.contains(app.packageName),
                        onClick = {
                            if (isMultiSelectActive) {
                                onToggleAppSelection(app.packageName)
                            }
                        },
                        onLongClick = { onToggleAppSelection(app.packageName) },
                        onForceStop = { onForceStopApp(app) },
                        onKill = { onKillApp(app) },
                    )
                }
            }
        }

        // Batch Action Bar (Clear Cache, Clear RAM, Force Stop, Uninstall)
        AnimatedVisibility(visible = selectedPackages.isNotEmpty()) {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    BatchActionButton(
                        icon = Icons.Rounded.CleaningServices,
                        label = "Cache",
                        tint = diagColors.cache,
                        onClick = { onBatchAction(BatchActionType.CLEAR_CACHE) },
                        testTag = "batch_clear_cache",
                    )
                    BatchActionButton(
                        icon = Icons.Rounded.Memory,
                        label = "Clear RAM",
                        tint = diagColors.ram,
                        onClick = { onBatchAction(BatchActionType.CLEAR_RAM) },
                        testTag = "batch_clear_ram",
                    )
                    BatchActionButton(
                        icon = Icons.Rounded.PowerSettingsNew,
                        label = "Force Stop",
                        tint = diagColors.internet,
                        onClick = { onBatchAction(BatchActionType.FORCE_STOP) },
                        testTag = "batch_force_stop",
                    )
                    BatchActionButton(
                        icon = Icons.Rounded.DeleteForever,
                        label = "Uninstall",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { onBatchAction(BatchActionType.UNINSTALL) },
                        testTag = "batch_uninstall",
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTelemetrySummaryCard(
    telemetry: SystemTelemetry,
    useFahrenheit: Boolean,
) {
    val diagColors = LocalDiagnosticColors.current
    val ramProgress = (telemetry.usedRamPercent / 100f).coerceIn(0f, 1f)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Free RAM: ${Formatters.formatBytes(telemetry.freeRamBytes)} / ${Formatters.formatBytes(telemetry.totalRamBytes)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Storage Free: ${Formatters.formatBytes(telemetry.freeStorageBytes)} / ${Formatters.formatBytes(telemetry.totalStorageBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    color = if (telemetry.isRootAvailable) diagColors.healthyContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (telemetry.isRootAvailable) diagColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (telemetry.isRootAvailable) "ROOT" else "STD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { ramProgress },
                color = diagColors.ram,
                trackColor = diagColors.ramContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MetricMiniPill(
                    label = "Net Down",
                    value = Formatters.formatSpeed(telemetry.downloadBytesPerSec),
                    color = diagColors.internet,
                )
                MetricMiniPill(
                    label = "Net Up",
                    value = Formatters.formatSpeed(telemetry.uploadBytesPerSec),
                    color = diagColors.ram,
                )
                MetricMiniPill(
                    label = "Temp",
                    value = Formatters.formatTemperature(
                        telemetry.cpuTempCelsius ?: telemetry.batteryHealth.temperatureCelsius,
                        useFahrenheit,
                    ),
                    color = diagColors.cache,
                )
            }
        }
    }
}

@Composable
private fun MetricMiniPill(label: String, value: String, color: Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppProcessRowCard(
    app: AppMetricEntry,
    iconBitmap: ImageBitmap?,
    isMultiSelectActive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onForceStop: () -> Unit,
    onKill: () -> Unit,
) {
    val diagColors = LocalDiagnosticColors.current

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("app_row_${app.packageName}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isMultiSelectActive) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        modifier = Modifier.testTag("checkbox_${app.packageName}"),
                    )
                }

                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = stringResource(R.string.cd_app_icon),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Android,
                            contentDescription = stringResource(R.string.cd_app_icon),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (app.isUsingInternet) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(diagColors.internet),
                            )
                        }
                    }
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // One-Click Force Stop / Kill buttons
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (app.isBackgroundInactive) {
                        OutlinedButton(
                            onClick = onKill,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("kill_btn_${app.packageName}"),
                        ) {
                            Text("Kill", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    FilledTonalButton(
                        onClick = onForceStop,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = diagColors.internetContainer,
                            contentColor = diagColors.internet,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("force_stop_btn_${app.packageName}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = stringResource(R.string.action_force_stop),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Resource Bars & Color-Coded Badges: Blue=RAM, Red=Internet, Yellow=Cache
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ResourceBadge(
                    label = "RAM",
                    value = "${Formatters.formatBytes(app.ramBytes)} (${Formatters.formatPercent(app.ramPercent)})",
                    fgColor = diagColors.ram,
                    bgColor = diagColors.ramContainer,
                    modifier = Modifier.weight(1.2f),
                )
                if (app.isUsingInternet || app.totalDataBytes > 0L) {
                    val netText = if (app.isUsingInternet) {
                        Formatters.formatSpeed(app.netSpeedBytesPerSec)
                    } else {
                        Formatters.formatBytes(app.totalDataBytes)
                    }
                    ResourceBadge(
                        label = "NET",
                        value = netText,
                        fgColor = diagColors.internet,
                        bgColor = diagColors.internetContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (app.cacheBytes > 0L) {
                    ResourceBadge(
                        label = "CACHE",
                        value = Formatters.formatBytes(app.cacheBytes),
                        fgColor = diagColors.cache,
                        bgColor = diagColors.cacheContainer,
                        modifier = Modifier.weight(0.9f),
                    )
                }
            }

            // Blue RAM Proportion Bar (+ optional Red Internet accent)
            LinearProgressIndicator(
                progress = { (app.ramPercent / 100f).coerceIn(0.02f, 1f) },
                color = diagColors.ram,
                trackColor = diagColors.ramContainer.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun ResourceBadge(
    label: String,
    value: String,
    fgColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fgColor,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ColorLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BatchActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = label, tint = tint)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
