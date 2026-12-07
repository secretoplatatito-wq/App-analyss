package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppDesignMode
import com.example.model.AppMetricEntry
import com.example.model.BatchActionType
import com.example.model.SortFilterMode
import com.example.model.SystemTelemetry
import com.example.ui.theme.AdaptiveDiagnosticCard
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalGlassAmbientBackdrop
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalTelemetryMonoFont
import com.example.ui.theme.liquidGlassFloatingSurface
import com.example.util.Formatters

@Composable
fun AppsMonitorScreen(
    telemetry: SystemTelemetry,
    apps: List<AppMetricEntry>,
    searchQuery: String,
    sortMode: SortFilterMode,
    sortAscending: Boolean,
    compactMode: Boolean,
    useFahrenheit: Boolean,
    rootEnabled: Boolean,
    isConnectingRoot: Boolean,
    isMultiSelectActive: Boolean,
    selectedPackages: Set<String>,
    protectedPackages: Set<String>,
    getAppIcon: (String) -> ImageBitmap?,
    onSearchQueryChange: (String) -> Unit,
    onSortModeChange: (SortFilterMode) -> Unit,
    onToggleSortDirection: () -> Unit,
    onToggleMultiSelect: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleAppSelection: (String) -> Unit,
    onInspectApp: (AppMetricEntry) -> Unit,
    onQuickRamBoost: () -> Unit,
    onConnectRoot: () -> Unit,
    onForceStopApp: (AppMetricEntry) -> Unit,
    onKillApp: (AppMetricEntry) -> Unit,
    onBatchAction: (BatchActionType) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    topBarExtraPadding: Dp = 0.dp,
    bottomBarExtraPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    if (isMultiSelectActive) {
        BackHandler(onBack = onClearSelection)
    }

    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val isMaximalist = designMode == AppDesignMode.MAXIMALIST
    val isMinimalist = designMode == AppDesignMode.MINIMALIST
    val ambientBackdrop = LocalGlassAmbientBackdrop.current
    val isDark = isSystemInDarkTheme()

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = if (isMinimalist) 0.dp else 16.dp,
                end = if (isMinimalist) 0.dp else 16.dp,
                top = 10.dp + topBarExtraPadding,
                bottom = 14.dp + bottomBarExtraPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(
                when {
                    isMinimalist -> 0.dp
                    compactMode -> 6.dp
                    isMaximalist -> 12.dp
                    else -> 10.dp
                },
            ),
        ) {
            // System Summary Strip + Connect Root + Quick RAM Boost
            item(key = "telemetry_strip") {
                CompactTelemetrySummaryCard(
                    telemetry = telemetry,
                    useFahrenheit = useFahrenheit,
                    rootEnabled = rootEnabled,
                    isConnectingRoot = isConnectingRoot,
                    onConnectRoot = onConnectRoot,
                    onQuickRamBoost = onQuickRamBoost,
                )
            }

            // Usage Access Prompt if not granted yet
            if (!telemetry.isUsageStatsGranted) {
                item(key = "usage_banner") {
                    AdaptiveDiagnosticCard(
                        accentTint = MaterialTheme.colorScheme.primaryContainer,
                        legacyShape = RoundedCornerShape(14.dp),
                        maximalistRadius = 22.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isMinimalist) 16.dp else 12.dp, vertical = 12.dp),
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
                                    text = "Grant Usage Access for cache, storage, and per-app network stats.",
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

            // Search + Multi-Select + Sort Toggle
            item(key = "search_and_controls") {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (isMinimalist) 16.dp else 0.dp,
                        vertical = if (isMinimalist) 10.dp else 0.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val fieldShape = when (designMode) {
                            AppDesignMode.MAXIMALIST -> RoundedCornerShape(22.dp)
                            AppDesignMode.MINIMALIST -> RoundedCornerShape(6.dp)
                            AppDesignMode.LEGACY -> RoundedCornerShape(14.dp)
                        }
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search apps or packages...") },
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
                            shape = fieldShape,
                            colors = when (designMode) {
                                AppDesignMode.MAXIMALIST -> OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.56f),
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f),
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.38f),
                                )
                                AppDesignMode.MINIMALIST -> OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                )
                                AppDesignMode.LEGACY -> OutlinedTextFieldDefaults.colors()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_search_input"),
                        )
                        if (isMinimalist) {
                            TextButton(
                                onClick = onToggleMultiSelect,
                                modifier = Modifier.testTag("toggle_multiselect_button"),
                            ) {
                                Text(if (isMultiSelectActive) "Done" else "Select")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onToggleMultiSelect,
                                shape = if (isMaximalist) RoundedCornerShape(20.dp) else ButtonDefaults.filledTonalShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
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
                    }

                    // Sort / Resource Filter Chips (Minimalist uses crisp underlined text tabs; Max/Legacy use chips)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(if (isMinimalist) 14.dp else 8.dp),
                    ) {
                        SortFilterMode.entries.forEach { mode ->
                            val selected = sortMode == mode
                            if (isMinimalist) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clickable { onSortModeChange(mode) }
                                        .padding(vertical = 4.dp)
                                        .testTag("filter_${mode.name.lowercase()}"),
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(2.dp)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            ),
                                    )
                                }
                            } else {
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSortModeChange(mode) },
                                    label = { Text(mode.label) },
                                    shape = if (isMaximalist) RoundedCornerShape(20.dp) else FilterChipDefaults.shape,
                                    modifier = Modifier.testTag("filter_${mode.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    // Color Legend Strip + Sort Direction Toggle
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${apps.size} active",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = if (!isMaximalist && !isMinimalist) null else LocalTelemetryMonoFont.current,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = onToggleSortDirection,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.testTag("sort_direction_button"),
                            ) {
                                Icon(
                                    imageVector = if (sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                    contentDescription = "Toggle sort direction",
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = if (sortAscending) "Low" else "High",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
                if (isMinimalist) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                    )
                }
            }

            // Selection Header when Multi-Select is active
            if (isMultiSelectActive) {
                item(key = "selection_bar") {
                    AdaptiveDiagnosticCard(
                        accentTint = MaterialTheme.colorScheme.secondaryContainer,
                        legacyShape = RoundedCornerShape(12.dp),
                        maximalistRadius = 18.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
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
                    AdaptiveDiagnosticCard(
                        legacyShape = RoundedCornerShape(14.dp),
                        maximalistRadius = 24.dp,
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
                                text = "Force-stopped or completely off apps are hidden. Try clearing search, switching filter tabs, or granting Usage Access.",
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
                        compactMode = compactMode,
                        isProtected = protectedPackages.contains(app.packageName),
                        isMultiSelectActive = isMultiSelectActive,
                        isSelected = selectedPackages.contains(app.packageName),
                        onClick = {
                            if (isMultiSelectActive) {
                                onToggleAppSelection(app.packageName)
                            } else {
                                onInspectApp(app)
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
        AnimatedVisibility(
            visible = selectedPackages.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            if (isMaximalist) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .liquidGlassFloatingSurface(
                            backdrop = ambientBackdrop,
                            shape = RoundedCornerShape(28.dp),
                            surfaceTint = if (isDark) {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
                            } else {
                                Color.White.copy(alpha = 0.72f)
                            },
                        ),
                ) {
                    BatchActionRow(diagColors = diagColors, onBatchAction = onBatchAction)
                }
            } else {
                Surface(
                    tonalElevation = if (isMinimalist) 0.dp else 6.dp,
                    shadowElevation = if (isMinimalist) 0.dp else 8.dp,
                    color = if (isMinimalist) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        if (isMinimalist) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
                        }
                        BatchActionRow(diagColors = diagColors, onBatchAction = onBatchAction)
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchActionRow(
    diagColors: com.example.ui.theme.DiagnosticColors,
    onBatchAction: (BatchActionType) -> Unit,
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

@Composable
private fun CompactTelemetrySummaryCard(
    telemetry: SystemTelemetry,
    useFahrenheit: Boolean,
    rootEnabled: Boolean,
    isConnectingRoot: Boolean,
    onConnectRoot: () -> Unit,
    onQuickRamBoost: () -> Unit,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val reduceMotion = LocalReduceMotion.current
    val monoFont = LocalTelemetryMonoFont.current
    val isMinimalist = designMode == AppDesignMode.MINIMALIST

    val targetProgress = (telemetry.usedRamPercent / 100f).coerceIn(0f, 1f)
    val ramProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (reduceMotion || isMinimalist) tween(120) else spring(),
        label = "ram_progress",
    )

    val fpsColor = when {
        telemetry.currentFps >= 50 -> diagColors.healthy
        telemetry.currentFps >= 30 -> diagColors.cache
        else -> diagColors.internet
    }

    val isRootActive = rootEnabled && telemetry.isRootAvailable

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 26.dp,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (isMinimalist) 16.dp else 16.dp,
                vertical = if (isMinimalist) 14.dp else 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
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

                if (isMinimalist) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${telemetry.currentFps} FPS",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = monoFont,
                            color = fpsColor,
                        )
                        TextButton(
                            onClick = onConnectRoot,
                            enabled = !isConnectingRoot,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("connect_root_pill_button"),
                        ) {
                            Text(
                                text = when {
                                    isConnectingRoot -> "su..."
                                    isRootActive -> "ROOT"
                                    else -> "Connect su"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isRootActive) diagColors.healthy else MaterialTheme.colorScheme.primary,
                            )
                        }
                        TextButton(
                            onClick = onQuickRamBoost,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("quick_ram_boost_button"),
                        ) {
                            Text("Boost", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Live FPS Pill
                        Surface(
                            color = fpsColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Text(
                                text = "${telemetry.currentFps} FPS",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                                fontWeight = FontWeight.Bold,
                                color = fpsColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }

                        // Clickable Connect su / Root Pill
                        Surface(
                            color = if (isRootActive) diagColors.healthyContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(enabled = !isConnectingRoot, onClick = onConnectRoot)
                                .testTag("connect_root_pill_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (isConnectingRoot) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(12.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = "Connect to su root",
                                        tint = if (isRootActive) diagColors.healthy else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                Text(
                                    text = when {
                                        isConnectingRoot -> "su..."
                                        isRootActive -> "ROOT"
                                        else -> "Connect su"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRootActive) diagColors.healthy else MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = onQuickRamBoost,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("quick_ram_boost_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = "Quick RAM Boost",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Boost", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (isMinimalist) {
                LinearProgressIndicator(
                    progress = { ramProgress },
                    color = diagColors.ram,
                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )
            } else if (designMode == AppDesignMode.MAXIMALIST) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(diagColors.ramContainer.copy(alpha = 0.55f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ramProgress.coerceAtLeast(0.03f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(diagColors.ram, MaterialTheme.colorScheme.primary),
                                ),
                            ),
                    )
                }
            } else {
                LinearProgressIndicator(
                    progress = { ramProgress },
                    color = diagColors.ram,
                    trackColor = diagColors.ramContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }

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
                MetricMiniPill(
                    label = "CPU",
                    value = telemetry.cpuUsagePercent?.let { Formatters.formatPercent(it) } ?: "Active",
                    color = diagColors.healthy,
                )
            }
        }
    }
}

@Composable
private fun MetricMiniPill(label: String, value: String, color: Color) {
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current
    Column {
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
            color = color,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppProcessRowCard(
    app: AppMetricEntry,
    iconBitmap: ImageBitmap?,
    compactMode: Boolean,
    isProtected: Boolean,
    isMultiSelectActive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onForceStop: () -> Unit,
    onKill: () -> Unit,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val reduceMotion = LocalReduceMotion.current
    val monoFont = LocalTelemetryMonoFont.current
    val isMinimalist = designMode == AppDesignMode.MINIMALIST

    val clipShape = when (designMode) {
        AppDesignMode.MAXIMALIST -> RoundedCornerShape(22.dp)
        AppDesignMode.MINIMALIST -> RoundedCornerShape(0.dp)
        AppDesignMode.LEGACY -> RoundedCornerShape(14.dp)
    }

    AdaptiveDiagnosticCard(
        isHighlighted = isSelected,
        legacyShape = RoundedCornerShape(14.dp),
        maximalistRadius = 22.dp,
        modifier = Modifier
            .clip(clipShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("app_row_${app.packageName}"),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (isMinimalist) 16.dp else if (compactMode) 10.dp else 12.dp,
                vertical = if (isMinimalist) 12.dp else if (compactMode) 10.dp else 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(if (compactMode || isMinimalist) 6.dp else 8.dp),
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

                val iconSize = if (compactMode || isMinimalist) 34.dp else 42.dp
                val iconShape = RoundedCornerShape(if (designMode == AppDesignMode.MAXIMALIST) 14.dp else 8.dp)
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = stringResource(R.string.cd_app_icon),
                        modifier = Modifier
                            .size(iconSize)
                            .clip(iconShape),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(iconSize)
                            .clip(iconShape)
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isProtected) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Protected from RAM Boost",
                                tint = diagColors.healthy,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (app.isUsingInternet) {
                            val pulseAlpha = if (designMode == AppDesignMode.MAXIMALIST && !reduceMotion) {
                                val inf = rememberInfiniteTransition(label = "net_pulse")
                                val a by inf.animateFloat(
                                    initialValue = 1f,
                                    targetValue = 0.35f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(700),
                                        repeatMode = RepeatMode.Reverse,
                                    ),
                                    label = "net_alpha",
                                )
                                a
                            } else {
                                1f
                            }
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(pulseAlpha)
                                    .clip(CircleShape)
                                    .background(diagColors.internet),
                            )
                        }
                    }
                    Text(
                        text = if (compactMode || isMinimalist) app.importanceLabel else "${app.importanceLabel} · ${app.packageName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // One-Click Force Stop / Kill buttons (Minimalist uses crisp text buttons; Max/Legacy use pills)
                if (isMinimalist) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (app.isBackgroundInactive) {
                            TextButton(
                                onClick = onKill,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("kill_btn_${app.packageName}"),
                            ) {
                                Text("Kill", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        TextButton(
                            onClick = onForceStop,
                            colors = ButtonDefaults.textButtonColors(contentColor = diagColors.internet),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("force_stop_btn_${app.packageName}"),
                        ) {
                            Text("Stop", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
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
            }

            val ramBadgeValue = if (app.ramBytes > 0L) {
                "${Formatters.formatBytes(app.ramBytes)} (${Formatters.formatPercent(app.ramPercent)})"
            } else {
                "Active (${app.importanceLabel})"
            }

            if (isMinimalist) {
                // True Minimalist: ultra-clean inline tabular telemetry with small color dots, zero pill clutter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MinimalMetricInline(color = diagColors.ram, text = ramBadgeValue, monoFont = monoFont)
                    if (app.isUsingInternet || app.totalDataBytes > 0L) {
                        val netText = if (app.isUsingInternet) {
                            Formatters.formatSpeed(app.netSpeedBytesPerSec)
                        } else {
                            Formatters.formatBytes(app.totalDataBytes)
                        }
                        MinimalMetricInline(color = diagColors.internet, text = netText, monoFont = monoFont)
                    }
                    if (app.cacheBytes > 0L) {
                        MinimalMetricInline(
                            color = diagColors.cache,
                            text = Formatters.formatBytes(app.cacheBytes),
                            monoFont = monoFont,
                        )
                    }
                }
            } else {
                // Resource Bars & Color-Coded Badges: Blue=RAM, Red=Internet, Yellow=Cache
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ResourceBadge(
                        label = "RAM",
                        value = ramBadgeValue,
                        fgColor = diagColors.ram,
                        bgColor = diagColors.ramContainer,
                        monoFont = if (designMode == AppDesignMode.LEGACY) null else monoFont,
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
                            monoFont = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (app.cacheBytes > 0L) {
                        ResourceBadge(
                            label = "CACHE",
                            value = Formatters.formatBytes(app.cacheBytes),
                            fgColor = diagColors.cache,
                            bgColor = diagColors.cacheContainer,
                            monoFont = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                            modifier = Modifier.weight(0.9f),
                        )
                    }
                }

                // Segmented Multi-Color Bar (Blue=RAM, Red=Internet, Yellow=Cache)
                if (!compactMode) {
                    SegmentedResourceBar(
                        ramBytes = app.ramBytes.coerceAtLeast(if (app.isActive) 1L else 0L),
                        netScoreBytes = if (app.isUsingInternet) app.netSpeedBytesPerSec * 120L else (app.totalDataBytes / 20L),
                        cacheBytes = app.cacheBytes,
                        ramColor = diagColors.ram,
                        netColor = diagColors.internet,
                        cacheColor = diagColors.cache,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalMetricInline(
    color: Color,
    text: String,
    monoFont: androidx.compose.ui.text.font.FontFamily,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = monoFont,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SegmentedResourceBar(
    ramBytes: Long,
    netScoreBytes: Long,
    cacheBytes: Long,
    ramColor: Color,
    netColor: Color,
    cacheColor: Color,
    trackColor: Color,
) {
    val total = (ramBytes + netScoreBytes + cacheBytes).coerceAtLeast(1L).toFloat()
    val ramWeight = (ramBytes / total).coerceAtLeast(0.06f)
    val netWeight = (netScoreBytes / total).coerceAtLeast(0f)
    val cacheWeight = (cacheBytes / total).coerceAtLeast(0f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(trackColor),
    ) {
        Box(
            modifier = Modifier
                .weight(ramWeight)
                .fillMaxHeight()
                .background(ramColor),
        )
        if (netWeight > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(netWeight)
                    .fillMaxHeight()
                    .background(netColor),
            )
        }
        if (cacheWeight > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(cacheWeight)
                    .fillMaxHeight()
                    .background(cacheColor),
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
    monoFont: androidx.compose.ui.text.font.FontFamily?,
    modifier: Modifier = Modifier,
) {
    val designMode = LocalAppDesignMode.current
    Surface(
        color = if (designMode == AppDesignMode.MAXIMALIST) bgColor.copy(alpha = 0.78f) else bgColor,
        shape = RoundedCornerShape(if (designMode == AppDesignMode.MAXIMALIST) 12.dp else 8.dp),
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
                fontFamily = monoFont,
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
