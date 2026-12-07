package com.example.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.model.AppDesignMode
import com.example.model.MotionProfile

@Immutable
data class MotionConfig(
    val profile: MotionProfile = MotionProfile.EXPRESSIVE,
    val intensity: Float = 1.0f,
    val reduceMotion: Boolean = false,
    val designMode: AppDesignMode = AppDesignMode.LIQUID_GLASS,
) {
    val isMotionDisabled: Boolean
        get() = reduceMotion || designMode == AppDesignMode.LEGACY
}

val LocalMotionConfig = staticCompositionLocalOf { MotionConfig() }

object AppMotionSystem {
    val StandardDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val StandardEmphasized = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun cardSpring(config: MotionConfig): FiniteAnimationSpec<Float> {
        if (config.isMotionDisabled) return tween(0)
        val scale = config.intensity.coerceIn(0.4f, 1.4f)
        return when (config.profile) {
            MotionProfile.EXPRESSIVE -> spring(
                dampingRatio = (0.76f / scale).coerceIn(0.60f, 0.92f),
                stiffness = (Spring.StiffnessMediumLow * scale).coerceIn(180f, 650f),
            )
            MotionProfile.CUSTOM_LIQUID_GLASS -> spring(
                dampingRatio = 0.84f,
                stiffness = (360f * scale).coerceIn(200f, 700f),
            )
            MotionProfile.STANDARD -> tween(
                durationMillis = (220f / scale).toInt().coerceIn(120, 320),
                easing = StandardDecelerate,
            )
        }
    }

    fun gaugeSpring(config: MotionConfig): FiniteAnimationSpec<Float> {
        if (config.isMotionDisabled) return tween(90)
        val scale = config.intensity.coerceIn(0.4f, 1.4f)
        return when (config.profile) {
            MotionProfile.EXPRESSIVE -> spring(
                dampingRatio = 0.78f,
                stiffness = (320f * scale).coerceIn(180f, 600f),
            )
            MotionProfile.CUSTOM_LIQUID_GLASS -> spring(
                dampingRatio = 0.88f,
                stiffness = (280f * scale).coerceIn(160f, 520f),
            )
            MotionProfile.STANDARD -> tween(
                durationMillis = (260f / scale).toInt().coerceIn(140, 360),
                easing = StandardEmphasized,
            )
        }
    }

    fun tabTransitionDurationMs(config: MotionConfig): Int {
        if (config.isMotionDisabled) return 0
        val scale = config.intensity.coerceIn(0.4f, 1.4f)
        return when (config.profile) {
            MotionProfile.EXPRESSIVE -> (220f / scale).toInt().coerceIn(120, 320)
            MotionProfile.CUSTOM_LIQUID_GLASS -> (260f / scale).toInt().coerceIn(140, 380)
            MotionProfile.STANDARD -> (170f / scale).toInt().coerceIn(100, 240)
        }
    }
}
