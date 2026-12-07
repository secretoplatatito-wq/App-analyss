package com.example.ui.motion

/*
 * Incorporates accelerometer/gravity highlight smoothing concepts inspired by:
 * Kyant0/AndroidLiquidGlass UISensor (Apache License 2.0).
 */

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt

enum class GyroDepthLayer(val factor: Float) {
    BACK(0.35f),
    MID(0.72f),
    FRONT(1.18f),
}

@Immutable
data class GyroTiltState(
    val tiltXDeg: Float = 0f,
    val tiltYDeg: Float = 0f,
    val highlightAngleDeg: Float = 45f,
    val activeSensorName: String = "Idle",
) {
    val normalizedX: Float get() = (tiltYDeg / MAX_TILT_DEG).coerceIn(-1f, 1f)
    val normalizedY: Float get() = (tiltXDeg / MAX_TILT_DEG).coerceIn(-1f, 1f)

    companion object {
        const val MAX_TILT_DEG = 8f
    }
}

val LocalGyroTilt = staticCompositionLocalOf { GyroTiltState() }

class GyroTiltController(context: Context) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    var tiltXDeg by mutableFloatStateOf(0f)
        private set
    var tiltYDeg by mutableFloatStateOf(0f)
        private set
    var highlightAngleDeg by mutableFloatStateOf(45f)
        private set

    val activeSensorLabel: String = when {
        rotationSensor?.type == Sensor.TYPE_ROTATION_VECTOR -> "Rotation Vector"
        rotationSensor?.type == Sensor.TYPE_GAME_ROTATION_VECTOR -> "Game Rotation"
        accelerometer != null -> "Accelerometer"
        else -> "None"
    }

    private var isRegistered = false
    private var baselinePitch: Float? = null
    private var baselineRoll: Float? = null
    private val rotationMatrix = FloatArray(9)
    private val orientation = FloatArray(3)

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null) return
            when (event.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR,
                Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientation)
                    val pitchDeg = (orientation[1] * RAD_TO_DEG)
                    val rollDeg = (orientation[2] * RAD_TO_DEG)

                    if (baselinePitch == null || baselineRoll == null) {
                        baselinePitch = pitchDeg
                        baselineRoll = rollDeg
                    }

                    val relPitch = ((pitchDeg - (baselinePitch ?: pitchDeg)) * 0.55f)
                        .coerceIn(-GyroTiltState.MAX_TILT_DEG, GyroTiltState.MAX_TILT_DEG)
                    val relRoll = ((rollDeg - (baselineRoll ?: rollDeg)) * 0.55f)
                        .coerceIn(-GyroTiltState.MAX_TILT_DEG, GyroTiltState.MAX_TILT_DEG)

                    // Gently drift baseline so holding phone at a new angle re-centers smoothly
                    baselinePitch = (baselinePitch ?: pitchDeg) * 0.992f + pitchDeg * 0.008f
                    baselineRoll = (baselineRoll ?: rollDeg) * 0.992f + rollDeg * 0.008f

                    val alpha = 0.25f
                    tiltXDeg = tiltXDeg * (1f - alpha) + (-relPitch) * alpha
                    tiltYDeg = tiltYDeg * (1f - alpha) + relRoll * alpha

                    val vectorAngle = atan2(tiltXDeg, tiltYDeg) * RAD_TO_DEG
                    val highlightAlpha = 0.5f
                    highlightAngleDeg = highlightAngleDeg * (1f - highlightAlpha) + (45f + vectorAngle * 0.35f) * highlightAlpha
                }

                Sensor.TYPE_ACCELEROMETER -> {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val norm = sqrt(x * x + y * y + z * z).coerceAtLeast(0.01f)
                    val targetX = ((-y / norm) * 14f).coerceIn(-GyroTiltState.MAX_TILT_DEG, GyroTiltState.MAX_TILT_DEG)
                    val targetY = ((x / norm) * 14f).coerceIn(-GyroTiltState.MAX_TILT_DEG, GyroTiltState.MAX_TILT_DEG)

                    val alpha = 0.22f
                    tiltXDeg = tiltXDeg * (1f - alpha) + targetX * alpha
                    tiltYDeg = tiltYDeg * (1f - alpha) + targetY * alpha

                    // Kyant UISensor gravity highlight smoothing (alpha 0.5)
                    val highlightAlpha = 0.5f
                    highlightAngleDeg = highlightAngleDeg * (1f - highlightAlpha) +
                        (atan2(y, x) * RAD_TO_DEG) * highlightAlpha
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start() {
        if (isRegistered) return
        val sm = sensorManager ?: return
        baselinePitch = null
        baselineRoll = null
        val targetSensor = rotationSensor ?: accelerometer ?: return
        isRegistered = sm.registerListener(listener, targetSensor, SensorManager.SENSOR_DELAY_UI)
        if (rotationSensor != null && accelerometer != null && isRegistered) {
            // Also use accelerometer for specular highlight angle if rotation vector doesn't cover gravity directly
            // Keep single primary listener for minimum battery overhead.
        }
    }

    fun stop() {
        if (!isRegistered) return
        isRegistered = false
        sensorManager?.unregisterListener(listener)
    }

    fun resetTilt() {
        tiltXDeg = 0f
        tiltYDeg = 0f
        highlightAngleDeg = 45f
    }

    companion object {
        private const val RAD_TO_DEG = (180.0 / PI).toFloat()
    }
}

@Composable
fun rememberGyroTiltState(enabled: Boolean): GyroTiltState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(context) { GyroTiltController(context) }

    DisposableEffect(lifecycleOwner, enabled, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (enabled) controller.start() else controller.stop()
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> controller.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (enabled && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            controller.start()
        } else {
            controller.stop()
            controller.resetTilt()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.stop()
        }
    }

    val targetX = if (enabled) controller.tiltXDeg else 0f
    val targetY = if (enabled) controller.tiltYDeg else 0f
    val smoothX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "gyro_tilt_x",
    )
    val smoothY by animateFloatAsState(
        targetValue = targetY,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "gyro_tilt_y",
    )

    return GyroTiltState(
        tiltXDeg = smoothX,
        tiltYDeg = smoothY,
        highlightAngleDeg = controller.highlightAngleDeg,
        activeSensorName = if (enabled) controller.activeSensorLabel else "Disabled",
    )
}

fun Modifier.gyro3dLayer(
    tilt: GyroTiltState,
    depthLayer: GyroDepthLayer,
    maxTranslationDp: Float = 8f,
    enableRotation: Boolean = true,
): Modifier = graphicsLayer {
    val factor = depthLayer.factor
    if (enableRotation) {
        rotationX = (tilt.tiltXDeg * factor).coerceIn(-GyroTiltState.MAX_TILT_DEG, GyroTiltState.MAX_TILT_DEG)
        rotationY = (tilt.tiltYDeg * factor).coerceIn(-GyroTiltState.MAX_TILT_DEG, GyroTiltState.MAX_TILT_DEG)
        cameraDistance = 14f * density
    }
    val shiftPx = maxTranslationDp * density * factor
    translationX = tilt.normalizedX * shiftPx
    translationY = -tilt.normalizedY * shiftPx
}
