package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.glass.GlassQualityTier
import com.example.ui.glass.LocalGlassQualityTier
import com.example.ui.motion.LocalGyroTilt
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow

val LocalGlassAmbientBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Ambient backdrop powered by Kyant0/AndroidLiquidGlass (`com.kyant.backdrop`).
 * Respects GlassQualityTier and AppDesignMode:
 * - LIQUID_GLASS (API 33+): GPU backdrop registration + studio hairline grid + gyro accent light
 * - LIQUID_GLASS (API 31-32): GPU backdrop frosted blur without lens shader
 * - MINIMALIST / LEGACY / fallback: Solid clean background, zero shaders
 */
@Composable
fun GlassAmbientBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val designMode = LocalAppDesignMode.current
    val glassTier = LocalGlassQualityTier.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminanceApprox() < 0.5f

    if (designMode == AppDesignMode.LIQUID_GLASS && glassTier != GlassQualityTier.LEGACY_FLAT) {
        val ambientBackdrop = rememberLayerBackdrop()
        val gyroTilt = LocalGyroTilt.current
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(ambientBackdrop)
                    .background(colorScheme.background),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val shiftX = gyroTilt.normalizedX * size.width * 0.08f
                    val shiftY = gyroTilt.normalizedY * size.height * 0.06f

                    val accentOrb = colorScheme.primary
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentOrb.copy(alpha = if (isDark) 0.16f else 0.11f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.18f + shiftX, size.height * 0.16f + shiftY),
                            radius = size.minDimension * 0.72f,
                        ),
                        center = Offset(size.width * 0.18f + shiftX, size.height * 0.16f + shiftY),
                        radius = size.minDimension * 0.72f,
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                (if (isDark) Color.White else colorScheme.secondary).copy(
                                    alpha = if (isDark) 0.07f else 0.08f,
                                ),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.85f - shiftX, size.height * 0.78f - shiftY),
                            radius = size.minDimension * 0.65f,
                        ),
                        center = Offset(size.width * 0.85f - shiftX, size.height * 0.78f - shiftY),
                        radius = size.minDimension * 0.65f,
                    )

                    val lineStep = 56.dp.toPx()
                    val gridColor = (if (isDark) Color.White else Color.Black)
                        .copy(alpha = if (isDark) 0.032f else 0.035f)
                    var x = lineStep
                    while (x < size.width) {
                        drawLine(
                            color = gridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 0.75.dp.toPx(),
                        )
                        x += lineStep
                    }
                    var y = lineStep
                    while (y < size.height) {
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 0.75.dp.toPx(),
                        )
                        y += lineStep
                    }
                }
            }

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

@Composable
fun Modifier.liquidGlassFloatingSurface(
    backdrop: Backdrop?,
    shape: Shape,
    surfaceTint: Color,
    refractionHeightDp: Dp = 12.dp,
    refractionAmountDp: Dp = 22.dp,
    blurRadiusDp: Dp = 18.dp,
): Modifier {
    val tier = LocalGlassQualityTier.current
    val gyroTilt = LocalGyroTilt.current
    val blurMultiplier = LocalGlassBlurIntensity.current
    val opacityScale = LocalGlassSurfaceOpacity.current
    val adjustedTint = surfaceTint.copy(alpha = (surfaceTint.alpha * (opacityScale / 0.72f)).coerceIn(0.28f, 0.96f))

    if (backdrop == null || tier == GlassQualityTier.LEGACY_FLAT) {
        return this
            .clip(shape)
            .background(adjustedTint)
            .border(
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                shape,
            )
    }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur((blurRadiusDp * blurMultiplier).toPx())
            if (tier == GlassQualityTier.FULL_REFRACTION) {
                lens(
                    refractionHeight = refractionHeightDp.toPx(),
                    refractionAmount = refractionAmountDp.toPx(),
                    depthEffect = true,
                    chromaticAberration = true,
                )
            }
        },
        highlight = {
            Highlight.Default.copy(
                style = HighlightStyle.Default(angle = gyroTilt.highlightAngleDeg),
            )
        },
        shadow = { Shadow.Default },
        onDrawSurface = { drawRect(adjustedTint) },
    )
}

