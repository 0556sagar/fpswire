package com.sagar.fpswire.domain.metrics

data class FrameStats(
    val avgFps: Double,
    val onePercentLowFps: Double,
    val zeroPointOnePercentLowFps: Double,
    val stutterCount: Int
)

object FrameMetricsCalculator {
    fun compute(frameTimestampsNs: List<Long>, stutterThresholdMs: Double = 33.33): FrameStats? {
        if (frameTimestampsNs.size < 2) return null
        val deltasMs = frameTimestampsNs.zipWithNext { a, b -> (b - a) / 1_000_000.0 }
            .filter { it > 0.0 }
        if (deltasMs.isEmpty()) return null

        val sortedDesc = deltasMs.sortedDescending()
        val avgFrameMs = deltasMs.average()
        val p99FrameMs = sortedDesc[(sortedDesc.size * 0.01).toInt().coerceIn(0, sortedDesc.lastIndex)]
        val p999FrameMs = sortedDesc[(sortedDesc.size * 0.001).toInt().coerceIn(0, sortedDesc.lastIndex)]
        val stutters = deltasMs.count { it >= stutterThresholdMs }

        return FrameStats(
            avgFps = 1000.0 / avgFrameMs,
            onePercentLowFps = 1000.0 / p99FrameMs,
            zeroPointOnePercentLowFps = 1000.0 / p999FrameMs,
            stutterCount = stutters
        )
    }
}
