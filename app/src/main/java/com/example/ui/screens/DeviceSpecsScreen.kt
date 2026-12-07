package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppDesignMode
import com.example.model.DeviceSpecsInfo
import com.example.model.ShizukuStatus
import com.example.ui.motion.GyroDepthLayer
import com.example.ui.motion.LocalGyroTilt
import com.example.ui.motion.gyro3dLayer
import com.example.ui.theme.AdaptiveDiagnosticCard
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalTelemetryMonoFont
import com.example.util.Formatters

@Composable
fun DeviceSpecsScreen(
    specs: DeviceSpecsInfo,
    uptimeMs: Long,
    isRootAvailable: Boolean,
    shizukuStatus: ShizukuStatus = ShizukuStatus(),
    topBarExtraPadding: Dp = 0.dp,
    bottomBarExtraPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    var expandSensors by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("device_specs_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp + topBarExtraPadding,
            bottom = 16.dp + bottomBarExtraPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "soc_cpu") {
            SpecSectionCard(
                icon = Icons.Rounded.Memory,
                title = "Chipset & CPU",
                isHero = true,
            ) {
                SpecRow("Device", specs.deviceName)
                SpecRow("SoC / Platform", "${specs.socManufacturer} ${specs.socModel}".trim())
                SpecRow("Hardware / Board", "${specs.hardware} (${specs.board})")
                SpecRow("ABI Architecture", specs.abis)
                SpecRow("CPU Cores", "${specs.cpuCores} cores (Max ${specs.cpuMaxMhz} MHz)")
                SpecRow("CPU Governor", specs.cpuGovernor)
                SpecRow("OpenGL ES", "v${specs.glEsVersion}")
                if (specs.cpuFrequenciesMhz.isNotEmpty()) {
                    SpecRow(
                        "Live Core Clocks",
                        specs.cpuFrequenciesMhz.joinToString(" · ") { "${it}MHz" },
                    )
                }
            }
        }

        item(key = "memory_storage") {
            SpecSectionCard(
                icon = Icons.Rounded.Storage,
                title = "Memory & Storage",
            ) {
                SpecRow("Total RAM", specs.totalRamLabel)
                SpecRow("ZRAM / Swap", specs.zramSwapLabel)
                SpecRow("Internal Storage", specs.internalStorageLabel)
            }
        }

        item(key = "camera_specs") {
            SpecSectionCard(
                icon = Icons.Rounded.CameraAlt,
                title = "Camera Sensors (${specs.cameras.size})",
            ) {
                if (specs.cameras.isEmpty()) {
                    Text(
                        text = "No camera hardware reported on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    specs.cameras.forEachIndexed { idx, cam ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        SpecRow("${cam.facing} (ID ${cam.id})", "${cam.megapixels} (${cam.resolution})")
                        SpecRow("Optics", "Aperture ${cam.apertures} · Focal ${cam.focalLengths}")
                        SpecRow("Capabilities", "${cam.hardwareLevel} · Flash: ${if (cam.hasFlash) "Yes" else "No"}")
                    }
                }
            }
        }

        item(key = "display_os") {
            SpecSectionCard(
                icon = Icons.Rounded.PhoneAndroid,
                title = "Display & OS",
            ) {
                SpecRow("Resolution", "${specs.displayResolution} (${specs.displayDpi})")
                SpecRow("Refresh Rate", "${specs.refreshRateHz.toInt()} Hz")
                SpecRow("HDR Support", specs.hdrCapabilities)
                SpecRow("Android Version", "Android ${specs.androidVersion} (API ${specs.apiLevel})")
                if (specs.buildId.isNotBlank()) {
                    SpecRow("Build ID", specs.buildId)
                }
                SpecRow("Security Patch", specs.securityPatch)
                SpecRow("System Uptime", Formatters.formatDuration(uptimeMs))
                SpecRow("Kernel", specs.kernelVersion)
                val privText = when {
                    isRootAvailable -> "Root (su uid=0)"
                    shizukuStatus.isReady -> shizukuStatus.privilegeLabel
                    else -> "Standard"
                }
                SpecRow("SELinux / Privilege", "${specs.seLinuxStatus} · $privText")
            }
        }

        item(key = "sensors") {
            SpecSectionCard(
                icon = Icons.Rounded.Sensors,
                title = "Hardware Sensors (${specs.sensorsCount})",
            ) {
                val displayList = if (expandSensors) specs.allSensors.ifEmpty { specs.keySensors } else specs.keySensors
                if (displayList.isEmpty()) {
                    Text(
                        text = "No hardware sensors enumerated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(
                        modifier = Modifier.animateContentSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = displayList.joinToString("\n") { "• $it" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (specs.allSensors.size > specs.keySensors.size) {
                            TextButton(
                                onClick = { expandSensors = !expandSensors },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                modifier = Modifier.testTag("toggle_all_sensors_button"),
                            ) {
                                Text(
                                    if (expandSensors) "Collapse Sensor List"
                                    else "Show All ${specs.allSensors.size} Sensors",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecSectionCard(
    icon: ImageVector,
    title: String,
    isHero: Boolean = false,
    content: @Composable () -> Unit,
) {
    val designMode = LocalAppDesignMode.current
    val cardModifier = if (isHero && designMode == AppDesignMode.LIQUID_GLASS) {
        Modifier.gyro3dLayer(tilt = LocalGyroTilt.current, depthLayer = GyroDepthLayer.MID)
    } else {
        Modifier
    }

    AdaptiveDiagnosticCard(
        legacyShape = RoundedCornerShape(16.dp),
        maximalistRadius = 22.dp,
        modifier = cardModifier,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            content()
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    val designMode = LocalAppDesignMode.current
    val monoFont = LocalTelemetryMonoFont.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (designMode == AppDesignMode.LEGACY) null else monoFont,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f),
        )
    }
}