/**
 * Adaptive diagnostic container across the 3 distinct design experiences:
 * - LIQUID_GLASS: Translucent glass surface with specular gyro rim highlight or live refraction.
 * - MINIMALIST: Flat studio card with hairline 1.dp outline, generous clarity, zero blur/shadows.
 * - LEGACY: Classic v1.0 Material 3 card with legacy corner radius and zero shaders.
 */
@Composable
fun AdaptiveDiagnosticCard(
    modifier: Modifier = Modifier,
    accentTint: Color? = null,
    isHighlighted: Boolean = false,
    useLiveGlassBackdrop: Boolean = false,
    legacyShape: Shape = RoundedCornerShape(14.dp),
    maximalistRadius: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val designMode = LocalAppDesignMode.current
    val glassTier = LocalGlassQualityTier.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminanceApprox() < 0.5f
    val ambientBackdrop = LocalGlassAmbientBackdrop.current
    val gyroTilt = LocalGyroTilt.current
    val opacityPref = LocalGlassSurfaceOpacity.current
    val blurMultiplier = LocalGlassBlurIntensity.current

    when (designMode) {
        AppDesignMode.LIQUID_GLASS -> {
            val shape = RoundedCornerShape(maximalistRadius)
            val surfaceTint = when {
                isHighlighted -> colorScheme.primaryContainer.copy(alpha = (opacityPref * 0.85f).coerceIn(0.40f, 0.86f))
                accentTint != null -> accentTint.copy(alpha = if (isDark) 0.24f else 0.18f)
                isDark -> colorScheme.surfaceContainerLow.copy(alpha = opacityPref.coerceIn(0.45f, 0.92f))
                else -> Color.White.copy(alpha = (opacityPref + 0.12f).coerceIn(0.55f, 0.94f))
            }

            if (useLiveGlassBackdrop && ambientBackdrop != null && glassTier != GlassQualityTier.LEGACY_FLAT) {
                Box(
                    modifier = modifier
                        .fillMaxWidth()
                        .drawBackdrop(
                            backdrop = ambientBackdrop,
                            shape = { shape },
                            effects = {
                                vibrancy()
                                blur((16.dp * blurMultiplier).toPx())
                                if (glassTier == GlassQualityTier.FULL_REFRACTION) {
                                    lens(
                                        refractionHeight = 10.dp.toPx(),
                                        refractionAmount = 18.dp.toPx(),
                                        depthEffect = true,
                                    )
                                }
                            },
                            highlight = {
                                Highlight.Default.copy(
                                    style = HighlightStyle.Default(angle = gyroTilt.highlightAngleDeg),
                                )
                            },
                            shadow = { Shadow.Default },
                            onDrawSurface = { drawRect(surfaceTint) },
                        ),
                ) {
                    Column(content = content)
                }
            } else {
                val rimShift = (gyroTilt.normalizedX * 0.12f).coerceIn(-0.12f, 0.12f)
                val topRimAlpha = (if (isDark) 0.18f else 0.85f) + rimShift
                val bottomRimAlpha = (if (isDark) 0.06f else 0.35f) - rimShift
                val borderBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = topRimAlpha.coerceIn(0.04f, 0.9f)),
                        (if (isHighlighted) colorScheme.primary else colorScheme.outline)
                            .copy(alpha = bottomRimAlpha.coerceIn(0.04f, 0.5f)),
                    ),
                )
                Box(
                    modifier = modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(surfaceTint)
                        .border(BorderStroke(1.dp, borderBrush), shape),
                ) {
                    Column(content = content)
                }
            }
        }

        AppDesignMode.MINIMALIST -> {
            val shape = RoundedCornerShape(12.dp)
            val container = when {
                isHighlighted -> colorScheme.primaryContainer.copy(alpha = 0.32f)
                accentTint != null -> accentTint.copy(alpha = 0.22f)
                isDark -> colorScheme.surfaceContainerLow
                else -> colorScheme.surfaceContainerLowest
            }
            val borderColor = if (isHighlighted) {
                colorScheme.primary.copy(alpha = 0.65f)
            } else {
                colorScheme.outline.copy(alpha = if (isDark) 0.32f else 0.26f)
            }
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(container)
                    .border(BorderStroke(1.dp, borderColor), shape),
            ) {
                Column(content = content)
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
