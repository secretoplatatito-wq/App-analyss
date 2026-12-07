package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppDesignMode
import com.example.model.ReportExportConfig
import com.example.model.ReportFormat
import com.example.ui.glass.GlasmioMotionDialog
import com.example.ui.glass.LiquidButton
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalGlassAmbientBackdrop
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalTelemetryMonoFont

@Composable
fun ReportExportDialog(
    config: ReportExportConfig,
    previewText: String,
    onConfigChange: (ReportExportConfig) -> Unit,
    onDismiss: () -> Unit,
    onSaveToFile: () -> Unit,
    onShareReport: () -> Unit,
) {
    val designMode = LocalAppDesignMode.current
    val reduceMotion = LocalReduceMotion.current
    val backdrop = LocalGlassAmbientBackdrop.current
    val monoFont = LocalTelemetryMonoFont.current

    GlasmioMotionDialog(
        onDismissRequest = onDismiss,
        designMode = designMode,
        reduceMotion = reduceMotion,
        modifier = Modifier.testTag("report_export_dialog"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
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
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = "Diagnostic Report Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Privacy-safe snapshot (no hardware serials)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_export_dialog_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close export dialog")
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ReportFormat.entries.forEachIndexed { index, fmt ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ReportFormat.entries.size,
                        ),
                        selected = config.format == fmt,
                        onClick = { onConfigChange(config.copy(format = fmt)) },
                        modifier = Modifier.testTag("report_format_${fmt.name.lowercase()}"),
                    ) {
                        Text(fmt.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ReportSectionCheck("CPU & RAM Intelligence", config.includeCpuRam) {
                    onConfigChange(config.copy(includeCpuRam = it))
                }
                ReportSectionCheck("Battery & Thermal Health", config.includeBatteryThermal) {
                    onConfigChange(config.copy(includeBatteryThermal = it))
                }
                ReportSectionCheck("Network & Storage Telemetry", config.includeNetworkStorage) {
                    onConfigChange(config.copy(includeNetworkStorage = it))
                }
                ReportSectionCheck("Top Resource Consumers (${config.topAppLimit})", config.includeTopApps) {
                    onConfigChange(config.copy(includeTopApps = it))
                }
                ReportSectionCheck("Device Hardware Specifications", config.includeDeviceSpecs) {
                    onConfigChange(config.copy(includeDeviceSpecs = it))
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 210.dp),
            ) {
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = monoFont,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onSaveToFile,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_report_file_button"),
                ) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save File")
                }

                if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                    LiquidButton(
                        onClick = onShareReport,
                        backdrop = backdrop,
                        surfaceColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_report_confirm_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Share", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = onShareReport,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_report_confirm_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportSectionCheck(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.size(36.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}
