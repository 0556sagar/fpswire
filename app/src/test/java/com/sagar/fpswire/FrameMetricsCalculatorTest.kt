package com.sagar.fpswire

import com.sagar.fpswire.domain.metrics.FrameMetricsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class FrameMetricsCalculatorTest {
    @Test
    fun calculatesAverageAndStutters() {
        val timestamps = mutableListOf(0L)
        repeat(99) { timestamps.add(timestamps.last() + 16_666_667L) }
        timestamps.add(timestamps.last() + 50_000_000L)

        val stats = FrameMetricsCalculator.compute(timestamps)
        assertNotNull(stats)
        assertEquals(1, stats!!.stutterCount)
        assertEquals(60.0, stats.avgFps, 2.5)
        assertEquals(20.0, stats.onePercentLowFps!!, 0.5)
    }
}
