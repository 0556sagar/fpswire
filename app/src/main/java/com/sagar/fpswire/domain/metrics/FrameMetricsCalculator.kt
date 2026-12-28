package com.sagar.fpswire.domain.metrics

import kotlin.math.ceil
import kotlin.math.min

data class FrameStats(
    val avgFps: Double,
    val onePercentLowFps: Double,
    val zeroPointOnePercentLowFps: Double,
    val stutterCount: Int
)

/**
 * Bounded-memory accumulator for a full gaming session.
 *
 * Exact total frame time and stutter counts are retained. Percentile frame-time
 * buckets are 0.1 ms wide, keeping memory fixed at about 160 KB regardless of
 * how long a session runs. The live rolling-window calculator below remains exact.
 */
class FrameTimeAccumulator(
    private val stutterThresholdNs: Long = 33_330_000L,
    private val maxFrameIntervalNs: Long = 1_000_000_000L,
    private val bucketWidthNs: Long = 100_000L
) {
    private val bucketCount = (maxFrameIntervalNs / bucketWidthNs).toInt() + 1
    private val bucketCounts = LongArray(bucketCount)
    private val bucketSumsNs = LongArray(bucketCount)

    var frameCount: Long = 0L
        private set
    var totalFrameTimeNs: Long = 0L
        private set
    var stutterCount: Long = 0L
        private set

    fun addIntervalNs(intervalNs: Long) {
        if (intervalNs <= 0L || intervalNs > maxFrameIntervalNs) return

        val bucket = ((intervalNs - 1L) / bucketWidthNs)
            .toInt()
            .coerceIn(0, bucketCount - 1)

        bucketCounts[bucket]++
        bucketSumsNs[bucket] += intervalNs
        frameCount++
        totalFrameTimeNs += intervalNs
        if (intervalNs >= stutterThresholdNs) stutterCount++
    }

    fun snapshot(): FrameStats? {
        if (frameCount == 0L || totalFrameTimeNs <= 0L) return null
        return FrameStats(
            avgFps = frameCount.toDouble() * 1_000_000_000.0 / totalFrameTimeNs,
            onePercentLowFps = slowestFractionFps(0.01),
            zeroPointOnePercentLowFps = slowestFractionFps(0.001),
            stutterCount = stutterCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        )
    }

    private fun slowestFractionFps(fraction: Double): Double {
        var remaining = ceil(frameCount * fraction).toLong().coerceAtLeast(1L)
        val targetCount = remaining
        var selectedTimeNs = 0.0

        for (bucket in bucketCounts.indices.reversed()) {
            if (remaining == 0L) break
            val available = bucketCounts[bucket]
            if (available == 0L) continue

            val take = min(available, remaining)
            // For a partially selected bucket, use that bucket's observed mean interval.
            selectedTimeNs += (bucketSumsNs[bucket].toDouble() / available) * take
            remaining -= take
        }

        return if (selectedTimeNs > 0.0) {
            targetCount.toDouble() * 1_000_000_000.0 / selectedTimeNs
        } else {
            0.0
        }
    }

    fun reset() {
        bucketCounts.fill(0L)
        bucketSumsNs.fill(0L)
        frameCount = 0L
        totalFrameTimeNs = 0L
        stutterCount = 0L
    }
}

object FrameMetricsCalculator {
    /**
     * Calculates a rolling displayed-frame rate from SurfaceFlinger's actual
     * presentation timestamps. Intervals over one second are discarded as
     * telemetry gaps rather than being treated as a single rendered frame.
     */
    fun compute(frameTimestampsNs: List<Long>, stutterThresholdMs: Double = 33.33): FrameStats? {
        if (frameTimestampsNs.size < 2) return null

        val accumulator = FrameTimeAccumulator(
            stutterThresholdNs = (stutterThresholdMs * 1_000_000.0).toLong()
        )
        frameTimestampsNs.zipWithNext { first, second ->
            if (second > first) accumulator.addIntervalNs(second - first)
        }
        return accumulator.snapshot()
    }
}
