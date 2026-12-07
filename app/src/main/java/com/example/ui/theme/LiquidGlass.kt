package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppDesignMode
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

val LocalGlassAmbientBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Dual-architecture backdrop powered by Kyant0/AndroidLiquidGlass (`com.kyant.backdrop`)
 * combined with Glasmio-inspired adaptive luminance surface finishing.
 *
 * - MAXIMALIST: Paints a rich M3 Expressive Violet / Indigo luminous backdrop registered via
 *   `Modifier.layerBackdrop(ambientBackdrop)` so cards perform real-time GPU refraction (`lens`),
 *   Gaussian blur (`blur`), color vibrancy (`vibrancy`), and SDF specular edge highlights.
 * - MINIMALIST: Pure flat high-clarity neutral surface with zero decorative orbs or gradients.
 * - LEGACY: Preserved original v1.0.3 solid background.
 */
@Composable
fun GlassAmbientBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val designMode = LocalAppDesignMode.current
    val diagColors = LocalDiagnosticColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminanceApprox() < 0.5f

    if (designMode == AppDesignMode.MAXIMALIST) {
        val ambientBackdrop = rememberLayerBackdrop()
        Box(modifier = modifier.fillMaxSize()) {
            // Layer 1: Rich Expressive Violet / Liquid Glass Backdrop Source
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(ambientBackdrop)
                    .background(
                        Brush.verticalGradient(
                            colors = if (isDark) {
                                listOf(
                                    Color(0xFF0E081D),
                                    colorScheme.background,
                                    Color(0xFF130B29),
                                )
                            } else {
                                listOf(
                                    Color(0xFFF6EEFF),
                                    colorScheme.background,
                                    Color(0xFFEEE6FF),
                                )
                            },
                        ),
                    ),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val primaryOrb = colorScheme.primary
                    val secondaryOrb = colorScheme.tertiary
                    val ramOrb = diagColors.ram

                    // Top-left Expressive Violet glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryOrb.copy(alpha = if (isDark) 0.42f else 0.28f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.16f, size.height * 0.14f),
                            radius = size.minDimension * 0.78f,
                        ),
                        center = Offset(size.width * 0.16f, size.height * 0.14f),
                        radius = size.minDimension * 0.78f,
                    )

                    // Mid-right vibrant Magenta/Violet orb for chromatic glass edge refraction
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondaryOrb.copy(alpha = if (isDark) 0.28f else 0.20f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.44f),
                            radius = size.minDimension * 0.68f,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.44f),
                        radius = size.minDimension * 0.68f,
                    )

                    // Bottom-left Electric Blue RAM accent orb
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ramOrb.copy(alpha = if (isDark) 0.26f else 0.18f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.24f, size.height * 0.84f),
                            radius = size.minDimension * 0.70f,
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.84f),
                        radius = size.minDimension * 0.70f,
                    )

                    // Subtle geometric telemetry lines so lens refraction noticeably bends structure at glass rims
                    val lineStep = 48.dp.toPx()
                    val gridColor = (if (isDark) Color.White else primaryOrb).copy(alpha = if (isDark) 0.045f else 0.055f)
                    var x = lineStep
                    while (x < size.width) {
                        drawLine(
                            color = gridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                        x += lineStep
                    }
                    var y = lineStep
                    while (y < size.height) {
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                        y += lineStep
                    }
                }
            }

            // Layer 2: Foreground Interactive UI sampling ambientBackdrop
            CompositionLocalProvider(LocalGlassAmbientBackdrop provides ambientBackdrop) {
                Box(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
    } else {
        CompositionLocalProvider(LocalGlassAmbientBackdrop provides null) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(colorScheme.background),
            ) {
                content()
            }
        }
    }
}

/**
 * Floating Liquid Glass bar modifier (used for TopAppBar, Floating Pill Bottom Navigation,
 * and Floating Batch Action Dock in Maximalist mode). Samples the scrolling content backdrop underneath
 * using Kyant0/AndroidLiquidGlass real-time lens refraction + blur + vibrancy + highlight.
 */
