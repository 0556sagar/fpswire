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
    /** Average FPS over the most recent window, falling back to all available samples at startup. */
    fun recentAverageFps(frameTimestampsNs: List<Long>, windowNs: Long = 1_000_000_000L): Double? {
        if (frameTimestampsNs.size < 2 || windowNs <= 0L) return null
        val latest = frameTimestampsNs.last()
        val cutoff = latest - windowNs
        var firstIndex = frameTimestampsNs.indexOfFirst { it >= cutoff }
        if (firstIndex < 0) firstIndex = 0
        if (frameTimestampsNs.size - firstIndex < 2) firstIndex = 0
        val first = frameTimestampsNs[firstIndex]
        val span = latest - first
        if (span <= 0L) return null
        return (frameTimestampsNs.size - firstIndex - 1) * 1_000_000_000.0 / span.toDouble()
    }

    /**
     * Exact rolling-window statistics for the small SurfaceFlinger frame buffer.
     * Uses a primitive LongArray and an in-place sort; it does not allocate the
     * long-session histogram on every 450 ms live sample.
     */
    fun compute(frameTimestampsNs: List<Long>): FrameStats? {
        if (frameTimestampsNs.size < 2) return null

        val intervals = LongArray(frameTimestampsNs.size - 1)
        var count = 0
        var totalNs = 0L
        var stutters = 0

        for (index in 0 until frameTimestampsNs.lastIndex) {
            val first = frameTimestampsNs[index]
            val second = frameTimestampsNs[index + 1]
            val interval = second - first
            if (interval in 1L..1_000_000_000L) {
                intervals[count++] = interval
                totalNs += interval
                if (interval >= 33_330_000L) stutters++
            }
        }
        if (count == 0 || totalNs <= 0L) return null

        java.util.Arrays.sort(intervals, 0, count)

        fun percentileLow(fraction: Double): Double? {
            if (count < ceil(1.0 / fraction).toInt()) return null
            val selectedCount = ceil(count * fraction).toInt().coerceAtLeast(1)
            var selectedTimeNs = 0L
            for (offset in 0 until selectedCount) {
                selectedTimeNs += intervals[count - 1 - offset]
            }
            return if (selectedTimeNs > 0L) {
                selectedCount.toDouble() * 1_000_000_000.0 / selectedTimeNs
            } else null
        }

        return FrameStats(
            avgFps = count.toDouble() * 1_000_000_000.0 / totalNs,
            onePercentLowFps = percentileLow(0.01),
            zeroPointOnePercentLowFps = percentileLow(0.001),
            stutterCount = stutters
        )
    }
}
