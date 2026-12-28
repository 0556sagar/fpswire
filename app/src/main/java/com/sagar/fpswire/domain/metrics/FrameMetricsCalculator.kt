package com.sagar.fpswire.domain.metrics

import kotlin.math.ceil
import kotlin.math.min

data class FrameStats(
    val avgFps: Double,
    val onePercentLowFps: Double?,
    val zeroPointOnePercentLowFps: Double?,
    val stutterCount: Int
)

/**
 * Fixed-memory accumulator for a full session.
 *
 * Average frame time and stutters are exact. Slow-frame percentiles use 10 µs
 * buckets (0.01 ms) to keep the estimate precise without retaining every frame.
 * The two arrays have a fixed size; memory does not grow with session duration.
 */
class FrameTimeAccumulator(
    private val stutterThresholdNs: Long = 33_330_000L,
    private val maxFrameIntervalNs: Long = 1_000_000_000L,
    private val bucketWidthNs: Long = 10_000L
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
            onePercentLowFps = if (frameCount >= 100L) slowestFractionFps(0.01) else null,
            zeroPointOnePercentLowFps = if (frameCount >= 1_000L) slowestFractionFps(0.001) else null,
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
            // Use the exact mean interval for frames within the boundary bucket.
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

/** Small constant-memory counter for mean display-present FPS only. */
class FrameRateAccumulator(
    private val maxFrameIntervalNs: Long = 1_000_000_000L
) {
    var frameCount: Long = 0L
        private set
    var totalFrameTimeNs: Long = 0L
        private set

    fun addIntervalNs(intervalNs: Long) {
        if (intervalNs <= 0L || intervalNs > maxFrameIntervalNs) return
        frameCount++
        totalFrameTimeNs += intervalNs
    }

    fun snapshotFps(): Double? =
        if (frameCount > 0L && totalFrameTimeNs > 0L) {
            frameCount.toDouble() * 1_000_000_000.0 / totalFrameTimeNs
        } else null

    fun reset() {
        frameCount = 0L
        totalFrameTimeNs = 0L
    }
}

object FrameMetricsCalculator {
    /**
     * Exact rolling-window statistics for the small SurfaceFlinger frame buffer.
     * Does not allocate the long-session histogram on every 450 ms live sample.
     */
    fun compute(frameTimestampsNs: List<Long>): FrameStats? {
        if (frameTimestampsNs.size < 2) return null

        val intervals = ArrayList<Long>(frameTimestampsNs.size - 1)
        var totalNs = 0L
        var stutters = 0

        frameTimestampsNs.zipWithNext { first, second ->
            val interval = second - first
            if (interval in 1L..1_000_000_000L) {
                intervals.add(interval)
                totalNs += interval
                if (interval >= 33_330_000L) stutters++
            }
        }
        if (intervals.isEmpty() || totalNs <= 0L) return null

        val sortedSlowest = intervals.sortedDescending()
        fun percentileLow(fraction: Double): Double? {
            if (sortedSlowest.size < ceil(1.0 / fraction).toInt()) return null
            val count = ceil(sortedSlowest.size * fraction).toInt().coerceAtLeast(1)
            val selectedTime = sortedSlowest.take(count).sumOf { it.toDouble() }
            return if (selectedTime > 0.0) count * 1_000_000_000.0 / selectedTime else null
        }

        return FrameStats(
            avgFps = intervals.size.toDouble() * 1_000_000_000.0 / totalNs,
            onePercentLowFps = percentileLow(0.01),
            zeroPointOnePercentLowFps = percentileLow(0.001),
            stutterCount = stutters
        )
    }
}
