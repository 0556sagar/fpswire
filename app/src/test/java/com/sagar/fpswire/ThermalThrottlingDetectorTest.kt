package com.sagar.fpswire

import com.sagar.fpswire.domain.metrics.ThermalThrottlingDetector
import com.sagar.fpswire.domain.metrics.ThrottleSample
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ThermalThrottlingDetectorTest {
    @Test
    fun detectsThrottleWhenTempRisesAndFpsDrops() {
        val detector = ThermalThrottlingDetector()
        assertNull(detector.evaluate(ThrottleSample(1000L, fps = 60.0, maxTempC = 38.0f, maxCpuClockKhz = 2600000L)))
        val event = detector.evaluate(ThrottleSample(5000L, fps = 45.0, maxTempC = 43.0f, maxCpuClockKhz = 2000000L))
        assertNotNull(event)
    }

    @Test
    fun ignoresStablePerformance() {
        val detector = ThermalThrottlingDetector()
        detector.evaluate(ThrottleSample(1000L, fps = 60.0, maxTempC = 38.0f, maxCpuClockKhz = 2600000L))
        val event = detector.evaluate(ThrottleSample(5000L, fps = 59.0, maxTempC = 38.5f, maxCpuClockKhz = 2600000L))
        assertNull(event)
    }
}
