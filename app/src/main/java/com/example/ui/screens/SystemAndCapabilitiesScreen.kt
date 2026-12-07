package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppDesignMode
import com.example.model.CapabilityTier
import com.example.model.SystemCapabilityEntry
import com.example.model.SystemTelemetry
import com.example.ui.glass.LiquidButton
import com.example.ui.glass.LiquidToggle
import com.example.ui.motion.GyroDepthLayer
import com.example.ui.motion.LocalGyroTilt
import com.example.ui.motion.gyro3dLayer
import com.example.ui.theme.AdaptiveDiagnosticCard
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalGlassAmbientBackdrop
import com.example.ui.theme.LocalTelemetryMonoFont

@Composable
fun SystemAndCapabilitiesScreen(
    telemetry: SystemTelemetry,
    capabilities: List<SystemCapabilityEntry>,
    rootEnabled: Boolean,
    shizukuEnabled: Boolean,
    isConnectingRoot: Boolean,
    onToggleRootEnabled: (Boolean) -> Unit,
    onConnectRoot: () -> Unit,
    onRecheckRoot: () -> Unit,
    onToggleShizukuEnabled: (Boolean) -> Unit,
    onConnectShizuku: () -> Unit,
    onDisconnectShizuku: () -> Unit,
    onTrimAllCaches: () -> Unit,
    onCapabilityRemediation: (String) -> Unit,
    onOpenExportReport: () -> Unit,
    topBarExtraPadding: Dp = 0.dp,
    bottomBarExtraPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current
    val backdrop = LocalGlassAmbientBackdrop.current
    val shizuku = telemetry.shizukuStatus

    val activeTier = when {
        rootEnabled && telemetry.isRootAvailable -> CapabilityTier.ROOT
        shizukuEnabled && shizuku.isReady -> CapabilityTier.SHIZUKU
        else -> CapabilityTier.STANDARD
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("system_capabilities_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp + topBarExtraPadding,
            bottom = 16.dp + bottomBarExtraPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Active Privilege Summary Card
        item(key = "privilege_summary") {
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = when (activeTier) {
                                    CapabilityTier.ROOT -> diagColors.healthy
                                    CapabilityTier.SHIZUKU -> MaterialTheme.colorScheme.primary
                                    CapabilityTier.STANDARD -> diagColors.ram
                                },
                            )
                            Column {
                                Text(
                                    text = "System & Privilege Hub",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Active Tier: ${activeTier.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenExportReport,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("system_export_report_button"),
                        ) {
                            Text(stringResource(R.string.action_export_report), style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Text(
                        text = when (activeTier) {
                            CapabilityTier.ROOT -> "Root (su uid=0) leads diagnostics with fallback to Shizuku and Standard Android APIs."
                            CapabilityTier.SHIZUKU -> "Shizuku (${shizuku.privilegeLabel}) unlocks elevated shell telemetry, force-stop & cache trim without full root."
                            CapabilityTier.STANDARD -> "Standard Android mode. Enable Usage Access, Overlay HUD, Shizuku, or optional Root (su) below to unlock deeper capabilities."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 2. Shizuku Bridge Hub
        item(key = "shizuku_hub") {
            AdaptiveDiagnosticCard(
                legacyShape = RoundedCornerShape(16.dp),
                maximalistRadius = 22.dp,
                modifier = Modifier.testTag("shizuku_hub_card"),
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
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = if (shizuku.isReady) diagColors.healthy else MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = "Shizuku Bridge",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = shizuku.privilegeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
                                    color = if (shizuku.isReady) diagColors.healthy else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                            LiquidToggle(
                                selected = { shizukuEnabled },
                                onSelect = onToggleShizukuEnabled,
                                backdrop = backdrop,
                                modifier = Modifier.testTag("shizuku_enabled_toggle"),
                            )
                        } else {
                            Switch(
                                checked = shizukuEnabled,
                                onCheckedChange = onToggleShizukuEnabled,
                                modifier = Modifier.testTag("shizuku_enabled_toggle"),
                            )
                        }
                    }

                    Text(
                        text = shizuku.lastMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                            LiquidButton(
                                onClick = onConnectShizuku,
                                backdrop = backdrop,
                                surfaceColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("connect_shizuku_button"),
                            ) {
                                Text(
                                    text = if (shizuku.isReady) "Refresh Shizuku" else stringResource(R.string.action_connect_shizuku),
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else {
                            Button(
                                onClick = onConnectShizuku,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("connect_shizuku_button"),
                            ) {
                                Text(
                                    if (shizuku.isReady) "Refresh Shizuku" else stringResource(R.string.action_connect_shizuku),
                                )
                            }
                        }

                        if (shizuku.isServiceBound) {
                            OutlinedButton(
                                onClick = onDisconnectShizuku,
                                modifier = Modifier.testTag("unbind_shizuku_button"),
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Unbind")
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = onTrimAllCaches,
                        enabled = (rootEnabled && telemetry.isRootAvailable) || (shizukuEnabled && shizuku.isReady),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trim_all_caches_button"),
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Trim All Device App Caches (pm trim-caches)")
                    }
                }
            }
        }

        // 3. Optional Root (su) Hub
        item(key = "root_hub") {
            AdaptiveDiagnosticCard(
                legacyShape = RoundedCornerShape(16.dp),
                maximalistRadius = 22.dp,
                modifier = Modifier.testTag("root_hub_card"),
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
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (telemetry.isRootAvailable) diagColors.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Column {
                                Text(
                                    text = "Root Superuser (su)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (rootEnabled && telemetry.isRootAvailable) {
                                        "Granted (uid=0)"
                                    } else {
                                        "Optional — Magisk / KernelSU / APatch"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (rootEnabled && telemetry.isRootAvailable) {
                                        diagColors.healthy
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                        if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                            LiquidToggle(
                                selected = { rootEnabled },
                                onSelect = onToggleRootEnabled,
                                backdrop = backdrop,
                                modifier = Modifier.testTag("system_root_toggle"),
                            )
                        } else {
                            Switch(
                                checked = rootEnabled,
                                onCheckedChange = onToggleRootEnabled,
                                modifier = Modifier.testTag("system_root_toggle"),
                            )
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
                                .testTag("system_connect_root_button"),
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
                                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (telemetry.isRootAvailable) "Reconnect su" else "Connect to su")
                            }
                        }
                        OutlinedButton(
                            onClick = onRecheckRoot,
                            enabled = !isConnectingRoot,
                            modifier = Modifier.testTag("system_check_root_button"),
                        ) {
                            Text(stringResource(R.string.action_check_root))
                        }
                    }
                }
            }
        }

        // 4. Live Capability Matrix
        item(key = "capability_matrix_header") {
            Text(
                text = "Live Capability Matrix",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }

        items(
            items = capabilities,
            key = { it.id },
        ) { entry ->
            CapabilityMatrixRow(
                entry = entry,
                onAction = { onCapabilityRemediation(entry.id) },
            )
        }
    }
}

@Composable
private fun CapabilityMatrixRow(
    entry: SystemCapabilityEntry,
    onAction: () -> Unit,
) {
    val diagColors = LocalDiagnosticColors.current
    val badgeColor = if (entry.isReady) diagColors.healthy else diagColors.cache

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(14.dp),
        maximalistRadius = 20.dp,
        modifier = Modifier.testTag("capability_row_${entry.id}"),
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (entry.isReady) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                        contentDescription = if (entry.isReady) "Ready" else "Requires permission or privilege",
                        tint = badgeColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.40f)),
                ) {
                    Text(
                        text = if (entry.isReady) {
                            entry.activeTier?.label ?: "Active"
                        } else {
                            "Needs ${entry.requiredTier.label}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            entry.remediationActionLabel?.let { label ->
                OutlinedButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("remediate_${entry.id}"),
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
