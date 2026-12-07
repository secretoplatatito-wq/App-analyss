package com.example.ui.glass

/*
 * Copyright 2025 Kyant0 & NEORUAA
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Ported & adapted from Kyant0/AndroidLiquidGlass (android branch catalog):
 * LiquidButton, LiquidToggle, LiquidSlider, LiquidBottomTabs, LiquidBottomTab.
 * Combined with NEORUAA/Glasmio motion curves (GlasmioAlertMotion & GlasmioSheetMotion)
 * and quality-tier fallbacks across Android 10–17.
 */

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppDesignMode
import com.example.ui.motion.LocalGyroTilt
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh

enum class GlassQualityTier(val label: String) {
    FULL_REFRACTION("Full AGSL Glass (API 33+)"),
    FROSTED_ONLY("Frosted Blur (API 31–32)"),
    LEGACY_FLAT("Flat Crisp Surface"),
}

object GlassPerformanceGovernor {
    const val MAX_CONCURRENT_GLASS_SURFACES = 3

    fun resolveTier(
        sdkInt: Int = Build.VERSION.SDK_INT,
        isLowRamDevice: Boolean = false,
        isPowerSaveMode: Boolean = false,
        designMode: AppDesignMode = AppDesignMode.LIQUID_GLASS,
        fpsStepDown: Boolean = false,
    ): GlassQualityTier {
        if (designMode != AppDesignMode.LIQUID_GLASS) return GlassQualityTier.LEGACY_FLAT
        if (sdkInt < Build.VERSION_CODES.S || isLowRamDevice || isPowerSaveMode) {
            return GlassQualityTier.LEGACY_FLAT
        }
        if (sdkInt < Build.VERSION_CODES.TIRAMISU || fpsStepDown) {
            return GlassQualityTier.FROSTED_ONLY
        }
        return GlassQualityTier.FULL_REFRACTION
    }
}

val LocalGlassQualityTier = staticCompositionLocalOf { GlassQualityTier.LEGACY_FLAT }
internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

