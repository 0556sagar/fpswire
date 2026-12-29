package com.sagar.fpswire.data.telemetry

import android.os.SystemClock
import com.sagar.fpswire.data.root.RootShellManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RootMetricSource(
    private val sfMethod: SfMethod = SfMethod.LATENCY
) : MetricSource {
    private var cachedPaths: ProbedPaths? = null
    private var lastPathsProbeMs = 0L
    private val pathProbeIntervalMs = 30_000L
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
        if (data.frameTimestampsNs.isEmpty() && data.frameReadyTimestampsNs.isEmpty() && now - lastLayerProbeMs >= 2_000L) {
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
    // Cache positive and negative results so unsupported devices do not run
    // repeated dumpsys GPU/gfxinfo commands every hardware polling interval.
    private val apiCache = mutableMapOf<String, String?>()
    private val apiCacheAtMs = mutableMapOf<String, Long>()
    private val negativeApiCacheTtlMs = 60_000L

    private suspend fun graphicsApi(pkg: String): String? {
        val now = SystemClock.elapsedRealtime()
        if (apiCache.containsKey(pkg)) {
            val cached = apiCache[pkg]
            val age = now - (apiCacheAtMs[pkg] ?: 0L)
            if (cached != null || age < negativeApiCacheTtlMs) return cached
        }
        val quotedPackage = shellQuote(pkg)
        val detected = GraphicsApiParser.fromGpuDump(
            RootShellManager.exec("dumpsys gpu").joinToString("\n"), pkg
        ) ?: GraphicsApiParser.fromGfxInfo(
            RootShellManager.exec("dumpsys gfxinfo $quotedPackage | grep Pipeline").joinToString("\n")
        )
        if (apiCache.size >= 32) {
            val oldest = apiCacheAtMs.minByOrNull { it.value }?.key ?: apiCache.keys.first()
            apiCache.remove(oldest)
            apiCacheAtMs.remove(oldest)
        }
        apiCache[pkg] = detected
        apiCacheAtMs[pkg] = now
        return detected
    }

    override suspend fun probePaths(): ProbedPaths {
        val now = SystemClock.elapsedRealtime()
        cachedPaths?.let { cached ->
            if (now - lastPathsProbeMs < pathProbeIntervalMs) return cached
        }

        val candidatesGpuFreq = listOf(
            // MediaTek.
            "/proc/gpufreqv2/gpufreq_status",
            "/proc/gpufreq/gpufreq_status",
            // Qualcomm KGSL.
            "/sys/class/kgsl/kgsl-3d0/gpuclk",
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
            // Generic devfreq nodes used by Mali/Exynos and other vendors.
            "/sys/class/devfreq/*gpu*/cur_freq",
            "/sys/class/devfreq/*mali*/cur_freq",
            "/sys/devices/platform/*gpu*/devfreq/*/cur_freq",
            "/sys/devices/platform/*mali*/devfreq/*/cur_freq"
        )
        val candidatesGpuLoad = listOf(
            // MediaTek GED and Qualcomm KGSL.
            "/sys/kernel/ged/hal/gpu_utilization",
            "/sys/class/kgsl/kgsl-3d0/gpubusy",
            "/sys/class/kgsl/kgsl-3d0/devfreq/gpu_busy_percentage",
            // Mali/devfreq and other vendor driver interfaces.
            "/sys/class/misc/mali0/device/utilization",
            "/sys/class/misc/mali0/device/gpu_busy",
            "/sys/class/devfreq/*gpu*/load",
            "/sys/class/devfreq/*mali*/load",
            "/sys/devices/platform/*gpu*/utilization",
            "/sys/devices/platform/*mali*/utilization"
        )

        suspend fun firstReadablePath(candidates: List<String>): String? {
            val patterns = candidates.joinToString(" ")
            val output = RootShellManager.exec(
                "for f in $patterns; do [ -r \"\$f\" ] || continue; value=\$(cat \"\$f\" 2>/dev/null); [ -n \"\$value\" ] || continue; printf '%s\\n' \"\$f\"; break; done"
            )
            return output.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
        }

        val gpuFreq = firstReadablePath(candidatesGpuFreq)
        val gpuLoad = firstReadablePath(candidatesGpuLoad)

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

        return ProbedPaths(gpuFreq, gpuLoad, thermals).also {
            cachedPaths = it
            lastPathsProbeMs = now
        }
    }

    suspend fun readFrameData(packageName: String?): SurfaceFlingerFrameData = readSurfaceFlinger(packageName)

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    override suspend fun readSnapshot(): TelemetrySnapshot {
        val paths = probePaths()
        val script = buildString {
            append(
                "for c in /sys/devices/system/cpu/cpu[0-9]*; do " +
                    "[ -d \"\$c\" ] || continue; " +
                    "printf 'CPU|%s|%s|%s\\n' \"\$(basename \"\$c\")\" " +
                    "\"\$(cat \"\$c/cpufreq/scaling_cur_freq\" 2>/dev/null)\" " +
                    "\"\$(cat \"\$c/cpufreq/scaling_governor\" 2>/dev/null)\"; " +
                    "done\n"
            )
            paths.thermalZonePaths.forEach { (name, thermalPath) ->
                append(
                    "printf 'THERMAL|%s|%s\\n' ${shellQuote(name)} " +
                        "\"\$(cat ${shellQuote(thermalPath)} 2>/dev/null)\"\n"
                )
            }
            if (paths.gpuFreqPath != null) {
                append("printf 'GPU_FREQ|%s\\n' \"\$(cat ${shellQuote(paths.gpuFreqPath)} 2>/dev/null)\"\n")
            }
            if (paths.gpuLoadPath != null) {
                append("printf 'GPU_LOAD|%s\\n' \"\$(cat ${shellQuote(paths.gpuLoadPath)} 2>/dev/null)\"\n")
            }
            append("printf 'BAT_CURRENT|%s\\n' \"\$(cat /sys/class/power_supply/battery/current_now 2>/dev/null)\"\n")
            append("printf 'BAT_VOLTAGE|%s\\n' \"\$(cat /sys/class/power_supply/battery/voltage_now 2>/dev/null)\"\n")
            append("printf 'BAT_TEMP|%s\\n' \"\$(cat /sys/class/power_supply/battery/temp 2>/dev/null)\"\n")
            append("printf 'BAT_LEVEL|%s\\n' \"\$(cat /sys/class/power_supply/battery/capacity 2>/dev/null)\"\n")
            append("grep -E '^(MemTotal|MemAvailable):' /proc/meminfo 2>/dev/null | while IFS= read -r line; do printf 'MEM|%s\\n' \"\$line\"; done\n")
            append(
                "printf 'FOREGROUND|%s\\n' " +
                    "\"\$(dumpsys activity activities 2>/dev/null | grep -m1 -E 'topResumedActivity|mResumedActivity|mFocusedActivity')\"\n"
            )
            append(
                "printf 'FOREGROUND_WINDOW|%s\\n' " +
                    "\"\$(dumpsys window 2>/dev/null | grep -m1 -E 'mCurrentFocus|mFocusedApp')\"\n"
            )
        }

        val lines = RootShellManager.exec(script, reportExitFailure = true)
        val clocks = mutableMapOf<Int, Long>()
        val governors = mutableMapOf<Int, String>()
        val thermals = mutableMapOf<String, Float>()
        val mem = mutableMapOf<String, Long>()
        var batteryCurrentMa: Float? = null
        var batteryVoltageV: Float? = null
        var batteryTempC: Float? = null
        var batteryLevelPct: Int? = null
        var gpuLoadPercent: Int? = null
        var gpuClockMhz: Long? = null
        var foreground: String? = null

        for (line in lines) {
            val parts = line.split("|", limit = 4)
            when (parts.firstOrNull()) {
                "CPU" -> {
                    val core = parts.getOrNull(1)?.removePrefix("cpu")?.toIntOrNull()
                    if (core != null) {
                        parts.getOrNull(2)?.toLongOrNull()?.let { clocks[core] = it }
                        parts.getOrNull(3)?.takeIf { it.isNotBlank() }?.let { governors[core] = it }
                    }
                }
                "THERMAL" -> {
                    val name = parts.getOrNull(1)
                    val raw = parts.getOrNull(2)?.toFloatOrNull()
                    if (name != null && raw != null) thermals[name] = if (raw > 1000f) raw / 1000f else raw
                }
                "GPU_FREQ" -> gpuClockMhz = GpuTelemetryParser.clockMhz(paths.gpuFreqPath.orEmpty(), parts.getOrNull(1))
                "GPU_LOAD" -> gpuLoadPercent = GpuTelemetryParser.loadPercent(paths.gpuLoadPath.orEmpty(), parts.getOrNull(1))
                "BAT_CURRENT" -> batteryCurrentMa = parts.getOrNull(1)?.toFloatOrNull()?.div(1000f)
                "BAT_VOLTAGE" -> batteryVoltageV = parts.getOrNull(1)?.toFloatOrNull()?.div(1_000_000f)
                "BAT_TEMP" -> batteryTempC = parts.getOrNull(1)?.toFloatOrNull()?.div(10f)
                "BAT_LEVEL" -> batteryLevelPct = parts.getOrNull(1)?.toIntOrNull()
                "MEM" -> {
                    val value = parts.getOrNull(1).orEmpty()
                    val key = value.substringBefore(":")
                    val number = value.substringAfter(":").trim().substringBefore(" ").toLongOrNull()
                    if (number != null) mem[key] = number
                }
                "FOREGROUND", "FOREGROUND_WINDOW" -> {
                    if (foreground == null) {
                        foreground = ForegroundAppParser.fromComponentLine(parts.getOrNull(1).orEmpty())
                    }
                }
            }
        }

        val ramTotal = mem["MemTotal"]?.div(1024)
        val ramAvailable = mem["MemAvailable"]?.div(1024)

        return TelemetrySnapshot(
            timestampNs = System.nanoTime(),
            // Frame timestamps are read by the dedicated high-rate sampler only.
            fps = null,
            onePercentLowFps = null,
            zeroPointOnePercentLowFps = null,
            stutterCount = 0,
            cpuClocksKhz = clocks,
            cpuGovernors = governors,
            gpuClockMhz = gpuClockMhz,
            gpuLoadPercent = gpuLoadPercent,
            thermalZonesC = thermals,
            batteryCurrentMa = batteryCurrentMa,
            batteryVoltageV = batteryVoltageV,
            batteryTempC = batteryTempC,
            batteryLevelPct = batteryLevelPct,
            ramTotalMb = ramTotal,
            ramUsedMb = if (ramTotal != null && ramAvailable != null) ramTotal - ramAvailable else null,
            frameTimestampsNs = emptyList(),
            foregroundPackage = foreground,
            graphicsApi = foreground?.let { graphicsApi(it) }
        )
    }
}