@Composable
fun Modifier.liquidGlassFloatingSurface(
    backdrop: Backdrop?,
    shape: Shape,
    surfaceTint: Color,
    refractionHeightDp: Dp = 14.dp,
    refractionAmountDp: Dp = 28.dp,
    blurRadiusDp: Dp = 22.dp,
): Modifier {
    if (backdrop == null) {
        return this
            .clip(shape)
            .background(surfaceTint)
    }
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadiusDp.toPx())
            lens(
                refractionHeight = refractionHeightDp.toPx(),
                refractionAmount = refractionAmountDp.toPx(),
                depthEffect = true,
                chromaticAberration = true,
            )
        },
        highlight = { Highlight.Default },
        shadow = { Shadow.Default },
        onDrawSurface = { drawRect(surfaceTint) },
    )
}

/**
 * Adaptive diagnostic container across the 3 experiences:
 * - MAXIMALIST: True Liquid Glass powered by `Kyant0/AndroidLiquidGlass` (`drawBackdrop`, `lens`,
 *   `blur`, `vibrancy`, `Highlight.Default`, `Shadow.Default`) + Glasmio-inspired adaptive luminance surface tint.
 * - MINIMALIST: True minimalist — flat zero-box, zero-shadow layout separated by crisp hairline dividers.
 * - LEGACY: Preserved original v1.0.3 M3 filled card.
 */
@Composable
fun AdaptiveDiagnosticCard(
    modifier: Modifier = Modifier,
    accentTint: Color? = null,
    isHighlighted: Boolean = false,
    legacyShape: Shape = RoundedCornerShape(16.dp),
    maximalistRadius: Dp = 24.dp,
    showMinimalistDivider: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val designMode = LocalAppDesignMode.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminanceApprox() < 0.5f
    val ambientBackdrop = LocalGlassAmbientBackdrop.current

    when (designMode) {
        AppDesignMode.MAXIMALIST -> {
            val shape = RoundedCornerShape(maximalistRadius)
            val surfaceTint = when {
                isHighlighted -> colorScheme.primaryContainer.copy(alpha = if (isDark) 0.52f else 0.58f)
                accentTint != null -> accentTint.copy(alpha = if (isDark) 0.24f else 0.18f)
                isDark -> colorScheme.surfaceContainerLow.copy(alpha = 0.54f)
                else -> Color.White.copy(alpha = 0.66f)
            }

            val glassModifier = if (ambientBackdrop != null) {
                Modifier.drawBackdrop(
                    backdrop = ambientBackdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(18.dp.toPx())
                        lens(
                            refractionHeight = 12.dp.toPx(),
                            refractionAmount = 22.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = true,
                        )
                    },
                    highlight = { Highlight.Default },
                    shadow = { Shadow.Default },
                    onDrawSurface = { drawRect(surfaceTint) },
                )
            } else {
                Modifier
                    .clip(shape)
                    .background(surfaceTint)
            }

            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .then(glassModifier),
            ) {
                Column(content = content)
            }
        }

        AppDesignMode.MINIMALIST -> {
            val rowBg = when {
                isHighlighted -> colorScheme.primaryContainer.copy(alpha = 0.22f)
                accentTint != null -> accentTint.copy(alpha = 0.08f)
                else -> Color.Transparent
            }
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(rowBg),
            ) {
                Column(content = content)
                if (showMinimalistDivider) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = colorScheme.outline.copy(alpha = 0.65f),
                    )
                }
            }
        }

        AppDesignMode.LEGACY -> {
            val container = when {
                isHighlighted -> colorScheme.primaryContainer.copy(alpha = 0.45f)
                accentTint != null -> accentTint
                else -> colorScheme.surfaceContainerLow
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = container),
                shape = legacyShape,
                modifier = modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

private fun Color.luminanceApprox(): Float {
    return 0.2126f * red + 0.7152f * green + 0.0722f * blue
}