@Composable
fun LiquidButton(
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isInteractive: Boolean = true,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit,
) {
    val tier = LocalGlassQualityTier.current
    val haptic = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme

    if (backdrop == null || tier == GlassQualityTier.LEGACY_FLAT) {
        val fallbackBg = when {
            surfaceColor.isSpecified -> surfaceColor
            tint.isSpecified -> tint
            else -> colorScheme.primary
        }
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            enabled = enabled,
            shape = Capsule(),
            colors = ButtonDefaults.buttonColors(
                containerColor = fallbackBg,
                contentColor = colorScheme.onPrimary,
            ),
            modifier = modifier.height(48.dp),
            content = content,
        )
        return
    }

    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope)
    }
    val gyroTilt = LocalGyroTilt.current
    val useLens = tier == GlassQualityTier.FULL_REFRACTION

    Row(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { Capsule() },
                effects = {
                    vibrancy()
                    blur(6f.dp.toPx())
                    if (useLens) {
                        lens(12f.dp.toPx(), 24f.dp.toPx())
                    }
                },
                highlight = {
                    Highlight.Default.copy(
                        style = HighlightStyle.Default(angle = gyroTilt.highlightAngleDeg),
                    )
                },
                layerBlock = if (isInteractive && enabled) {
                    {
                        val width = size.width
                        val height = size.height
                        val progress = interactiveHighlight.pressProgress
                        val scale = lerp(1f, 1f + 4f.dp.toPx() / size.height, progress)
                        val maxOffset = size.minDimension.coerceAtLeast(1f)
                        val initialDerivative = 0.05f
                        val offset = interactiveHighlight.offset
                        translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                        translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)
                        val maxDragScale = 4f.dp.toPx() / size.height.coerceAtLeast(1f)
                        val offsetAngle = atan2(offset.y, offset.x)
                        scaleX = scale +
                            maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension.coerceAtLeast(1f)) *
                            (width / height.coerceAtLeast(1f)).fastCoerceAtMost(1f)
                        scaleY = scale +
                            maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension.coerceAtLeast(1f)) *
                            (height / width.coerceAtLeast(1f)).fastCoerceAtMost(1f)
                    }
                } else {
                    null
                },
                onDrawSurface = {
                    if (tint.isSpecified) {
                        drawRect(tint, blendMode = BlendMode.Hue)
                        drawRect(tint.copy(alpha = 0.72f))
                    }
                    if (surfaceColor.isSpecified) {
                        drawRect(surfaceColor)
                    }
                },
            )
            .clickable(
                enabled = enabled,
                interactionSource = null,
                indication = if (isInteractive) null else LocalIndication.current,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .then(
                if (isInteractive && enabled) {
                    Modifier
                        .then(interactiveHighlight.modifier)
                        .then(interactiveHighlight.gestureModifier)
                } else {
                    Modifier
                },
            )
            .height(48.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun LiquidToggle(
    selected: () -> Boolean,
    onSelect: (Boolean) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val tier = LocalGlassQualityTier.current
    val haptic = LocalHapticFeedback.current
    val accentColor = MaterialTheme.colorScheme.primary

    if (backdrop == null || tier == GlassQualityTier.LEGACY_FLAT) {
        Switch(
            checked = selected(),
            onCheckedChange = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(it)
            },
            modifier = modifier,
        )
        return
    }

    val isLightTheme = !isSystemInDarkTheme()
    val trackColor =
        if (isLightTheme) Color(0xFF787878).copy(0.24f)
        else Color(0xFF787880).copy(0.36f)
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val dragWidth = with(density) { 20f.dp.toPx() }
    val animationScope = rememberCoroutineScope()
    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (selected()) 1f else 0f) }

    val dampedDragAnimation = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.4f,
            onDragStarted = {},
            onDragStopped = {
                val next = if (didDrag) {
                    fraction = if (targetValue >= 0.5f) 1f else 0f
                    fraction == 1f
                } else {
                    fraction = if (selected()) 0f else 1f
                    fraction == 1f
                }
                didDrag = false
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(next)
            },
            onDrag = { _, dragAmount ->
                if (!didDrag) didDrag = dragAmount.x != 0f
                val delta = dragAmount.x / dragWidth
                fraction = if (isLtr) (fraction + delta).fastCoerceIn(0f, 1f)
                else (fraction - delta).fastCoerceIn(0f, 1f)
            },
        )
    }

    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { fraction }.collectLatest { f ->
            dampedDragAnimation.updateValue(f)
        }
    }
    LaunchedEffect(selected) {
        snapshotFlow { selected() }.collectLatest { isSelected ->
            val target = if (isSelected) 1f else 0f
            if (target != fraction) {
                fraction = target
                dampedDragAnimation.animateToValue(target)
            }
        }
    }

    val trackBackdrop = rememberLayerBackdrop()
    val useLens = tier == GlassQualityTier.FULL_REFRACTION

    Box(
        modifier = modifier
            .size(width = 64.dp, height = 48.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .layerBackdrop(trackBackdrop)
                .clip(Capsule())
                .drawBehind {
                    val value = dampedDragAnimation.value
                    drawRect(lerp(trackColor, accentColor, value))
                }
                .size(64.dp, 28.dp),
        )
        Box(
            Modifier
                .graphicsLayer {
                    val value = dampedDragAnimation.value
                    val padding = 2f.dp.toPx()
                    translationX =
                        if (isLtr) lerp(padding, padding + dragWidth, value)
                        else lerp(-padding, -(padding + dragWidth), value)
                }
                .semantics { role = Role.Switch }
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(
                        backdrop,
                        rememberBackdrop(trackBackdrop) { drawBackdrop ->
                            val progress = dampedDragAnimation.pressProgress
                            val scaleX = lerp(2f / 3f, 0.75f, progress)
                            val scaleY = lerp(0f, 0.75f, progress)
                            scale(scaleX, scaleY) { drawBackdrop() }
                        },
                    ),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        blur(8f.dp.toPx() * (1f - progress))
                        if (useLens) {
                            lens(
                                5f.dp.toPx() * progress,
                                10f.dp.toPx() * progress,
                                chromaticAberration = true,
                            )
                        }
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = progress,
                        )
                    },
                    shadow = {
                        Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.08f))
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 4.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 50f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(Color.White.copy(alpha = 1f - progress))
                    },
                )
                .size(40.dp, 24.dp),
        )
    }
}

