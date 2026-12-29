package com.sagar.fpswire.data.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.Choreographer

/** Public Android APIs only. FPS here is the display pace, not the game's render FPS. */
class AndroidFallback(private val context: Context) : Choreographer.FrameCallback {
    private var frames = 0
    private var since = 0L
    private var running = false

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        frames++
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    fun fill(s: TelemetrySnapshot): TelemetrySnapshot {
        val now = System.nanoTime()
        val fps = if (running && now > since) frames * 1e9 / (now - since) else null
        frames = 0
        since = now
        if (!running) {
            running = true
            Choreographer.getInstance().postFrameCallback(this)
        }
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)?.takeIf { it > 0 }
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)?.takeIf { it >= 0 }
        val voltage = battery?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            ?.takeIf { it > 0 }?.div(1000f)
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val current = runCatching {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        }.getOrNull()?.takeIf { it != Int.MIN_VALUE && it != 0 }?.div(1000f)
        val mem = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mem)
        return s.copy(
            fps = fps, uiFpsOnly = true,
            batteryTempC = temp?.div(10f), batteryLevelPct = level,
            batteryCurrentMa = current, batteryVoltageV = voltage,
            ramUsedMb = (mem.totalMem - mem.availMem) / 1048576, ramTotalMb = mem.totalMem / 1048576,
            foregroundPackage = s.foregroundPackage ?: com.sagar.fpswire.overlay.LiveStats.observedForegroundPackage.value
        )
    }
}
