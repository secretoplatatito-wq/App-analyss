package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.model.SystemTelemetry
import com.example.ui.motion.LocalGyroTilt
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.LocalTelemetryMonoFont
import com.example.ui.theme.SignalRedAccentDark
import com.example.util.Formatters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class DriftGlyph(
    val startAngleRad: Float,
    val startRadiusFraction: Float,
    val radiusDp: Float,
    val staggerDelay: Float,
    val colorRole: Int, // 0 = Signal Red, 1 = OffWhite, 2 = RAM Blue, 3 = Cache Yellow
    val isRing: Boolean,
)

private val IntroEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val IntroEaseInOut = CubicBezierEasing(0.42f, 0f, 0.2f, 1f)

/**
 * Procedural 4.5s launch motion graphic (pure Canvas + graphicsLayer, zero video/Lottie,
 * zero per-frame allocations). Choreographed into 4 phases implementing the 12 UI Motion principles:
 * - 0.0–0.8s: Staggered data glyphs drift inward with depth scale & obscuration fade
 * - 0.8–2.0s: Converge & morph into 3D clay logo; 4 pastel-glass telemetry cards orbit with parallax
 * - 2.0–3.4s: Cards snap into dashboard gauges & count up; logo docks toward top-left bar
 * - 3.4–4.5s: Wordmark reveals via horizontal mask wipe and dissolves cleanly into live dashboard
 */