@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val tier = LocalGlassQualityTier.current
    val accentColor = MaterialTheme.colorScheme.primary
    val isLightTheme = !isSystemInDarkTheme()
    val trackColor =
        if (isLightTheme) Color(0xFF787878).copy(0.22f)
        else Color(0xFF787880).copy(0.36f)
    val trackBackdrop = rememberLayerBackdrop()
    val useLens = tier == GlassQualityTier.FULL_REFRACTION

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = constraints.maxWidth.coerceAtLeast(1)
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var didDrag by remember { mutableStateOf(false) }

        val dampedDragAnimation = remember(animationScope, valueRange) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = value().coerceIn(valueRange),
                valueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = 1.4f,
                onDragStarted = {},
                onDragStopped = {
                    if (didDrag) {
                        onValueChange(targetValue)
                        didDrag = false
                    }
                },
                onDrag = { _, dragAmount ->
                    if (!didDrag) didDrag = dragAmount.x != 0f
                    val delta = (valueRange.endInclusive - valueRange.start) * (dragAmount.x / trackWidth)
                    onValueChange(
                        if (isLtr) (targetValue + delta).coerceIn(valueRange)
                        else (targetValue - delta).coerceIn(valueRange),
                    )
                },
            )
        }

        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { value() }.collectLatest { v ->
                val clamped = v.coerceIn(valueRange)
                if (dampedDragAnimation.targetValue != clamped) {
                    dampedDragAnimation.updateValue(clamped)
                }
            }
        }

        Box(Modifier.layerBackdrop(trackBackdrop)) {
            Box(
                Modifier
                    .clip(Capsule())
                    .background(trackColor)
                    .pointerInput(animationScope, trackWidth) {
                        detectTapGestures { position ->
                            val delta = (valueRange.endInclusive - valueRange.start) * (position.x / trackWidth)
                            val targetValue = (
                                if (isLtr) valueRange.start + delta
                                else valueRange.endInclusive - delta
                                ).coerceIn(valueRange)
                            dampedDragAnimation.animateToValue(targetValue)
                            onValueChange(targetValue)
                        }
                    }
                    .height(6.dp)
                    .fillMaxWidth(),
            )
            Box(
                Modifier
                    .clip(Capsule())
                    .background(accentColor)
                    .height(6.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val width = (constraints.maxWidth * dampedDragAnimation.progress).fastRoundToInt()
                        layout(width, placeable.height) { placeable.place(0, 0) }
                    },
            )
        }

        val thumbBaseModifier = Modifier
            .graphicsLayer {
                translationX =
                    (-size.width / 2f + trackWidth * dampedDragAnimation.progress)
                        .fastCoerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f) *
                    if (isLtr) 1f else -1f
            }
            .then(dampedDragAnimation.modifier)

        if (backdrop != null && tier != GlassQualityTier.LEGACY_FLAT) {
            Box(
                thumbBaseModifier
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            backdrop,
                            rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                val progress = dampedDragAnimation.pressProgress
                                val scaleX = lerp(2f / 3f, 1f, progress)
                                val scaleY = lerp(0f, 1f, progress)
                                scale(scaleX, scaleY) { drawBackdrop() }
                            },
                        ),
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            blur(8f.dp.toPx() * (1f - progress))
                            if (useLens) {
                                lens(
                                    10f.dp.toPx() * progress,
                                    14f.dp.toPx() * progress,
                                    chromaticAberration = true,
                                )
                            }
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.5f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = progress,
                            )
                        },
                        shadow = {
                            Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.08f))
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(radius = 4.dp * progress, alpha = progress)
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(Color.White.copy(alpha = 1f - progress))
                        },
                    )
                    .size(40.dp, 24.dp),
            )
        } else {
            Box(
                thumbBaseModifier
                    .clip(Capsule())
                    .background(accentColor)
                    .size(28.dp, 22.dp),
            )
        }
    }
}

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop?,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable RowScope.() -> Unit,
) {
    val tier = LocalGlassQualityTier.current
    val haptic = LocalHapticFeedback.current
    val gyroTilt = LocalGyroTilt.current
    val isLightTheme = !isSystemInDarkTheme()
    val containerColor = if (isLightTheme) {
        Color(0xFFFAFAFA).copy(alpha = 0.56f)
    } else {
        Color(0xFF141418).copy(alpha = 0.62f)
    }

    if (backdrop == null || tier == GlassQualityTier.LEGACY_FLAT) {
        Row(
            modifier = modifier
                .clip(Capsule())
                .background(containerColor)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), Capsule())
                .height(64.dp)
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        return
    }

    val tabsBackdrop = rememberLayerBackdrop()
    val useLens = tier == GlassQualityTier.FULL_REFRACTION

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            ((constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount.coerceAtLeast(1)).coerceAtLeast(1f)
        }
        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val maxW = constraints.maxWidth.coerceAtLeast(1)
                val fraction = (offsetAnimation.value / maxW).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember(selectedTabIndex) { mutableIntStateOf(selectedTabIndex()) }

        val dampedDragAnimation = remember(animationScope, tabsCount, tabWidth) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 72f / 56f,
                onDragStarted = {},
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    if (currentIndex != targetIndex) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat()),
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                },
            )
        }

        LaunchedEffect(selectedTabIndex) {
            snapshotFlow { selectedTabIndex() }.collectLatest { index ->
                currentIndex = index
            }
        }

        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    onTabSelected(index)
                }
        }

        val interactiveHighlight = remember(animationScope, tabWidth) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset,
                        size.height / 2f,
                    )
                },
            )
        }

        // Base glass pill bar (sampling content backdrop underneath)
        Row(
            Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(14f.dp.toPx())
                        if (useLens) {
                            lens(16f.dp.toPx(), 24f.dp.toPx(), depthEffect = true)
                        }
                    },
                    highlight = {
                        Highlight.Default.copy(
                            style = HighlightStyle.Default(angle = gyroTilt.highlightAngleDeg),
                        )
                    },
                    shadow = { Shadow.Default },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 12f.dp.toPx() / size.width.coerceAtLeast(1f), progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .then(interactiveHighlight.modifier)
                .height(64.dp)
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )

        // Hidden colorized refraction pass for dragging pill indicator
        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.16f, dampedDragAnimation.pressProgress)
            },
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(8f.dp.toPx())
                            if (useLens) {
                                lens(20f.dp.toPx() * progress, 20f.dp.toPx() * progress)
                            }
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .then(interactiveHighlight.modifier)
                    .height(56.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }

        // Draggable refracting glass capsule indicator
        Box(
            Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX =
                        if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                }
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        if (useLens) {
                            lens(
                                10f.dp.toPx() * progress,
                                14f.dp.toPx() * progress,
                                chromaticAberration = true,
                            )
                        } else {
                            blur(6f.dp.toPx() * (1f - progress * 0.5f))
                        }
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Default.copy(alpha = 0.45f + 0.55f * progress)
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(alpha = progress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 8.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(
                            accentColor.copy(alpha = 0.16f * (1f - progress)),
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    },
                )
                .height(56.dp)
                .fillMaxWidth(1f / tabsCount.coerceAtLeast(1)),
        )
    }
}

