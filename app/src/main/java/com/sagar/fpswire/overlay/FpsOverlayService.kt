package com.sagar.fpswire.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import com.sagar.fpswire.data.telemetry.RootMetricSource
import com.sagar.fpswire.domain.metrics.ThermalThrottlingDetector
import com.sagar.fpswire.domain.metrics.ThrottleSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class FpsOverlayService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: TextView
    private val metricSource = RootMetricSource()
    private val throttleDetector = ThermalThrottlingDetector()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, createNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        overlayView = TextView(this).apply {
            text = "FPS --"
            setTextColor(Color.parseColor("#22E3FF"))
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setPadding(24, 12, 24, 12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC0A0D10"))
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#22E3FF"))
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 120
        }

        enableDrag(params)
        windowManager.addView(overlayView, params)
        startPolling()
    }

    private fun enableDrag(params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f

        overlayView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).roundToInt()
                    params.y = initialY + (event.rawY - touchY).roundToInt()
                    windowManager.updateViewLayout(overlayView, params)
                    true
                }
                else -> false
            }
        }
    }

    private fun startPolling() {
        serviceScope.launch {
            while (isActive) {
                val snap = metricSource.readSnapshot()
                val maxTemp = snap.thermalZonesC.values.maxOrNull()
                val maxClock = snap.cpuClocksKhz.values.maxOrNull()
                val throttle = throttleDetector.evaluate(
                    ThrottleSample(
                        timestampMs = System.currentTimeMillis(),
                        fps = snap.fps,
                        maxTempC = maxTemp,
                        maxCpuClockKhz = maxClock
                    )
                )

                val fpsStr = snap.fps?.let { "%.1f".format(it) } ?: "N/A"
                val tempStr = maxTemp?.let { "%.0f°C".format(it) } ?: "N/A"
                val gpuStr = snap.gpuLoadPercent?.let { "$it%" } ?: "N/A"
                val flag = if (throttle != null) " [THROTTLE]" else ""

                overlayView.text = "FPS $fpsStr | GPU $gpuStr | $tempStr$flag"
                overlayView.setTextColor(
                    Color.parseColor(if (throttle != null) "#FF4D5E" else "#22E3FF")
                )
                delay(1000L)
            }
        }
    }

    private fun createNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FPSWire Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("FPSWire active")
                .setContentText("Monitoring FPS and hardware telemetry")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("FPSWire active")
                .setContentText("Monitoring FPS and hardware telemetry")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .build()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        if (::overlayView.isInitialized && overlayView.isAttachedToWindow) {
            windowManager.removeView(overlayView)
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "fpswire_overlay_channel"
        private const val NOTIF_ID = 1001
    }
}
