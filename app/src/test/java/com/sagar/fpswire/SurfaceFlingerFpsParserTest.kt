package com.sagar.fpswire

import com.sagar.fpswire.data.telemetry.SurfaceFlingerFpsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SurfaceFlingerFpsParserTest {
    @Test
    fun parsesLatencyTimestamps() {
        val lines = listOf(
            "16666666",
            "0 1000000000 0",
            "0 1016666667 0",
            "0 1033333334 0",
            "0 1050000000 0"
        )
        val data = SurfaceFlingerFpsParser.parseLatencyOutput(lines)
        assertEquals(4, data.frameTimestampsNs.size)
        assertNotNull(data.estimatedFps)
        assertEquals(60.0, data.estimatedFps!!, 1.0)
    }

    @Test
    fun estimatesFpsFromActualPresentRatherThanFrameReadyTimestamps() {
        val lines = listOf(
            "16666666",
            "0 1000000000 900000000",
            "0 1016666667 933333333",
            "0 1033333334 966666666",
            "0 1050000001 1000000000"
        )
        val data = SurfaceFlingerFpsParser.parseLatencyOutput(lines)
        assertEquals(60.0, data.estimatedFps!!, 1.0)
        assertEquals(4, data.frameReadyTimestampsNs.size)
    }

    @Test
    fun parsesTimeStatsAverageFps() {
        val lines = listOf("averageFPS = 58.75", "totalFrames = 1200")
        val data = SurfaceFlingerFpsParser.parseTimeStatsOutput(lines)
        assertNotNull(data.estimatedFps)
        assertEquals(58.75, data.estimatedFps!!, 0.01)
    }
}