@Composable
fun RowScope.LiquidBottomTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scale = LocalLiquidBottomTabScale.current
    val haptic = LocalHapticFeedback.current
    Column(
        modifier
            .clip(Capsule())
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/**
 * Animated Dialog wrapper using GlasmioAlertMotion (404 ms 1.2f -> 1.0f critically damped curve)
 * and adaptive Liquid Glass / M3 Expressive / Legacy surface styling.
 */
@Composable
fun GlasmioMotionDialog(
    onDismissRequest: () -> Unit,
    designMode: AppDesignMode,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scale = remember {
        Animatable(if (reduceMotion || designMode == AppDesignMode.LEGACY) 1f else GlasmioAlertMotion.InitialScale)
    }
    val opacity = remember {
        Animatable(if (reduceMotion || designMode == AppDesignMode.LEGACY) 1f else 0f)
    }
    val dimming = remember { Animatable(0f) }

    LaunchedEffect(reduceMotion, designMode) {
        GlasmioAlertMotion.animate(
            visible = true,
            scale = scale,
            opacity = opacity,
            dimming = dimming,
            reduceMotion = reduceMotion || designMode == AppDesignMode.LEGACY,
        )
    }

    val shape = when (designMode) {
        AppDesignMode.LIQUID_GLASS -> RoundedCornerShape(28.dp)
        AppDesignMode.EXPRESSIVE -> RoundedCornerShape(32.dp)
        AppDesignMode.LEGACY -> RoundedCornerShape(16.dp)
    }
    val isDark = !isSystemInDarkTheme()
    val containerColor = when (designMode) {
        AppDesignMode.LIQUID_GLASS -> if (!isDark) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
        } else {
            Color(0xFFFFFFFF).copy(alpha = 0.94f)
        }
        AppDesignMode.EXPRESSIVE -> MaterialTheme.colorScheme.surfaceContainerHigh
        AppDesignMode.LEGACY -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f * dimming.value))
                .pointerInput(Unit) {
                    detectTapGestures { onDismissRequest() }
                }
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = shape,
                color = containerColor,
                border = if (designMode == AppDesignMode.LIQUID_GLASS) {
                    BorderStroke(1.dp, Color.White.copy(alpha = if (!isDark) 0.16f else 0.72f))
                } else {
                    null
                },
                tonalElevation = if (designMode == AppDesignMode.LEGACY) 2.dp else 8.dp,
                shadowElevation = if (designMode == AppDesignMode.LEGACY) 4.dp else 18.dp,
                modifier = modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        alpha = opacity.value
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { /* consume clicks inside card */ }
                    },
            ) {
                content()
            }
        }
    }
}

