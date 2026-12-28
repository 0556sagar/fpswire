package com.sagar.fpswire.data.telemetry

import com.sagar.fpswire.domain.metrics.FrameMetricsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class HighRefreshRateFpsTest {
    private fun timestamps(rate: Int, count: Int = 128): List<Long> {
        val intervalNs = 1_000_000_000L / rate
        return (0 until count).map { it.toLong() * intervalNs }
    }

    @Test
    fun surfaceFlingerParserMeasures185FpsWithoutClamping() {
        val lines = timestamps(185).map { "0 $it 0" }
        val parsed = SurfaceFlingerFpsParser.parseLatencyOutput(lines)

        assertNotNull(parsed.estimatedFps)
        assertEquals(185.0, parsed.estimatedFps!!, 0.02)
    }

    @Test
    fun frameMetricsKeepRatesAbove185Fps() {
        val frameTimes = timestamps(240)
        val stats = FrameMetricsCalculator.compute(frameTimes)

        assertNotNull(stats)
        assertEquals(240.0, stats!!.avgFps, 0.02)
    }

    @Test
    fun distinguishes185RenderReadyFramesFrom120DisplayedFrames() {
        val lines = (0 until 128).map { index ->
            val displayedNs = index.toLong() * (1_000_000_000L / 120L)
            val readyNs = index.toLong() * (1_000_000_000L / 185L)
            "0 $displayedNs $readyNs"
        }

        val parsed = SurfaceFlingerFpsParser.parseLatencyOutput(lines)
        val renderStats = FrameMetricsCalculator.compute(parsed.frameReadyTimestampsNs)
        val displayStats = FrameMetricsCalculator.compute(parsed.frameTimestampsNs)

        assertEquals(185.0, renderStats!!.avgFps, 0.02)
        assertEquals(120.0, displayStats!!.avgFps, 0.02)
    }

    @Test
    fun parserIgnoresZeroAndInvalidLatencyRows() {
        val rows = listOf(
            "0 0 0",
            "bad timestamp row",
            "0 5405405 0",
            "0 10810810 0",
            "0 16216215 0"
        )

        val parsed = SurfaceFlingerFpsParser.parseLatencyOutput(rows)

        assertEquals(3, parsed.frameTimestampsNs.size)
        assertNotNull(parsed.estimatedFps)
        assertEquals(185.0, parsed.estimatedFps!!, 0.02)
    }
}
