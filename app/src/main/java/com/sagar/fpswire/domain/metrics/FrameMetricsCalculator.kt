package com.sagar.fpswire.domain.metrics

import kotlin.math.ceil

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

        val onePercentCount = ceil(sortedDesc.size * 0.01).toInt().coerceIn(1, sortedDesc.size)
        val zeroPointOnePercentCount = ceil(sortedDesc.size * 0.001).toInt().coerceIn(1, sortedDesc.size)

        val onePercentFrameMs = sortedDesc.take(onePercentCount).average()
        val zeroPointOnePercentFrameMs = sortedDesc.take(zeroPointOnePercentCount).average()
        val stutters = deltasMs.count { it >= stutterThresholdMs }

        return FrameStats(
            avgFps = 1000.0 / avgFrameMs,
            onePercentLowFps = 1000.0 / onePercentFrameMs,
            zeroPointOnePercentLowFps = 1000.0 / zeroPointOnePercentFrameMs,
            stutterCount = stutters
        )
    }
}
