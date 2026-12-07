package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppDesignMode
import com.example.ui.components.AppAnalysisLogo
import com.example.ui.glass.GlasmioMotionBottomSheet
import com.example.ui.glass.LocalGlassQualityTier
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalTelemetryMonoFont
import java.util.Locale

@Composable
fun AboutSheet(
    appFootprintMb: Float,
    usedRamFraction: Float,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val designMode = LocalAppDesignMode.current
    val reduceMotion = LocalReduceMotion.current
    val glassTier = LocalGlassQualityTier.current
    val diagColors = LocalDiagnosticColors.current
    val monoFont = LocalTelemetryMonoFont.current

    GlasmioMotionBottomSheet(
        onDismissRequest = onDismiss,
        designMode = designMode,
        reduceMotion = reduceMotion,
        modifier = Modifier.testTag("about_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppAnalysisLogo(
                        size = 44.dp,
                        ramLoadFraction = usedRamFraction,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Real-Time Diagnostics · Android 10–17",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_about_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Runtime Rendering & Memory Profile",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Active Experience", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(designMode.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Hardware Tier", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (designMode == AppDesignMode.LIQUID_GLASS) glassTier.label else "Standard Vector Pipeline",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Measured Process PSS", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = String.format(Locale.US, "%.1f MB", appFootprintMb),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = monoFont,
                            fontWeight = FontWeight.Bold,
                            color = diagColors.ram,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Legacy mode disables shaders and blur to target < 30 MB footprint. Liquid Glass & M3 Expressive modes allocate GPU backdrop layers for lens refraction and morphing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider()

            Text(
                text = "Open-Source Credits & Licenses",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            CreditCard(
                title = "Kyant0 / AndroidLiquidGlass",
                license = "Apache License 2.0",
                details = "Backdrop refraction engine (`io.github.kyant0:backdrop`, `io.github.kyant0:shapes`), LiquidButton, LiquidToggle, LiquidSlider, LiquidBottomTabs, InteractiveHighlight, and UISensor smoothing.",
            )

            CreditCard(
                title = "NEORUAA / Glasmio",
                license = "Apache License 2.0",
                details = "Critically damped motion curves ported cleanly to Kotlin (`GlasmioAlertMotion`, `GlasmioSheetMotion`, rubber-banding projection, and navigation/dropdown spring specs).",
            )

            CreditCard(
                title = "Google Fonts · Plus Jakarta Sans & JetBrains Mono",
                license = "SIL Open Font License 1.1",
                details = "Offline bundled geometric display typography and tabular diagnostic monospaced telemetry readouts.",
            )
        }
    }
}

@Composable
private fun CreditCard(
    title: String,
    license: String,
    details: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = license,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
