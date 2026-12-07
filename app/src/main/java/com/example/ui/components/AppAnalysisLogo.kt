package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.motion.GyroTiltState
import com.example.ui.motion.LocalGyroTilt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original 3D Clay-like Geometric "App Analysis Lens Dial" vector logo rendered purely on Canvas.
 * Features matte black clay bevels, soft contact shadow, gyro-driven specular reflection,
 * signal red core orb, and a live dial needle tracking real RAM usage load.
 */
@Composable
fun AppAnalysisLogo(
    ramLoadFraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    accentColor: Color = Color(0xFFFF3B30),
    enableGyro3D: Boolean = true,
    needleOverrideFraction: Float? = null,
    morphScale: Float = 1f,
) {
    val gyroTilt: GyroTiltState = LocalGyroTilt.current
    val targetFraction = (needleOverrideFraction ?: ramLoadFraction).coerceIn(0f, 1f)

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "logo_ram_needle",
    )

    val tiltX = if (enableGyro3D) gyroTilt.tiltXDeg else 0f
    val tiltY = if (enableGyro3D) gyroTilt.tiltYDeg else 0f
    val needlePath = remember { Path() }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "App Analysis live gauge lens logo" }
            .graphicsLayer {
                scaleX = morphScale
                scaleY = morphScale
                if (enableGyro3D) {
                    rotationX = tiltX * 1.1f
                    rotationY = tiltY * 1.1f
                    cameraDistance = 12f * density
                }
            },
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.48f
        val cy = h * 0.48f
        val bodySize = minOf(w, h) * 0.74f
        val bodyLeft = cx - bodySize * 0.5f
        val bodyTop = cy - bodySize * 0.5f
        val corner = bodySize * 0.36f

        val shadowShiftX = -tiltY * w * 0.008f
        val shadowShiftY = tiltX * h * 0.008f + h * 0.055f

        // 1. Soft contact shadow beneath 3D clay chassis
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.22f),
            topLeft = Offset(bodyLeft + shadowShiftX, bodyTop + shadowShiftY),
            size = Size(bodySize, bodySize),
            cornerRadius = CornerRadius(corner, corner),
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.12f),
            topLeft = Offset(bodyLeft + shadowShiftX - w * 0.02f, bodyTop + shadowShiftY + h * 0.015f),
            size = Size(bodySize * 1.04f, bodySize * 1.04f),
            cornerRadius = CornerRadius(corner * 1.05f, corner * 1.05f),
        )

        // 2. Analysis lens angled handle prism at bottom-right
        rotate(degrees = 45f, pivot = Offset(cx, cy)) {
            val handleWidth = bodySize * 0.22f
            val handleLength = bodySize * 0.42f
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF28282E), Color(0xFF0A0A0D)),
                    start = Offset(cx + bodySize * 0.26f, cy - handleWidth * 0.5f),
                    end = Offset(cx + bodySize * 0.26f + handleLength, cy + handleWidth * 0.5f),
                ),
                topLeft = Offset(cx + bodySize * 0.28f, cy - handleWidth * 0.5f),
                size = Size(handleLength, handleWidth),
                cornerRadius = CornerRadius(handleWidth * 0.5f, handleWidth * 0.5f),
            )
        }

        // 3. Matte black clay squircle chassis with directional lighting shifted by gyro
        val highlightBiasX = (0.2f + tiltY * 0.02f).coerceIn(0f, 0.45f)
        val highlightBiasY = (0.15f - tiltX * 0.02f).coerceIn(0f, 0.45f)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF2B2B32), Color(0xFF141418), Color(0xFF09090B)),
                start = Offset(bodyLeft + bodySize * highlightBiasX, bodyTop + bodySize * highlightBiasY),
                end = Offset(bodyLeft + bodySize, bodyTop + bodySize),
            ),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodySize, bodySize),
            cornerRadius = CornerRadius(corner, corner),
        )

        // 4. Subtle upper-left clay rim specular sheen
        drawRoundRect(
            color = Color.White.copy(alpha = 0.20f),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodySize, bodySize),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = (w * 0.025f).coerceAtLeast(1f)),
        )

        // 5. Recessed obsidian dial chamber
        val dialRadius = bodySize * 0.34f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF17171C), Color(0xFF060608)),
                center = Offset(cx - dialRadius * 0.15f, cy - dialRadius * 0.15f),
                radius = dialRadius * 1.15f,
            ),
            radius = dialRadius,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = dialRadius,
            center = Offset(cx, cy),
            style = Stroke(width = (w * 0.018f).coerceAtLeast(0.8f)),
        )

        // 6. Calibrated dial tick marks (-125 deg to +125 deg)
        val tickInner = dialRadius * 0.68f
        val tickOuter = dialRadius * 0.86f
        val tickStroke = (w * 0.026f).coerceAtLeast(1f)
        for (i in 0..6) {
            val angleDeg = -215f + i * (250f / 6f)
            val rad = angleDeg * (PI / 180.0).toFloat()
            val sx = cx + cos(rad) * tickInner
            val sy = cy + sin(rad) * tickInner
            val ex = cx + cos(rad) * tickOuter
            val ey = cy + sin(rad) * tickOuter
            drawLine(
                color = if (i >= 5) accentColor.copy(alpha = 0.9f) else Color(0xFFEAEAEF).copy(alpha = 0.85f),
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = tickStroke,
                cap = StrokeCap.Round,
            )
        }

        // 7. Moving glass specular glint driven by gyro highlightAngleDeg
        val reflRad = gyroTilt.highlightAngleDeg * (PI / 180.0).toFloat()
        drawArc(
            color = Color.White.copy(alpha = 0.24f),
            startAngle = (reflRad * 180f / PI.toFloat()) - 140f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = Offset(cx - dialRadius * 0.78f, cy - dialRadius * 0.78f),
            size = Size(dialRadius * 1.56f, dialRadius * 1.56f),
            style = Stroke(width = (w * 0.032f).coerceAtLeast(1f), cap = StrokeCap.Round),
        )

        // 8. Signal Red glowing orb + live RAM needle
        drawCircle(
            color = accentColor.copy(alpha = 0.26f),
            radius = dialRadius * 0.44f,
            center = Offset(cx, cy),
        )

        // Map 0..1 RAM fraction -> -125° .. +125° (where 0° is straight up)
        val needleAngleDeg = -125f + animatedFraction * 250f
        rotate(degrees = needleAngleDeg, pivot = Offset(cx, cy)) {
            val needleLen = dialRadius * 0.78f
            val baseHalf = (w * 0.036f).coerceAtLeast(1.2f)
            needlePath.reset()
            needlePath.moveTo(cx - baseHalf, cy)
            needlePath.lineTo(cx, cy - needleLen)
            needlePath.lineTo(cx + baseHalf, cy)
            needlePath.close()
            drawPath(
                path = needlePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFF6D63), accentColor),
                    startY = cy - needleLen,
                    endY = cy,
                ),
            )
        }

        // Central signal red clay orb + tiny specular dot
        val hubRadius = dialRadius * 0.23f
        drawCircle(
            color = accentColor,
            radius = hubRadius,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.45f),
            radius = hubRadius * 0.32f,
            center = Offset(cx - hubRadius * 0.28f, cy - hubRadius * 0.28f),
        )
    }
}