/**
 * Custom rubber-band swipe-to-dismiss sheet powered by GlasmioSheetMotion
 * (response 0.344s, damping 1.0 / 0.8 on >=1000px/s, rubber-band coeff 0.55, 500ms presentation).
 */
@Composable
fun GlasmioMotionBottomSheet(
    onDismissRequest: () -> Unit,
    designMode: AppDesignMode,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val presentation = remember { Animatable(if (reduceMotion || designMode == AppDesignMode.LEGACY) 1f else 0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(900f) }

    LaunchedEffect(reduceMotion, designMode) {
        if (!reduceMotion && designMode != AppDesignMode.LEGACY) {
            presentation.animateTo(1f, GlasmioSheetMotion.presentationSpringSpec())
        }
    }

    fun dismissAnimated() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (reduceMotion || designMode == AppDesignMode.LEGACY) {
            onDismissRequest()
            return
        }
        coroutineScope.launch {
            presentation.animateTo(0f, GlasmioSheetMotion.springSpec(highSpeed = true))
            onDismissRequest()
        }
    }

    val shape = when (designMode) {
        AppDesignMode.LIQUID_GLASS -> RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        AppDesignMode.EXPRESSIVE -> RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
        AppDesignMode.LEGACY -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    }
    val sheetBg = when (designMode) {
        AppDesignMode.LIQUID_GLASS -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f)
        AppDesignMode.EXPRESSIVE -> MaterialTheme.colorScheme.surfaceContainerLow
        AppDesignMode.LEGACY -> MaterialTheme.colorScheme.surface
    }

    val velocityTracker = remember { VelocityTracker() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f * presentation.value))
            .pointerInput(Unit) {
                detectTapGestures { dismissAnimated() }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = shape,
            color = sheetBg,
            border = if (designMode == AppDesignMode.LIQUID_GLASS) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            } else {
                null
            },
            tonalElevation = if (designMode == AppDesignMode.LEGACY) 2.dp else 10.dp,
            shadowElevation = if (designMode == AppDesignMode.LEGACY) 6.dp else 20.dp,
            modifier = modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    sheetHeightPx = size.height.coerceAtLeast(360f)
                    val enterShift = (1f - presentation.value) * sheetHeightPx
                    translationY = enterShift + dragOffsetPx.value
                }
                .pointerInput(Unit) {
                    detectTapGestures { /* consume touches on sheet body */ }
                }
                .pointerInput(density.density) {
                    detectVerticalDragGestures(
                        onDragStart = { velocityTracker.resetTracking() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val raw = dragOffsetPx.value + dragAmount
                            val damped = if (raw < 0f) {
                                GlasmioSheetMotion.rubberBand(raw, extent = 120f * density.density)
                            } else {
                                raw
                            }
                            coroutineScope.launch { dragOffsetPx.snapTo(damped) }
                        },
                        onDragEnd = {
                            val vY = velocityTracker.calculateVelocity().y
                            val projected = GlasmioSheetMotion.projectedOffset(
                                offset = dragOffsetPx.value,
                                velocity = vY,
                                density = density.density,
                            )
                            val highSpeed = abs(vY) >= GlasmioSheetMotion.HighSpeedThreshold * density.density
                            if (projected > sheetHeightPx * 0.28f || vY > 1400f * density.density) {
                                dismissAnimated()
                            } else {
                                coroutineScope.launch {
                                    dragOffsetPx.animateTo(
                                        0f,
                                        GlasmioSheetMotion.springSpec(highSpeed = highSpeed),
                                        initialVelocity = vY,
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            coroutineScope.launch {
                                dragOffsetPx.animateTo(0f, GlasmioSheetMotion.springSpec())
                            }
                        },
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(Capsule())
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)),
                )
                content()
            }
        }
    }
}
