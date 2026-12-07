package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppDesignMode
import com.example.model.AppMetricEntry
import com.example.ui.glass.GlasmioMotionBottomSheet
import com.example.ui.glass.LiquidButton
import com.example.ui.theme.AdaptiveDiagnosticCard
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalGlassAmbientBackdrop
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalTelemetryMonoFont
import com.example.util.Formatters

@Composable
fun AppDetailSheet(
    app: AppMetricEntry,
    iconBitmap: ImageBitmap?,
    isProtected: Boolean,
    onDismiss: () -> Unit,
    onToggleProtect: () -> Unit,
    onLaunchApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onKill: () -> Unit,
    onForceStop: () -> Unit,
    onUninstall: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val diagColors = LocalDiagnosticColors.current
    val designMode = LocalAppDesignMode.current
    val reduceMotion = LocalReduceMotion.current
    val backdrop = LocalGlassAmbientBackdrop.current

    GlasmioMotionBottomSheet(
        onDismissRequest = onDismiss,
        designMode = designMode,
        reduceMotion = reduceMotion,
        modifier = Modifier.testTag("app_detail_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val iconShape = RoundedCornerShape(
                    when (designMode) {
                        AppDesignMode.LIQUID_GLASS -> 18.dp
                        AppDesignMode.MINIMALIST -> 10.dp
                        AppDesignMode.LEGACY -> 12.dp
                    },
                )
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.appName,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(iconShape),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(iconShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Android, contentDescription = null)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close details")
                }
            }

            // Status & Pin
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(
                        text = app.importanceLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (app.isSystemApp) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(
                            text = "System App",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                FilledTonalButton(
                    onClick = onToggleProtect,
                    modifier = Modifier.testTag("pin_protect_button"),
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isProtected) "Protected" else "Pin / Protect")
                }
            }

            // Resource Breakdown
            AdaptiveDiagnosticCard(
                legacyShape = RoundedCornerShape(14.dp),
                maximalistRadius = 20.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Live Resource Telemetry",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val ramDisplay = if (app.ramBytes > 0L) {
                        "${Formatters.formatBytes(app.ramBytes)} (${Formatters.formatPercent(app.ramPercent)})"
                    } else {
                        "Active (Non-Root PSS Restricted)"
                    }
                    DetailMetricRow("RAM Usage", ramDisplay, diagColors.ram)
                    DetailMetricRow("Live Internet Speed", if (app.isUsingInternet) Formatters.formatSpeed(app.netSpeedBytesPerSec) else "Idle", diagColors.internet)
                    DetailMetricRow("24h Network Data", Formatters.formatBytes(app.totalDataBytes), diagColors.internet)
                    DetailMetricRow("Cache Size", Formatters.formatBytes(app.cacheBytes), diagColors.cache)
                    DetailMetricRow("APK + User Data", "${Formatters.formatBytes(app.appSizeBytes)} + ${Formatters.formatBytes(app.dataSizeBytes)}", MaterialTheme.colorScheme.onSurface)
                    if (app.batterySharePercent > 0f) {
                        DetailMetricRow("Est. Battery Drain", Formatters.formatPercent(app.batterySharePercent), diagColors.healthy)
                    }
                }
            }

            // Package Metadata
            AdaptiveDiagnosticCard(
                legacyShape = RoundedCornerShape(14.dp),
                maximalistRadius = 20.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Package Details",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    DetailMetricRow("Version", "${app.versionName.ifBlank { "1.0" }} (${app.versionCode})", MaterialTheme.colorScheme.onSurface)
                    DetailMetricRow("UID / PIDs", "UID ${app.uid} · ${if (app.pidList.isEmpty()) "No exposed PIDs" else app.pidList.joinToString(", ")}", MaterialTheme.colorScheme.onSurface)
                    DetailMetricRow("SDK Range", "Min ${app.minSdk} · Target ${app.targetSdk}", MaterialTheme.colorScheme.onSurface)
                    DetailMetricRow("Installed / Updated", "${Formatters.formatDate(app.firstInstallTimeMs)} · ${Formatters.formatDate(app.lastUpdateTimeMs)}", MaterialTheme.colorScheme.onSurface)
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onLaunchApp,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open")
                }
                OutlinedButton(
                    onClick = onOpenAppInfo,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("App Info")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                    LiquidButton(
                        onClick = onKill,
                        backdrop = backdrop,
                        surfaceColor = diagColors.ram,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Kill RAM", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    LiquidButton(
                        onClick = onForceStop,
                        backdrop = backdrop,
                        surfaceColor = diagColors.internet,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Force Stop", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onKill,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kill RAM")
                    }
                    FilledTonalButton(
                        onClick = onForceStop,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = diagColors.internetContainer,
                            contentColor = diagColors.internet,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Force Stop")
                    }
                }
            }

            OutlinedButton(
                onClick = onUninstall,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail_uninstall_button"),
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Uninstall App (Triple Confirm)")
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DetailMetricRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
        )
    }
}
