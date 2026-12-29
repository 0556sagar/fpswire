package com.sagar.fpswire.data.telemetry

import com.sagar.fpswire.data.root.RootShellManager

enum class SfMethod { LATENCY, TIMESTATS }

data class SurfaceFlingerFrameData(
    val method: SfMethod,
    // actualPresentTime: when the frame became visible on the display.
    val frameTimestampsNs: List<Long>,
    val estimatedFps: Double?,
    // frameReadyTime: when GPU/render work completed and the frame became ready.
    val frameReadyTimestampsNs: List<Long> = emptyList()
)

object SurfaceFlingerFpsParser {
    private val whitespace = Regex("\\s+")
    private const val MAX_VALID_TIMESTAMP = Long.MAX_VALUE / 2

    fun parseLatencyOutput(lines: List<String>): SurfaceFlingerFrameData {
        val actualPresent = mutableListOf<Long>()
        val frameReady = mutableListOf<Long>()

        for (line in lines) {
            val parts = line.trim().split(whitespace)
            if (parts.size != 3) continue

            val actual = parts[1].toLongOrNull()
            if (actual != null && actual in 1L..MAX_VALID_TIMESTAMP) actualPresent.add(actual)

            val ready = parts[2].toLongOrNull()
            if (ready != null && ready in 1L..MAX_VALID_TIMESTAMP) frameReady.add(ready)
        }

        val presented = actualPresent.distinct().sorted()
        val ready = frameReady.distinct().sorted()
        // Column 2 is SurfaceFlinger actual-present time. Use it for the user-visible
        // FPS value; column 3 is frame-ready timing and can precede actual display.
        val fps = estimateFps(presented)

        return SurfaceFlingerFrameData(
            method = SfMethod.LATENCY,
            frameTimestampsNs = presented,
            estimatedFps = fps,
            frameReadyTimestampsNs = ready
        )
    }

    private fun estimateFps(timestamps: List<Long>): Double? {
        if (timestamps.size < 2) return null
        val spanNs = timestamps.last() - timestamps.first()
        if (spanNs <= 0L) return null
        return (timestamps.size - 1) * 1_000_000_000.0 / spanNs.toDouble()
    }

    fun parseTimeStatsOutput(lines: List<String>): SurfaceFlingerFrameData {
        var latestFps: Double? = null
        val fpsRegex = Regex("averageFPS\\s*=\\s*([0-9]+(?:\\.[0-9]+)?)")
        for (line in lines) {
            val match = fpsRegex.find(line) ?: continue
            match.groupValues[1].toDoubleOrNull()?.let { latestFps = it }
        }
        return SurfaceFlingerFrameData(
            method = SfMethod.TIMESTATS,
            frameTimestampsNs = emptyList(),
            estimatedFps = latestFps
        )
    }

    /** Android 14+ wraps names as RequestedLayerState{name parentId=..}. */
    fun pickLayer(lines: List<String>, packageName: String?): String? {
        val names = lines.map {
            it.trim().removePrefix("RequestedLayerState{")
                .substringBefore(" parentId=").substringBefore(" relativeParentId=").removeSuffix("}")
        }
        val own = if (packageName == null) names else names.filter { it.contains(packageName) }
        return own.lastOrNull { it.contains("SurfaceView") && it.contains("BLAST") }
            ?: own.lastOrNull { it.contains("SurfaceView") || it.contains("BLAST") }
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    suspend fun getActiveLayer(packageName: String? = null): String? =
        pickLayer(
            RootShellManager.exec("dumpsys SurfaceFlinger --list", reportExitFailure = true),
            packageName
        )

    suspend fun readFps(method: SfMethod = SfMethod.LATENCY, layer: String? = null, packageName: String? = null): SurfaceFlingerFrameData {
        return when (method) {
            SfMethod.LATENCY -> {
                val targetLayer = layer ?: getActiveLayer(packageName) ?: return SurfaceFlingerFrameData(method, emptyList(), null)
                val out = RootShellManager.exec(
                    "dumpsys SurfaceFlinger --latency ${shellQuote(targetLayer)}",
                    reportExitFailure = true
                )
                parseLatencyOutput(out)
            }
            SfMethod.TIMESTATS -> {
                val out = RootShellManager.exec("dumpsys SurfaceFlinger --timestats -dump", reportExitFailure = true)
                parseTimeStatsOutput(out)
            }
        }
    }
}
