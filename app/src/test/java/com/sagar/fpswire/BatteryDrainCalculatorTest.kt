package com.sagar.fpswire

import com.sagar.fpswire.domain.metrics.BatteryDrainCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BatteryDrainCalculatorTest {
 
    @Test
    fun ignoresInvalidPowerSamples() {
        val res = BatteryDrainCalculator.compute(
            startLevelPct = 80,
            endLevelPct = 70,
            durationMs = 1_800_000L,
            powerSamplesWatts = listOf(3.0, Double.NaN, -1.0, Double.POSITIVE_INFINITY, 5.0)
        )
        assertEquals(4.0, res.avgWatts!!, 0.01)
    }

    @Test
    fun computesPercentPerHourAndAverageWatts() {
        val res = BatteryDrainCalculator.compute(
            startLevelPct = 80,
            endLevelPct = 70,
            durationMs = 1_800_000L, // 30 minutes
            powerSamplesWatts = listOf(3.0, 4.0, 5.0)
        )
        assertNotNull(res.percentPerHour)
        assertEquals(20.0, res.percentPerHour!!, 0.01)
        assertEquals(4.0, res.avgWatts!!, 0.01)
    }
}