@Composable
fun IntroMotionOverlay(
    telemetry: SystemTelemetry,
    reduceMotion: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val diagColors = LocalDiagnosticColors.current
    val monoFont = LocalTelemetryMonoFont.current
    val gyroTilt = LocalGyroTilt.current
    val density = LocalDensity.current

    val timeline = remember { Animatable(0f) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            timeline.animateTo(1f, tween(durationMillis = 360, easing = IntroEaseOut))
        } else {
            timeline.animateTo(1f, tween(durationMillis = 4500, easing = LinearEasing))
        }
        onFinished()
    }

    // Pre-allocated glyph descriptors (zero allocations during draw)
    val glyphs = remember {
        List(18) { index ->
            val angle = (index / 18f) * (2f * PI.toFloat()) + (index % 3) * 0.17f
            DriftGlyph(
                startAngleRad = angle,
                startRadiusFraction = 0.58f + (index % 4) * 0.14f,
                radiusDp = 3f + (index % 4) * 1.5f,
                staggerDelay = (index % 6) * 0.018f,
                colorRole = index % 4,
                isRing = index % 3 == 0,
            )
        }
    }

    val totalSeconds = timeline.value * 4.5f

    // Phase normalized curves
    val p1Converge = ((totalSeconds) / 1.15f).coerceIn(0f, 1f)
    val p1Eased = IntroEaseOut.transform(p1Converge)

    val p2LogoAppear = ((totalSeconds - 0.65f) / 0.65f).coerceIn(0f, 1f)
    val p2OrbitFade = ((totalSeconds - 0.90f) / 0.55f).coerceIn(0f, 1f)

    val p3Snap = IntroEaseInOut.transform(((totalSeconds - 2.0f) / 1.25f).coerceIn(0f, 1f))
    val p3Count = IntroEaseOut.transform(((totalSeconds - 2.15f) / 1.15f).coerceIn(0f, 1f))

    val p4Mask = IntroEaseOut.transform(((totalSeconds - 3.35f) / 0.75f).coerceIn(0f, 1f))
    val p4ExitFade = ((totalSeconds - 4.05f) / 0.45f).coerceIn(0f, 1f)

    val overallAlpha = (1f - p4ExitFade).coerceIn(0f, 1f)

    val cardSpecs = remember {
        listOf("RAM", "BATTERY", "THERMAL", "NETWORK")
    }

    val glyphColors = remember(diagColors) {
        listOf(
            SignalRedAccentDark,
            Color(0xFFF2F2F4),
            diagColors.ram,
            diagColors.cache,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .alpha(overallAlpha)
            .background(Color(0xFF0B0B0C))
            .clickable(enabled = false) {}
            .testTag("intro_motion_overlay"),
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val center = Offset(widthPx * 0.5f, heightPx * 0.43f)
        val topLeftDockTarget = Offset(
            with(density) { 40.dp.toPx() },
            with(density) { 52.dp.toPx() },
        )

        // Background ambient depth + Phase 1/2 converging data glyphs
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension

            // Soft central radial aura synced with logo emergence
            val auraAlpha = (0.08f + 0.16f * p2LogoAppear) * (1f - 0.3f * p3Snap)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SignalRedAccentDark.copy(alpha = auraAlpha),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = minDim * (0.42f + 0.12f * p2LogoAppear),
                ),
                center = center,
                radius = minDim * 0.55f,
            )

            // Phase 1 -> Phase 2 staggered inward data glyphs
            val glyphFadeOut = 1f - ((totalSeconds - 1.25f) / 0.45f).coerceIn(0f, 1f)
            if (glyphFadeOut > 0.01f) {
                for (i in glyphs.indices) {
                    val g = glyphs[i]
                    val localProgress = IntroEaseOut.transform(
                        ((p1Eased - g.staggerDelay) / (1f - g.staggerDelay)).coerceIn(0f, 1f),
                    )
                    val curRadius = minDim * g.startRadiusFraction * (1f - localProgress)
                    val swirlAngle = g.startAngleRad + localProgress * 1.15f
                    val gx = center.x + cos(swirlAngle) * curRadius + gyroTilt.normalizedX * 16f
                    val gy = center.y + sin(swirlAngle) * curRadius + gyroTilt.normalizedY * 16f
                    val color = glyphColors[g.colorRole].copy(
                        alpha = (0.25f + 0.65f * (1f - localProgress * 0.35f)) * glyphFadeOut,
                    )
                    val rPx = g.radiusDp.dp.toPx() * (1f + 0.4f * (1f - localProgress))
                    if (g.isRing) {
                        drawCircle(
                            color = color,
                            radius = rPx * 1.3f,
                            center = Offset(gx, gy),
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    } else {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(gx - rPx, gy - rPx),
                            size = Size(rPx * 2f, rPx * 2f),
                            cornerRadius = CornerRadius(rPx * 0.45f, rPx * 0.45f),
                        )
                    }
                }
            }
        }

        // Phase 2 Orbit -> Phase 3 Dashboard Snap: 4 glass telemetry cards
        val cardVisibleAlpha = p2OrbitFade * (1f - p4ExitFade)
        if (cardVisibleAlpha > 0.01f) {
            val orbitAngleOffset = ((totalSeconds - 0.8f) * 1.1f).coerceAtLeast(0f) * (1f - p3Snap)
            val cardWidth = 148.dp
            val cardWidthPx = with(density) { cardWidth.toPx() }
            val cardHeightPx = with(density) { 80.dp.toPx() }

            val gridSpacingX = minOf(widthPx * 0.24f, with(density) { 96.dp.toPx() })
            val gridBaseY = center.y + with(density) { 126.dp.toPx() }
            val gridOffsets = remember(gridSpacingX, gridBaseY, widthPx) {
                listOf(
                    Offset(widthPx * 0.5f - gridSpacingX - cardWidthPx * 0.5f, gridBaseY),
                    Offset(widthPx * 0.5f + gridSpacingX - cardWidthPx * 0.5f, gridBaseY),
                    Offset(widthPx * 0.5f - gridSpacingX - cardWidthPx * 0.5f, gridBaseY + cardHeightPx + 24f),
                    Offset(widthPx * 0.5f + gridSpacingX - cardWidthPx * 0.5f, gridBaseY + cardHeightPx + 24f),
                )
            }

            val orbitRadius = with(density) { 126.dp.toPx() }
            for (idx in 0 until 4) {
                val baseTheta = (idx * (PI.toFloat() / 2f)) + 0.52f + orbitAngleOffset
                val orbitX = center.x + cos(baseTheta) * orbitRadius - cardWidthPx * 0.5f +
                    gyroTilt.normalizedX * (10f + idx * 3f)
                val orbitY = center.y + sin(baseTheta) * (orbitRadius * 0.72f) - cardHeightPx * 0.5f +
                    gyroTilt.normalizedY * (10f + idx * 3f)

                val target = gridOffsets[idx]
                val curX = lerp(orbitX, target.x, p3Snap)
                val curY = lerp(orbitY, target.y, p3Snap)
                val curScale = lerp(0.84f, 1.0f, p3Snap) * IntroEaseOut.transform(p2OrbitFade)

                val accent = when (idx) {
                    0 -> diagColors.ram
                    1 -> diagColors.healthy
                    2 -> diagColors.cache
                    else -> diagColors.internet
                }
                val valueLabel = when (idx) {
                    0 -> "${(telemetry.usedRamPercent * p3Count).roundToInt()}%"
                    1 -> "${(telemetry.batteryHealth.levelPercent * p3Count).roundToInt()}%"
                    2 -> {
                        val t = (telemetry.cpuTempCelsius ?: telemetry.batteryHealth.temperatureCelsius).coerceAtLeast(32f)
                        Formatters.formatTemperature(t * p3Count.coerceAtLeast(0.15f), false)
                    }
                    else -> "${(telemetry.currentFps * p3Count).roundToInt()} FPS"
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF18181C).copy(alpha = 0.82f),
                    border = BorderStroke(
                        1.dp,
                        Color.White.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .width(cardWidth)
                        .graphicsLayer {
                            translationX = curX
                            translationY = curY
                            scaleX = curScale
                            scaleY = curScale
                            alpha = cardVisibleAlpha
                            rotationX = gyroTilt.tiltXDeg * 0.65f
                            rotationY = gyroTilt.tiltYDeg * 0.65f
                            cameraDistance = 12f * density.density
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Text(
                                text = cardSpecs[idx],
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA0A1A8),
                            )
                        }
                        Text(
                            text = valueLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = monoFont,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF2F2F4),
                        )
                    }
                }
            }
        }

        // Phase 2 Logo Emergence -> Phase 3 Dolly-to-Header
        val logoScaleAppear = IntroEaseOut.transform(p2LogoAppear)
        if (logoScaleAppear > 0.01f) {
            val baseLogoSize = 112.dp
            val baseLogoPx = with(density) { baseLogoSize.toPx() }
            val startOriginX = center.x - baseLogoPx * 0.5f
            val startOriginY = center.y - baseLogoPx * 0.5f
            val endOriginX = topLeftDockTarget.x - baseLogoPx * 0.5f
            val endOriginY = topLeftDockTarget.y - baseLogoPx * 0.5f
            val curLogoScale = logoScaleAppear * lerp(1.0f, 0.34f, p3Snap)

            AppAnalysisLogo(
                size = baseLogoSize,
                ramLoadFraction = (telemetry.usedRamPercent / 100f) * p3Count,
                modifier = Modifier.graphicsLayer {
                    translationX = lerp(startOriginX, endOriginX, p3Snap)
                    translationY = lerp(startOriginY, endOriginY, p3Snap)
                    scaleX = curLogoScale
                    scaleY = curLogoScale
                    alpha = p2LogoAppear.coerceIn(0f, 1f)
                    rotationX = gyroTilt.tiltXDeg * (1f - p3Snap * 0.5f)
                    rotationY = gyroTilt.tiltYDeg * (1f - p3Snap * 0.5f)
                    cameraDistance = 12f * density.density
                },
            )
        }

        // Phase 4: Wordmark horizontal mask wipe reveal
        if (p4Mask > 0.01f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 124.dp)
                    .fillMaxWidth()
                    .drawWithContent {
                        clipRect(right = size.width * p4Mask) {
                            this@drawWithContent.drawContent()
                        }
                    },
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF2F2F4),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "REAL-TIME KERNEL & RESOURCE MONITOR",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = monoFont,
                    color = SignalRedAccentDark,
                )
            }
        }

        // Skip Intro Pill Button (always interactive)
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xFF1D1D22).copy(alpha = 0.85f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, end = 16.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onFinished)
                .testTag("skip_intro_button"),
        ) {
            Text(
                text = "Skip Intro",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFF2F2F4),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}
