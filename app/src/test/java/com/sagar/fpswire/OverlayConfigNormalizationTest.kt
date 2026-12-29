package com.sagar.fpswire

import com.sagar.fpswire.overlay.Metric
import com.sagar.fpswire.overlay.OverlayConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayConfigNormalizationTest {
    @Test
    fun emptyOrInvalidMetricOrderFallsBackToSafeDefaults() {
        val expected = linkedSetOf(Metric.FPS, Metric.CPU_TEMP, Metric.GPU_TEMP)
        assertEquals(expected, OverlayConfig.normalizeMetrics(null))
        assertEquals(expected, OverlayConfig.normalizeMetrics(""))
        assertEquals(expected, OverlayConfig.normalizeMetrics("UNKNOWN,INVALID"))
    }

    @Test
    fun validMetricOrderIsPreserved() {
        assertEquals(
            linkedSetOf(Metric.GPU_LOAD, Metric.DISPLAY_FPS, Metric.RAM),
            OverlayConfig.normalizeMetrics("GPU_LOAD,DISPLAY_FPS,RAM")
        )
    }
}