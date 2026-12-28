package com.sagar.fpswire.data.telemetry

import android.os.SystemClock
import com.sagar.fpswire.data.root.RootShellManager
import com.sagar.fpswire.domain.metrics.FrameMetricsCalculator
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RootMetricSource(
    private val sfMethod: SfMethod = SfMethod.LATENCY
) : MetricSource {
    private var timeStatsOn = false

    private suspend fun timeStatsFps(pkg: String): Double? {
        if (!timeStatsOn) {
            RootShellManager.exec("dumpsys SurfaceFlinger --timestats -enable")
            timeStatsOn = true
            return null
        }
        val dump = RootShellManager.exec("dumpsys SurfaceFlinger --timestats -dump").joinToString("\n")
        RootShellManager.exec("dumpsys SurfaceFlinger --timestats -clear")
        val block = dump.split("layerName = ").drop(1)
            .lastOrNull { pkg in it.substringBefore('\n') } ?: return null
        return SurfaceFlingerFpsParser.parseTimeStatsOutput(block.lines()).estimatedFps
    }

    private var cachedPaths: ProbedPaths? = null
    // --latency returns a rolling frame-timestamp buffer. Cache the game layer
    // instead of running "dumpsys SurfaceFlinger --list" on every poll.
    private val frameReadMutex = Mutex()
    private var cachedLayerPackage: String? = null
    private var cachedLayerName: String? = null
    private var lastLayerProbeMs = 0L

    private suspend fun readSurfaceFlinger(pkg: String?): SurfaceFlingerFrameData = frameReadMutex.withLock {
        if (sfMethod != SfMethod.LATENCY) {
            return@withLock SurfaceFlingerFpsParser.readFps(sfMethod, packageName = pkg)
        }
        val now = SystemClock.elapsedRealtime()
        val layerChangedApp = cachedLayerPackage != pkg
        val missingLayerRetryDue = cachedLayerName == null && now - lastLayerProbeMs >= 3_000L
        val regularRefreshDue = cachedLayerName != null && now - lastLayerProbeMs >= 15_000L
        if (layerChangedApp || missingLayerRetryDue || regularRefreshDue) {
            cachedLayerName = SurfaceFlingerFpsParser.getActiveLayer(pkg)
            cachedLayerPackage = pkg
            lastLayerProbeMs = now
        }
        // Do not call readFps with a null layer: it would re-run --list again.
        val target = cachedLayerName
            ?: return@withLock SurfaceFlingerFrameData(sfMethod, emptyList(), null)

        var data = SurfaceFlingerFpsParser.readFps(sfMethod, layer = target, packageName = pkg)
        // A game can recreate its SurfaceView when switching graphics modes or rotating.
        // Retry layer discovery at a bounded rate if the cached layer stops producing frames.
        if (data.frameTimestampsNs.isEmpty() && now - lastLayerProbeMs >= 2_000L) {
            val refreshed = SurfaceFlingerFpsParser.getActiveLayer(pkg)
            lastLayerProbeMs = now
            if (refreshed != cachedLayerName) {
                cachedLayerName = refreshed
                cachedLayerPackage = pkg
                data = if (refreshed == null) {
                    SurfaceFlingerFrameData(sfMethod, emptyList(), null)
                } else {
                    SurfaceFlingerFpsParser.readFps(sfMethod, layer = refreshed, packageName = pkg)
                }
            }
        }
        data
    }
    private val apiCache = mutableMapOf<String, String>()

    private suspend fun graphicsApi(pkg: String): String? = apiCache[pkg] ?: (
        GraphicsApiParser.fromGpuDump(RootShellManager.exec("dumpsys gpu").joinToString("\n"), pkg)
            ?: GraphicsApiParser.fromGfxInfo(
                RootShellManager.exec("dumpsys gfxinfo $pkg | grep Pipeline").joinToString("\n")
            )
        )?.also { apiCache[pkg] = it }

    override suspend fun probePaths(): ProbedPaths {
        cachedPaths?.let { return it }

        val candidatesGpuFreq = listOf(
            "/proc/gpufreqv2/gpufreq_status",
            "/proc/gpufreq/gpufreq_opp_dump",
            "/sys/class/kgsl/kgsl-3d0/gpuclk"
        )
        val candidatesGpuLoad = listOf(
            "/sys/kernel/ged/hal/gpu_utilization",
            "/sys/class/kgsl/kgsl-3d0/gpubusy"
        )

        val gpuFreq = candidatesGpuFreq.firstOrNull { RootShellManager.readFile(it) != null }
        val gpuLoad = candidatesGpuLoad.firstOrNull { RootShellManager.readFile(it) != null }

        val thermalOut = RootShellManager.exec(
            "for z in /sys/class/thermal/thermal_zone*; do echo \"\$z:\$(cat \$z/type 2>/dev/null)\"; done"
        )
        val thermals = mutableMapOf<String, String>()
        for (line in thermalOut) {
            val idx = line.indexOf(':')
            if (idx > 0) {
                val path = line.substring(0, idx).trim()
                val type = line.substring(idx + 1).trim().ifEmpty { path.substringAfterLast('/') }
                thermals[type] = "$path/temp"
            }
        }

        return ProbedPaths(gpuFreq, gpuLoad, thermals).also { cachedPaths = it }
    }

    suspend fun readFrameData(packageName: String?): SurfaceFlingerFrameData = readSurfaceFlinger(packageName)

    override suspend fun readSnapshot(): TelemetrySnapshot {
        val paths = probePaths()

        val clocks = mutableMapOf<Int, Long>()
        val governors = mutableMapOf<Int, String>()
        val cpuLines = RootShellManager.exec(
            "for c in /sys/devices/system/cpu/cpu[0-9]*; do " +
                "echo \"\$(basename \$c)|\$(cat \$c/cpufreq/scaling_cur_freq 2>/dev/null)|\$(cat \$c/cpufreq/scaling_governor 2>/dev/null)\"; " +
                "done"
        )
        for (line in cpuLines) {
            val parts = line.split("|")
            val core = parts.getOrNull(0)?.removePrefix("cpu")?.toIntOrNull() ?: continue
            parts.getOrNull(1)?.toLongOrNull()?.let { clocks[core] = it }
            parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.let { governors[core] = it }
        }

        val thermals = mutableMapOf<String, Float>()
        for ((name, path) in paths.thermalZonePaths) {
            val raw = RootShellManager.readFile(path)?.toFloatOrNull() ?: continue
            thermals[name] = if (raw > 1000f) raw / 1000f else raw
        }

        val currentMa = RootShellManager.readFile("/sys/class/power_supply/battery/current_now")
            ?.toFloatOrNull()?.let { it / 1000f }
        val voltageV = RootShellManager.readFile("/sys/class/power_supply/battery/voltage_now")
            ?.toFloatOrNull()?.let { it / 1_000_000f }
        val batteryTemp = RootShellManager.readFile("/sys/class/power_supply/battery/temp")
            ?.toFloatOrNull()?.let { it / 10f }
        val batteryPct = RootShellManager.readFile("/sys/class/power_supply/battery/capacity")
            ?.toIntOrNull()

        val gpuLoad = paths.gpuLoadPath?.let { path ->
            val parts = RootShellManager.readFile(path)?.split(Regex("\\s+")).orEmpty()
            val first = parts.firstOrNull()?.toLongOrNull()
            if (path.endsWith("gpubusy")) {
                // KGSL reports "busy total"
                val total = parts.getOrNull(1)?.toLongOrNull()
                if (first != null && total != null && total > 0) (first * 100 / total).toInt() else null
            } else first?.toInt()
        }

        val mem = RootShellManager.exec("cat /proc/meminfo").associate { line ->
            line.substringBefore(':') to line.substringAfter(':').trim().substringBefore(' ').toLongOrNull()
        }
        val ramTotal = mem["MemTotal"]?.div(1024)
        val ramFree = mem["MemAvailable"]?.div(1024)

        val foreground = RootShellManager
            .exec("dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity'")
            .firstOrNull()?.let { Regex(" ([A-Za-z0-9_.]+)/").find(it)?.groupValues?.get(1) }

        val sfData = readSurfaceFlinger(foreground)
        val stats = FrameMetricsCalculator.compute(sfData.frameTimestampsNs)

        return TelemetrySnapshot(
            timestampNs = System.nanoTime(),
            fps = stats?.avgFps ?: sfData.estimatedFps ?: foreground?.let { timeStatsFps(it) },
            onePercentLowFps = stats?.onePercentLowFps,
            zeroPointOnePercentLowFps = stats?.zeroPointOnePercentLowFps,
            stutterCount = stats?.stutterCount ?: 0,
            cpuClocksKhz = clocks,
            cpuGovernors = governors,
            gpuClockMhz = null,
            gpuLoadPercent = gpuLoad,
            thermalZonesC = thermals,
            batteryCurrentMa = currentMa,
            batteryVoltageV = voltageV,
            batteryTempC = batteryTemp,
            batteryLevelPct = batteryPct,
            ramTotalMb = ramTotal,
            ramUsedMb = if (ramTotal != null && ramFree != null) ramTotal - ramFree else null,
            frameTimestampsNs = sfData.frameTimestampsNs,
            foregroundPackage = foreground,
            graphicsApi = foreground?.let { graphicsApi(it) }
        )
    }
}
