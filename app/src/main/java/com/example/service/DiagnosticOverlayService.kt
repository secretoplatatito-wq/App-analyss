package com.example.service

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.FpsMonitor
import com.example.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class DiagnosticOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null

    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private var fpsTextView: TextView? = null
    private var metricsTextView: TextView? = null

    private var showOverlay: Boolean = false
    private var showNotification: Boolean = false
    private var useFahrenheit: Boolean = false

    private var lastRx = 0L
    private var lastTx = 0L
    private var lastSampleMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        lastRx = TrafficStats.getTotalRxBytes().takeIf { it >= 0L } ?: 0L
        lastTx = TrafficStats.getTotalTxBytes().takeIf { it >= 0L } ?: 0L
        lastSampleMs = System.currentTimeMillis()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            removeOverlay()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        showOverlay = intent?.getBooleanExtra(EXTRA_SHOW_OVERLAY, showOverlay) ?: showOverlay
        showNotification = intent?.getBooleanExtra(EXTRA_SHOW_NOTIFICATION, showNotification) ?: showNotification
        useFahrenheit = intent?.getBooleanExtra(EXTRA_USE_FAHRENHEIT, useFahrenheit) ?: useFahrenheit

        if (!showOverlay && !showNotification) {
            removeOverlay()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(
            fps = 60,
            freeRam = "...",
            netDown = "0 KB/s",
            temp = "--",
            batteryPct = 0,
        )
        startForegroundCompat(initialNotification)

        if (showOverlay && Settings.canDrawOverlays(this)) {
            ensureOverlayAttached()
        } else {
            removeOverlay()
        }

        startMonitoringLoop()
        return START_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun startMonitoringLoop() {
        if (monitorJob?.isActive == true) return
        FpsMonitor.start()
        monitorJob = serviceScope.launch {
            while (isActive) {
                val snapshot = withContext(Dispatchers.IO) { sampleQuickTelemetry() }
                val fps = snapshot.fps
                val freeRamStr = Formatters.formatBytes(snapshot.freeRamBytes)
                val usedPctStr = String.format(Locale.US, "%.0f%%", snapshot.usedRamPct)
                val downStr = Formatters.formatSpeed(snapshot.downBps)
                val upStr = Formatters.formatSpeed(snapshot.upBps)
                val tempStr = Formatters.formatTemperature(snapshot.tempC, useFahrenheit)

                if (showOverlay && Settings.canDrawOverlays(this@DiagnosticOverlayService)) {
                    ensureOverlayAttached()
                    fpsTextView?.text = "${fps} FPS"
                    fpsTextView?.setTextColor(
                        when {
                            fps >= 50 -> Color.parseColor("#4ADE80")
                            fps >= 30 -> Color.parseColor("#FBBF24")
                            else -> Color.parseColor("#F87171")
                        },
                    )
                    metricsTextView?.text =
                        "RAM $freeRamStr free ($usedPctStr)  •  ↓$downStr ↑$upStr  •  $tempStr  •  ${snapshot.batteryPct}%"
                } else {
                    removeOverlay()
                }

                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        fps = fps,
                        freeRam = "$freeRamStr free ($usedPctStr)",
                        netDown = "↓$downStr ↑$upStr",
                        temp = tempStr,
                        batteryPct = snapshot.batteryPct,
                    ),
                )
                delay(1500L)
            }
        }
    }

    private data class QuickTelemetry(
        val fps: Int,
        val freeRamBytes: Long,
        val usedRamPct: Float,
        val downBps: Long,
        val upBps: Long,
        val tempC: Float,
        val batteryPct: Int,
    )

    private fun sampleQuickTelemetry(): QuickTelemetry {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val usedPct = if (memInfo.totalMem > 0L) {
            ((memInfo.totalMem - memInfo.availMem).toFloat() / memInfo.totalMem.toFloat()) * 100f
        } else {
            0f
        }

        val now = System.currentTimeMillis()
        val elapsedSec = ((now - lastSampleMs).coerceAtLeast(300L)) / 1000.0
        val rx = TrafficStats.getTotalRxBytes().takeIf { it >= 0L } ?: lastRx
        val tx = TrafficStats.getTotalTxBytes().takeIf { it >= 0L } ?: lastTx
        val downBps = (((rx - lastRx).coerceAtLeast(0L)) / elapsedSec).toLong()
        val upBps = (((tx - lastTx).coerceAtLeast(0L)) / elapsedSec).toLong()
        lastRx = rx
        lastTx = tx
        lastSampleMs = now

        val batIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempC = (batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batPct = if (scale > 0) (level * 100) / scale else 0
        val (fps, _) = FpsMonitor.snapshot()

        return QuickTelemetry(
            fps = fps,
            freeRamBytes = memInfo.availMem,
            usedRamPct = usedPct,
            downBps = downBps,
            upBps = upBps,
            tempC = tempC,
            batteryPct = batPct,
        )
    }

    private fun ensureOverlayAttached() {
        if (overlayView != null || windowManager == null) return

        val density = resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.argb(215, 15, 23, 42))
                setStroke(dp(1), Color.argb(90, 148, 163, 184))
            }
        }

        val fpsView = TextView(this).apply {
            text = "60 FPS"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#4ADE80"))
            setPadding(0, 0, dp(8), 0)
        }

        val metricsView = TextView(this).apply {
            text = "Initializing HUD..."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#E2E8F0"))
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(dp(10), 0, dp(2), 0)
            setOnClickListener {
                showOverlay = false
                removeOverlay()
                if (!showNotification) {
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        }

        container.addView(fpsView)
        container.addView(metricsView)
        container.addView(closeBtn)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(64)
        }

        // Smooth drag support
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        container.setOnTouchListener(
            object : View.OnTouchListener {
                override fun onTouch(v: View, event: MotionEvent): Boolean {
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            initialX = params.x
                            initialY = params.y
                            initialTouchX = event.rawX
                            initialTouchY = event.rawY
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            params.x = initialX + (event.rawX - initialTouchX).toInt()
                            params.y = initialY + (event.rawY - initialTouchY).toInt()
                            runCatching { windowManager?.updateViewLayout(container, params) }
                            return true
                        }
                    }
                    return false
                }
            },
        )

        runCatching {
            windowManager?.addView(container, params)
            overlayView = container
            fpsTextView = fpsView
            metricsTextView = metricsView
        }
    }

    private fun removeOverlay() {
        overlayView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        overlayView = null
        fpsTextView = null
        metricsTextView = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Real-Time System Monitor",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows live RAM, internet speed, temperature, battery, and FPS."
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        fps: Int,
        freeRam: String,
        netDown: String,
        temp: String,
        batteryPct: Int,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DiagnosticOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("App Analysis • $fps FPS • $temp • $batteryPct%")
            .setContentText("RAM $freeRam  |  $netDown")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop Monitor", stopIntent)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        removeOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "app_analysis_live_monitor"
        private const val NOTIFICATION_ID = 4091
        const val ACTION_STOP = "com.example.action.STOP_DIAGNOSTIC_MONITOR"
        const val EXTRA_SHOW_OVERLAY = "extra_show_overlay"
        const val EXTRA_SHOW_NOTIFICATION = "extra_show_notification"
        const val EXTRA_USE_FAHRENHEIT = "extra_use_fahrenheit"

        fun syncServiceState(
            context: Context,
            showOverlay: Boolean,
            showNotification: Boolean,
            useFahrenheit: Boolean,
        ) {
            val intent = Intent(context, DiagnosticOverlayService::class.java).apply {
                putExtra(EXTRA_SHOW_OVERLAY, showOverlay)
                putExtra(EXTRA_SHOW_NOTIFICATION, showNotification)
                putExtra(EXTRA_USE_FAHRENHEIT, useFahrenheit)
            }
            if (!showOverlay && !showNotification) {
                context.stopService(intent)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }
}
