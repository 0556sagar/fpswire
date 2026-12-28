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
        assertEquals(185.0, stats.onePercentLowFps!!, 0.02)
        assertEquals(185.0, stats.zeroPointOnePercentLowFps!!, 0.02)
        assertEquals(1_000L, accumulator.frameCount)
    }

    @Test
    fun lowPercentilesWaitForEnoughSamples() {
        val accumulator = FrameTimeAccumulator()
        repeat(99) { accumulator.addIntervalNs(8_333_333L) }

        val shortWindow = accumulator.snapshot()!!
        assertEquals(null, shortWindow.onePercentLowFps)
        assertEquals(null, shortWindow.zeroPointOnePercentLowFps)

        repeat(901) { accumulator.addIntervalNs(8_333_333L) }
        val longWindow = accumulator.snapshot()!!
        assertEquals(120.0, longWindow.onePercentLowFps!!, 0.02)
        assertEquals(120.0, longWindow.zeroPointOnePercentLowFps!!, 0.02)
    }

    @Test
    fun displayRateAccumulatorUsesOnlyConstantMemoryCounters() {
        val accumulator = FrameRateAccumulator()
        repeat(1_000) { accumulator.addIntervalNs(5_405_405L) }
        assertEquals(185.0, accumulator.snapshotFps()!!, 0.02)
        accumulator.reset()
        assertNull(accumulator.snapshotFps())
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
