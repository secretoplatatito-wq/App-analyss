package com.example.data

import android.view.Choreographer
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Lightweight Choreographer-based real-time FPS & frame-time tracker.
 * Runs only while explicitly started (active UI or overlay HUD) to avoid wasting CPU/battery.
 */
object FpsMonitor {
    private val currentFps = AtomicInteger(60)
    private val avgFrameTimeMs = AtomicReference(16.6f)

    @Volatile
    private var isRunning = false
    private var frameCount = 0
    private var windowStartNs = 0L
    private var lastFrameNs = 0L

    private val callback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunning) return
            if (windowStartNs == 0L) {
                windowStartNs = frameTimeNanos
                lastFrameNs = frameTimeNanos
            }
            frameCount++
            val elapsedNs = frameTimeNanos - windowStartNs
            if (elapsedNs >= 500_000_000L) {
                val fps = ((frameCount * 1_000_000_000.0) / elapsedNs).toInt().coerceIn(1, 240)
                val frameMs = (elapsedNs / 1_000_000.0f) / frameCount.coerceAtLeast(1)
                currentFps.set(fps)
                avgFrameTimeMs.set(frameMs)
                frameCount = 0
                windowStartNs = frameTimeNanos
            }
            lastFrameNs = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun start() {
        if (isRunning) return
        isRunning = true
        frameCount = 0
        windowStartNs = 0L
        runCatching {
            Choreographer.getInstance().postFrameCallback(callback)
        }
    }

    fun stop() {
        isRunning = false
        runCatching {
            Choreographer.getInstance().removeFrameCallback(callback)
        }
    }

    fun snapshot(): Pair<Int, Float> = currentFps.get() to avgFrameTimeMs.get()
}
