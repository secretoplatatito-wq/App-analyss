package com.example.ui.glass

/*
 * Copyright 2025 NEORUAA / Glasmio Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Ported pure-Kotlin spring and motion timing specifications from NEORUAA/Glasmio:
 * - docs/alert-motion.md & IosAlertMotion.kt
 * - docs/ios-sheet-motion.md & IosSheetMotion.kt
 * - docs/ios-navigation-motion.md
 * - docs/dropdown-motion.md
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FloatAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Critically damped alert presentation/dismissal timing curve (404 ms settling interval).
 * Presentation scales from 1.2f -> 1.0f with alpha 0f -> 1f; dismissal keeps identity scale and fades.
 */
object GlasmioAlertMotion {
    const val InitialScale = 1.2f
    const val DurationMillis = 404
    private const val AngularFrequency = 22.854984466344746

    val Timing = Easing { fraction ->
        when {
            fraction <= 0f -> 0f
            fraction >= 1f -> 1f
            else -> {
                val position = AngularFrequency * (DurationMillis / 1000.0) * fraction
                (1.0 - (1.0 + position) * exp(-position)).toFloat()
            }
        }
    }

    suspend fun animate(
        visible: Boolean,
        scale: Animatable<Float, AnimationVector1D>,
        opacity: Animatable<Float, AnimationVector1D>,
        dimming: Animatable<Float, AnimationVector1D>,
        reduceMotion: Boolean = false,
    ) = coroutineScope {
        val duration = if (reduceMotion) 120 else DurationMillis
        val timing = tween<Float>(duration, easing = Timing)
        if (visible) {
            if (reduceMotion) {
                scale.snapTo(1f)
            } else {
                launch { scale.animateTo(1f, timing) }
            }
        }
        launch { opacity.animateTo(if (visible) 1f else 0f, timing) }
        launch { dimming.animateTo(if (visible) 1f else 0f, timing) }
    }
}

/**
 * Sheet motion physics from Glasmio docs/ios-sheet-motion.md & IosSheetMotion.kt.
 * Uses response 0.3441442326s, damping 1.0 (normal) / 0.8 (high speed >= 1000 px/s),
 * rubber-band coefficient 0.55, and 500 ms critically damped presentation controller.
 */
object GlasmioSheetMotion {
    const val ResponseSeconds = 0.3441442326
    const val DampingRatio = 1f
    const val HighSpeedDampingRatio = 0.8f
    const val DecelerationRate = 0.99
    const val MinimumProjectionSpeed = 250f
    const val HighSpeedThreshold = 1000f
    const val RubberBandCoefficient = 0.55f
    const val SettlingEpsilon = 0.001

    val angularFrequency: Double = 2.0 * PI / ResponseSeconds
    val stiffness: Float = (angularFrequency * angularFrequency).toFloat()

    private val normalSpring = GlasmioSheetSettlingMotion(highSpeed = false)
    private val highSpeedSpring = GlasmioSheetSettlingMotion(highSpeed = true)

    fun springSpec(highSpeed: Boolean = false): FloatAnimationSpec =
        if (highSpeed) highSpeedSpring else normalSpring

    fun presentationSpringSpec(): FloatAnimationSpec = GlasmioSheetPresentationMotion

    fun effectiveVelocity(velocity: Float, density: Float): Float =
        if (abs(velocity) < MinimumProjectionSpeed * density) 0f else velocity

    fun projectedOffset(offset: Float, velocity: Float, density: Float = 1f): Float =
        (offset.toDouble() + effectiveVelocity(velocity, density) *
            DecelerationRate / (1.0 - DecelerationRate) / 1000.0).toFloat()

    fun rubberBand(excess: Float, extent: Float): Float = when {
        excess == 0f || extent <= 0f -> 0f
        else -> sign(excess) * extent *
            (1f - 1f / (abs(excess) / extent * RubberBandCoefficient + 1f))
    }
}

private class GlasmioSheetSettlingMotion(private val highSpeed: Boolean) : FloatAnimationSpec {
    private val ratio = if (highSpeed) 0.8 else 1.0
    private val omega = GlasmioSheetMotion.angularFrequency
    private val attenuation = ratio * omega
    private val dampedFrequency = if (highSpeed) omega * sqrt(1.0 - ratio * ratio) else 0.0

    override fun getValueFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float {
        if (playTimeNanos <= 0L) return initialValue
        if (playTimeNanos >= getDurationNanos(initialValue, targetValue, initialVelocity)) return targetValue
        val time = playTimeNanos / 1_000_000_000.0
        val displacement = initialValue.toDouble() - targetValue
        val remainder = if (highSpeed) {
            val coefficient = (initialVelocity + attenuation * displacement) / dampedFrequency
            (displacement * cos(dampedFrequency * time) + coefficient * sin(dampedFrequency * time)) * exp(-attenuation * time)
        } else {
            (displacement + (initialVelocity + omega * displacement) * time) * exp(-omega * time)
        }
        return (targetValue + remainder).toFloat()
    }

