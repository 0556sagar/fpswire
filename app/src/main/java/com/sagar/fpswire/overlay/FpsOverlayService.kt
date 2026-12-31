package com.sagar.fpswire.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.View
import android.widget.TextView
import com.sagar.fpswire.R
import com.sagar.fpswire.data.root.RootShellManager
import com.sagar.fpswire.data.telemetry.AndroidFallback
import com.sagar.fpswire.domain.metrics.BatteryDrainCalculator
import com.sagar.fpswire.widget.LastSessionWidgetProvider
import com.sagar.fpswire.data.storage.GameProfile
import com.sagar.fpswire.data.storage.SessionRecord
import com.sagar.fpswire.data.storage.SessionStore
import com.sagar.fpswire.data.telemetry.RootMetricSource
import com.sagar.fpswire.data.telemetry.TelemetrySnapshot
import com.sagar.fpswire.domain.metrics.FrameTimeAccumulator
import com.sagar.fpswire.domain.metrics.FrameRateAccumulator
import com.sagar.fpswire.domain.metrics.FrameMetricsCalculator
import com.sagar.fpswire.domain.metrics.ThermalThrottlingDetector
import com.sagar.fpswire.domain.metrics.ThrottleSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class FpsOverlayService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: TextView
    private var overlayParams: WindowManager.LayoutParams? = null
    private var currentTouchThrough: Boolean? = null
    private var hasPrivilegedAccess = false
    private var activeGamePackage: String? = null
    private var profilesByPackage: Map<String, GameProfile> = emptyMap()
    private var positionLocked = false
    private var frameBaselinePending = false
    private var displayBaselinePending = false
    private var throttleActive = false
    private val gameCategoryCache = mutableMapOf<String, Boolean>()
    private val metricSource = RootMetricSource()
    private val throttleDetector = ThermalThrottlingDetector()

    private var startMs = System.currentTimeMillis()
    private val frameAccumulator = FrameTimeAccumulator()
    private val displayFrameAccumulator = FrameRateAccumulator()
    private var lastReadyFrameNs = 0L
    private var lastDisplayFrameNs = 0L
    private var gamePackage: String? = null
    private var throttleCount = 0
    private var maxTemperatureC: Float? = null
    private var startLevel: Int? = null
    private var endLevel: Int? = null
    private var wattSum = 0.0
    private var wattSampleCount = 0L
    private var fallback: AndroidFallback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, createNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        overlayView = TextView(this).apply {
            text = "FPS --"
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            includeFontPadding = false
            setPadding(dp(9), dp(4), dp(9), dp(4))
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
            x = OverlayConfig.prefs(this@FpsOverlayService).getInt("x", dp(14))
                .coerceIn(0, (resources.displayMetrics.widthPixels - dp(80)).coerceAtLeast(0))
            y = OverlayConfig.prefs(this@FpsOverlayService).getInt("y", dp(72))
                .coerceIn(0, (resources.displayMetrics.heightPixels - dp(44)).coerceAtLeast(0))
        }

        overlayParams = params
        applyTouchMode(OverlayConfig.load(this).touchThrough, params)
        enableDrag(params)
        try {
            windowManager.addView(overlayView, params)
        } catch (error: RuntimeException) {
            LiveStats.running.value = false
            LiveStats.startupError.value = error.message ?: error.javaClass.simpleName
            stopSelf()
            return
        }
        LiveStats.startupError.value = null
        LiveStats.running.value = true
        startPolling()
        startFramePolling()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    private fun applyTouchMode(touchThrough: Boolean, params: WindowManager.LayoutParams) {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (touchThrough) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        params.flags = flags
        // Android 12+ limits touch delivery through non-touchable overlays by their window alpha.
        // Keep the whole floating window below the platform's obscuring-opacity threshold.
        params.alpha = if (touchThrough) 0.72f else 1f
        currentTouchThrough = touchThrough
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
                    if (positionLocked) return@setOnTouchListener true
                    val maxX = (resources.displayMetrics.widthPixels - overlayView.width).coerceAtLeast(0)
                    val maxY = (resources.displayMetrics.heightPixels - overlayView.height).coerceAtLeast(0)
                    params.x = (initialX + (event.rawX - touchX).roundToInt()).coerceIn(0, maxX)
                    params.y = (initialY + (event.rawY - touchY).roundToInt()).coerceIn(0, maxY)
                    windowManager.updateViewLayout(overlayView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    OverlayConfig.prefs(this).edit().putInt("x", params.x).putInt("y", params.y).apply()
                    true
                }
                else -> false
            }
        }
    }

    private fun startPolling() {
        serviceScope.launch {
            while (isActive) {
                try {
                    pollSnapshot()
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    LiveStats.telemetryError.value =
                        "Telemetry: ${error.message ?: error.javaClass.simpleName}"
                    LiveStats.backend.value = "${LiveStats.backend.value} · ERROR"
                }
                delay(HARDWARE_POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun pollSnapshot() {
        val rootReady = RootShellManager.isRootAvailable()
        val shizukuReady = !rootReady && RootShellManager.isShizukuReady()
        val privileged = rootReady || shizukuReady
        hasPrivilegedAccess = privileged
        LiveStats.backend.value = when {
            rootReady -> "ROOT"
            shizukuReady -> "SHIZUKU"
            else -> "ANDROID FALLBACK"
        }
        val raw = metricSource.readSnapshot()
        // Accessibility window events are the live foreground signal. Vendor dumpsys output can
        // lag behind a game launch or report a stale focused activity, so use it only as fallback.
        val foregroundPackage = com.sagar.fpswire.data.telemetry.ForegroundAppParser.resolveForeground(
            raw.foregroundPackage,
            LiveStats.observedForegroundPackage.value
        )
        val identified = if (raw.foregroundPackage == foregroundPackage) raw
            else raw.copy(foregroundPackage = foregroundPackage)
        val snap = if (privileged) identified else {
            val fallbackMonitor = fallback ?: AndroidFallback(this@FpsOverlayService).also { fallback = it }
            fallbackMonitor.fill(identified)
        }
        LiveStats.deviceTelemetry.value = snap
        LiveStats.telemetryError.value = if (privileged) {
            RootShellManager.lastError
        } else {
            "Android fallback: UI FPS, RAM and battery readings only. Allow Root or Shizuku for game FPS and full hardware telemetry."
        }

        val hottestThermal = listOf(
            Thermals.cpu(snap.thermalZonesC),
            Thermals.gpu(snap.thermalZonesC),
            Thermals.soc(snap.thermalZonesC)
        ).filterNotNull().maxOrNull()
        val fpsForThermal = LiveStats.lastGame.value
            ?.takeIf { it.foregroundPackage == snap.foregroundPackage }?.fps
        val throttleEvent = if (fpsForThermal != null) {
            throttleDetector.evaluate(
                ThrottleSample(
                    timestampMs = System.currentTimeMillis(),
                    fps = fpsForThermal,
                    maxTempC = hottestThermal,
                    maxCpuClockKhz = snap.cpuClocksKhz.values.maxOrNull()
                )
            )
        } else null
        if (throttleEvent != null && !throttleActive) throttleCount++
        throttleActive = throttleEvent != null

        val profile = SessionStore.loadProfiles(this@FpsOverlayService)
            .associateBy { it.packageName }
        profilesByPackage = profile
        if (snap.foregroundPackage != null && snap.foregroundPackage != packageName) {
            val previous = LiveStats.lastGame.value
            LiveStats.lastGame.value = if (previous?.foregroundPackage == snap.foregroundPackage) {
                snap.copy(
                    fps = previous.fps,
                    displayFps = previous.displayFps,
                    onePercentLowFps = previous.onePercentLowFps,
                    zeroPointOnePercentLowFps = previous.zeroPointOnePercentLowFps,
                    stutterCount = previous.stutterCount,
                    frameTimestampsNs = previous.frameTimestampsNs
                )
            } else snap
        }
        record(snap, profile)
        // The graph is specifically a SurfaceFlinger render-ready graph; never mix in
        // AndroidFallback's UI callback rate and label it as game render FPS.
        if (!snap.uiFpsOnly) {
            snap.fps?.let { LiveStats.history.value = (LiveStats.history.value + it.toFloat()).takeLast(60) }
        }
        val currentGameSnapshot = LiveStats.lastGame.value
            ?.takeIf { snap.foregroundPackage != null && it.foregroundPackage == snap.foregroundPackage }
        updateOverlay(currentGameSnapshot ?: snap)
    }

    private fun updateOverlay(snap: TelemetrySnapshot) {
        val base = OverlayConfig.load(this)
        val visiblePackage = snap.foregroundPackage
        val recognizedGame = visiblePackage != null && visiblePackage != packageName &&
            (profilesByPackage.containsKey(visiblePackage) || isGameApplication(visiblePackage))
        activeGamePackage = visiblePackage.takeIf { recognizedGame }
        positionLocked = base.locked
        val anotherAppIsForeground = !visiblePackage.isNullOrBlank() && visiblePackage != packageName
        overlayView.visibility = if (base.showOnlyInGames && anotherAppIsForeground && !recognizedGame) View.GONE else View.VISIBLE

        overlayParams?.let { params ->
            if (currentTouchThrough != base.touchThrough) {
                applyTouchMode(base.touchThrough, params)
                runCatching { windowManager.updateViewLayout(overlayView, params) }
            }
        }
        if (overlayView.visibility != View.VISIBLE) return

        // Keep one authoritative overlay appearance while a game is launching.
        // Switching from the global style to a per-game style as foreground
        // detection settles caused a visible HUD redraw/flicker. The overlay
        // appearance is now selected once in Settings and remains stable for
        // every game launch path.
        val config = base
        val selectedMetrics = if (config.style == OverlayStyle.RTSS) Metric.values().toSet() else config.metrics
        OverlayRenderer.render(overlayView, config, OverlayFormatter.cells(snap, selectedMetrics))
    }

    /**
     * SurfaceFlinger retains only 128 frames. Sample it frequently so high-refresh
     * games do not overwrite the rolling buffer between reads. Hardware sensors
     * are sampled separately at 2 Hz.
     */
    private fun startFramePolling() {
        serviceScope.launch {
            while (isActive) {
                val sampleStartedMs = SystemClock.elapsedRealtime()
                val current = LiveStats.lastGame.value
                val pkg = current?.foregroundPackage
                if (hasPrivilegedAccess && pkg != null && pkg == activeGamePackage) {
                    val data = try {
                        metricSource.readFrameData(pkg)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        LiveStats.telemetryError.value = "SurfaceFlinger: ${error.message ?: error.javaClass.simpleName}"
                        null
                    }
                    if (data != null && data.frameTimestampsNs.size >= 2) {
                        // The second --latency column is actual-present time. Use it as the
                        // authoritative game FPS source; frame-ready time is not on-screen FPS.
                        val renderedFrames = data.frameTimestampsNs
                        val renderStats = FrameMetricsCalculator.compute(renderedFrames)
                        val displayStats = renderStats
                        // Use a short rolling window for the live number, not the entire
                        // 128-frame SurfaceFlinger history (which can hide sudden FPS drops).
                        val newestFrameNs = renderedFrames.lastOrNull()
                        val frameAgeNs = newestFrameNs?.let { (System.nanoTime() - it).coerceAtLeast(0L) }
                        val liveRenderFps = FrameMetricsCalculator.recentAverageFps(renderedFrames, LIVE_FPS_WINDOW_NS)
                        val liveDisplayFps = liveRenderFps
                        val fps = when {
                            newestFrameNs == null -> data.estimatedFps
                            frameAgeNs != null && frameAgeNs > FRAME_STALE_AFTER_NS -> 0.0
                            else -> liveRenderFps ?: renderStats?.avgFps ?: data.estimatedFps
                        }
                        val displayFps = when {
                            data.frameTimestampsNs.isEmpty() -> null
                            frameAgeNs != null && frameAgeNs > FRAME_STALE_AFTER_NS -> 0.0
                            else -> liveDisplayFps ?: displayStats?.avgFps
                        }
                        if (LiveStats.lastGame.value?.foregroundPackage == pkg) {
                            val latest = LiveStats.lastGame.value ?: current
                            LiveStats.lastGame.value = latest.copy(
                                fps = fps,
                                displayFps = displayFps,
                                onePercentLowFps = renderStats?.onePercentLowFps,
                                zeroPointOnePercentLowFps = renderStats?.zeroPointOnePercentLowFps,
                                stutterCount = renderStats?.stutterCount ?: latest.stutterCount,
                                frameTimestampsNs = data.frameTimestampsNs
                            )
                        }
                        recordFrameData(pkg, renderedFrames, data.frameTimestampsNs)
                        fps?.let {
                            LiveStats.history.value = (LiveStats.history.value + it.toFloat()).takeLast(60)
                        }
                        updateOverlay(LiveStats.lastGame.value ?: current)
                    } else if (pkg != null && LiveStats.lastGame.value?.foregroundPackage == pkg) {
                        // Do not leave the last non-zero FPS frozen when a game pauses,
                        // stalls, or stops presenting buffers. Preserve transient read errors
                        // until the last known frame timestamp actually becomes stale.
                        val latestFrameNs = LiveStats.lastGame.value?.frameTimestampsNs?.lastOrNull()
                        val frameAgeNs = latestFrameNs?.let { (System.nanoTime() - it).coerceAtLeast(0L) }
                        if (latestFrameNs == null || (frameAgeNs != null && frameAgeNs > FRAME_STALE_AFTER_NS)) {
                            val latest = LiveStats.lastGame.value ?: current
                            LiveStats.lastGame.value = latest.copy(fps = 0.0, displayFps = 0.0)
                            updateOverlay(LiveStats.lastGame.value ?: latest)
                        }
                    }
                }
                // Keep a 50ms start-to-start target without adding another 50ms after
                // a slow dumpsys call. If the device cannot complete a read in 50ms,
                // sampling naturally runs at the fastest safe non-overlapping cadence.
                val remainingMs = FRAME_POLL_INTERVAL_MS -
                    (SystemClock.elapsedRealtime() - sampleStartedMs)
                delay(remainingMs.coerceAtLeast(1L))
            }
        }
    }

    private fun recordFrameData(
        pkg: String,
        renderedTimestampsNs: List<Long>,
        displayedTimestampsNs: List<Long>
    ) {
        if (pkg != gamePackage) return
        if (frameBaselinePending) {
            // Ignore old rolling-buffer records when a different app/game becomes foreground.
            lastReadyFrameNs = renderedTimestampsNs.lastOrNull() ?: 0L
            frameBaselinePending = false
        }
        if (displayBaselinePending && displayedTimestampsNs.size >= 2) {
            lastDisplayFrameNs = displayedTimestampsNs.last()
            displayBaselinePending = false
        }

        fun accumulateNewIntervals(
            addInterval: (Long) -> Unit,
            timestamps: List<Long>,
            last: Long
        ): Long {
            if (timestamps.size < 2) return last
            var cursor = last
            for (index in 0 until timestamps.lastIndex) {
                val first = timestamps[index]
                val second = timestamps[index + 1]
                if (second > cursor) {
                    val intervalStart = maxOf(first, cursor)
                    addInterval(second - intervalStart)
                    cursor = second
                }
            }
            return maxOf(cursor, timestamps.last())
        }

        lastReadyFrameNs = accumulateNewIntervals(frameAccumulator::addIntervalNs, renderedTimestampsNs, lastReadyFrameNs)
        lastDisplayFrameNs = accumulateNewIntervals(
            displayFrameAccumulator::addIntervalNs,
            displayedTimestampsNs,
            lastDisplayFrameNs
        )
    }

    private fun isGameApplication(pkg: String): Boolean = gameCategoryCache.getOrPut(pkg) {
        runCatching {
            packageManager.getApplicationInfo(pkg, 0).category == ApplicationInfo.CATEGORY_GAME
        }.getOrDefault(false)
    }

    private fun record(snap: TelemetrySnapshot, profiles: Map<String, GameProfile>) {
        val pkg = snap.foregroundPackage ?: return
        // With profiles, only those games with recording on; otherwise any other app.
        val wanted = pkg != packageName && (profiles[pkg]?.autoRecord ?: isGameApplication(pkg))
        if (pkg != gamePackage || !wanted) {
            saveSession()
            gamePackage = if (wanted) pkg else null
            frameAccumulator.reset()
            displayFrameAccumulator.reset()
            frameBaselinePending = wanted
            displayBaselinePending = wanted
            wattSum = 0.0
            wattSampleCount = 0L
            throttleDetector.reset()
            throttleActive = false
            startLevel = snap.batteryLevelPct
            endLevel = startLevel
            throttleCount = 0
            maxTemperatureC = null
            startMs = System.currentTimeMillis()
            if (wanted) updateMaxTemperature(snap)
            LiveStats.history.value = emptyList()
            lastReadyFrameNs = 0L
            lastDisplayFrameNs = 0L
            return
        }
        endLevel = snap.batteryLevelPct ?: endLevel
        updateMaxTemperature(snap)
        val ma = snap.batteryCurrentMa
        val v = snap.batteryVoltageV
        if (ma != null && v != null) { wattSum += abs(ma) * v / 1000.0; wattSampleCount++ }
    }

    private fun updateMaxTemperature(snap: TelemetrySnapshot) {
        val values = listOf(
            Thermals.cpu(snap.thermalZonesC),
            Thermals.gpu(snap.thermalZonesC),
            Thermals.soc(snap.thermalZonesC),
            snap.batteryTempC
        ).filterNotNull().filter { it > 0f && it < 150f }
        val hottest = values.maxOrNull() ?: return
        maxTemperatureC = maxOf(maxTemperatureC ?: hottest, hottest)
    }

    private fun saveSession() {
        val stats = frameAccumulator.snapshot() ?: return
        val pkg = gamePackage ?: return
        val duration = System.currentTimeMillis() - startMs
        val drain = BatteryDrainCalculator.computeFromTotals(startLevel, endLevel, duration, wattSum, wattSampleCount)
        SessionStore.saveSession(
            this,
            SessionRecord(
                id = startMs.toString(), packageName = pkg, startTimeMs = startMs,
                durationMs = duration,
                avgFps = stats.avgFps, avgDisplayFps = displayFrameAccumulator.snapshotFps(),
                onePercentLow = stats.onePercentLowFps,
                stutters = stats.stutterCount, throttleCount = throttleCount,
                drainPctPerHour = drain.percentPerHour, avgWatts = drain.avgWatts,
                zeroPointOnePercentLow = stats.zeroPointOnePercentLowFps,
                maxTemperatureC = maxTemperatureC?.toDouble()
            )
        )
        LastSessionWidgetProvider.refresh(this)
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
                .setSmallIcon(R.drawable.ic_stat_wire)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("FPSWire active")
                .setContentText("Monitoring FPS and hardware telemetry")
                .setSmallIcon(R.drawable.ic_stat_wire)
                .build()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        fallback?.stop()
        LiveStats.running.value = false
        LiveStats.backend.value = "Stopped"
        LiveStats.deviceTelemetry.value = null
        LiveStats.lastGame.value = null
        LiveStats.history.value = emptyList()
        runCatching { saveSession() }
        if (::overlayView.isInitialized && overlayView.isAttachedToWindow) {
            runCatching { windowManager.removeView(overlayView) }
        }
        overlayParams = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "fpswire_overlay_channel"
        private const val NOTIF_ID = 1001
        private const val HARDWARE_POLL_INTERVAL_MS = 500L
        // Target 20 Hz sampling. SurfaceFlinger exposes a rolling 128-frame history,
        // so each poll can safely consume all frames since the previous sample.
        private const val FRAME_POLL_INTERVAL_MS = 50L
        private const val LIVE_FPS_WINDOW_NS = 500_000_000L
        private const val FRAME_STALE_AFTER_NS = 500_000_000L
    }
}
