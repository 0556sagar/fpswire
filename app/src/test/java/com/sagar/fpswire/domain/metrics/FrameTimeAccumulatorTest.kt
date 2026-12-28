package com.sagar.fpswire.domain.metrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameTimeAccumulatorTest {
    @Test
    fun calculates185FpsWithConstantMemoryAccumulator() {
        val accumulator = FrameTimeAccumulator()
        repeat(1_000) { accumulator.addIntervalNs(5_405_405L) }

        val stats = accumulator.snapshot()
        assertEquals(185.0, stats!!.avgFps, 0.02)
        assertEquals(185.0, stats.onePercentLowFps, 0.02)
        assertEquals(185.0, stats.zeroPointOnePercentLowFps, 0.02)
        assertEquals(1_000L, accumulator.frameCount)
    }

    @Test
    fun ignoresInvalidAndLongTelemetryGaps() {
        val accumulator = FrameTimeAccumulator()
        accumulator.addIntervalNs(5_000_000L)
        accumulator.addIntervalNs(0L)
        accumulator.addIntervalNs(-1L)
        accumulator.addIntervalNs(1_500_000_000L)
        accumulator.addIntervalNs(5_000_000L)

        val stats = accumulator.snapshot()
        assertEquals(2L, accumulator.frameCount)
        assertEquals(200.0, stats!!.avgFps, 0.02)
    }

    @Test
    fun countsStuttersWithoutKeepingEveryFrame() {
        val accumulator = FrameTimeAccumulator()
        accumulator.addIntervalNs(5_000_000L)
        accumulator.addIntervalNs(40_000_000L)
        accumulator.addIntervalNs(6_000_000L)

        val stats = accumulator.snapshot()
        assertEquals(1, stats!!.stutterCount)
    }

    @Test
    fun resetClearsSessionCounters() {
        val accumulator = FrameTimeAccumulator()
        accumulator.addIntervalNs(5_000_000L)
        accumulator.reset()

        assertEquals(0L, accumulator.frameCount)
        assertNull(accumulator.snapshot())
    }
}