    override fun getVelocityFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float {
        if (playTimeNanos <= 0L) return initialVelocity
        if (playTimeNanos >= getDurationNanos(initialValue, targetValue, initialVelocity)) return 0f
        val time = playTimeNanos / 1_000_000_000.0
        val displacement = initialValue.toDouble() - targetValue
        return if (highSpeed) {
            val coefficient = (initialVelocity + attenuation * displacement) / dampedFrequency
            val cosine = cos(dampedFrequency * time)
            val sine = sin(dampedFrequency * time)
            ((-attenuation * displacement + dampedFrequency * coefficient) * cosine +
                (-attenuation * coefficient - dampedFrequency * displacement) * sine)
                .times(exp(-attenuation * time)).toFloat()
        } else {
            (initialVelocity - omega * (initialVelocity + omega * displacement) * time)
                .times(exp(-omega * time)).toFloat()
        }
    }

    override fun getDurationNanos(initialValue: Float, targetValue: Float, initialVelocity: Float): Long {
        val distance = targetValue.toDouble() - initialValue
        if (distance == 0.0 && initialVelocity == 0f) return 0L
        val normalizedVelocity = if (distance == 0.0) -1000.0 else initialVelocity / distance
        val seconds = if (highSpeed) {
            val amplitude = abs((attenuation - normalizedVelocity) / dampedFrequency)
            if (amplitude < 1.1920928955078125e-7) {
                6.907755278982137 / attenuation
            } else max(-ln(GlasmioSheetMotion.SettlingEpsilon / (amplitude + 1.0)) / attenuation, 0.0)
        } else {
            val coefficient = omega - normalizedVelocity
            if (coefficient == 0.0) -ln(GlasmioSheetMotion.SettlingEpsilon) / omega
            else max(-ln(GlasmioSheetMotion.SettlingEpsilon) / omega, 0.344)
        }
        return (seconds * 1_000_000_000.0).roundToLong()
    }
}

private object GlasmioSheetPresentationMotion : FloatAnimationSpec {
    const val DurationMillis = 500
    private const val DurationNanos = DurationMillis * 1_000_000L
    private val angularFrequency = sqrt(1000.0 / 3.0)

    override fun getValueFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float {
        if (playTimeNanos <= 0L) return initialValue
        if (playTimeNanos >= DurationNanos) return targetValue
        val time = playTimeNanos / 1_000_000_000.0
        val displacement = initialValue.toDouble() - targetValue
        val coefficient = initialVelocity + angularFrequency * displacement
        return (targetValue + (displacement + coefficient * time) * exp(-angularFrequency * time)).toFloat()
    }

    override fun getVelocityFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float {
        if (playTimeNanos <= 0L) return initialVelocity
        if (playTimeNanos >= DurationNanos) return 0f
        val time = playTimeNanos / 1_000_000_000.0
        val displacement = initialValue.toDouble() - targetValue
        val coefficient = initialVelocity + angularFrequency * displacement
        return ((initialVelocity - angularFrequency * coefficient * time) * exp(-angularFrequency * time)).toFloat()
    }

    override fun getDurationNanos(initialValue: Float, targetValue: Float, initialVelocity: Float): Long =
        DurationNanos
}

/**
 * Navigation & Dropdown spring constants from Glasmio docs/ios-navigation-motion.md & docs/dropdown-motion.md.
 */
object GlasmioNavigationMotion {
    private fun springFromResponse(dampingRatio: Float, responseSeconds: Float, visibilityThreshold: Float = 0.001f) =
        spring(
            dampingRatio = dampingRatio,
            stiffness = ((2.0 * PI / responseSeconds) * (2.0 * PI / responseSeconds)).toFloat(),
            visibilityThreshold = visibilityThreshold,
        )

    val NoninteractiveTransition = springFromResponse(1.0f, 0.30f)
    val InteractiveRelease = springFromResponse(0.85f, 0.30f)
    val InteractiveTracking = springFromResponse(0.85f, 0.08f)

    // Dropdown / menu springs (eject 0.75/0.5, absorb 0.8/0.7, regular content 0.8/0.3)
    val DropdownEject = springFromResponse(0.75f, 0.50f)
    val DropdownAbsorb = springFromResponse(0.80f, 0.70f)
    val DropdownContent = springFromResponse(0.80f, 0.30f)

    // Tab bar indicator springs
    val TabLift = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f, visibilityThreshold = 0.001f)
    val TabCenterResting = springFromResponse(0.85f, 0.40f)
    val TabCenterTracking = springFromResponse(0.85f, 0.20f)
    const val MinimumLiftMillis = 220L
}
