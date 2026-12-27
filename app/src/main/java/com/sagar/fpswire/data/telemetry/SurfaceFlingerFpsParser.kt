package com.sagar.fpswire.data.telemetry

import com.sagar.fpswire.data.root.RootShellManager

enum class SfMethod { LATENCY, TIMESTATS }

data class SurfaceFlingerFrameData(
    val method: SfMethod,
    val frameTimestampsNs: List<Long>,
    val estimatedFps: Double?
)

object SurfaceFlingerFpsParser {
    private const val MAX_VALID_TIMESTAMP = Long.MAX_VALUE / 2

    fun parseLatencyOutput(lines: List<String>): SurfaceFlingerFrameData {
        val timestamps = mutableListOf<Long>()
        for (line in lines) {
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size == 3) {
                val actualPresent = parts[1].toLongOrNull() ?: continue
                if (actualPresent in 1L..MAX_VALID_TIMESTAMP) {
                    timestamps.add(actualPresent)
                }
            }
        }
        val sorted = timestamps.distinct().sorted()
        val fps = if (sorted.size >= 2) {
            val spanSec = (sorted.last() - sorted.first()) / 1_000_000_000.0
            if (spanSec > 0.0) (sorted.size - 1) / spanSec else null
        } else null

        return SurfaceFlingerFrameData(
            method = SfMethod.LATENCY,
            frameTimestampsNs = sorted,
            estimatedFps = fps
        )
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

    suspend fun getActiveLayer(packageName: String? = null): String? =
        pickLayer(RootShellManager.exec("dumpsys SurfaceFlinger --list"), packageName)

    suspend fun readFps(method: SfMethod = SfMethod.LATENCY, layer: String? = null, packageName: String? = null): SurfaceFlingerFrameData {
        return when (method) {
            SfMethod.LATENCY -> {
                val targetLayer = layer ?: getActiveLayer(packageName) ?: return SurfaceFlingerFrameData(method, emptyList(), null)
                val out = RootShellManager.exec("dumpsys SurfaceFlinger --latency \"$targetLayer\"")
                parseLatencyOutput(out)
            }
            SfMethod.TIMESTATS -> {
                val out = RootShellManager.exec("dumpsys SurfaceFlinger --timestats -dump")
                parseTimeStatsOutput(out)
            }
        }
    }
}
