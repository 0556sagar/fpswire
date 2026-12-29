package com.sagar.fpswire.data.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GpuTelemetryParserTest {
    @Test
    fun parsesMediaTekCurrentClockInKhz() {
        assertEquals(800L, GpuTelemetryParser.clockMhz(
            "/proc/gpufreqv2/gpufreq_status",
            "current frequency = 800000 kHz"
        ))
    }

    @Test
    fun parsesKgslClockInHz() {
        assertEquals(750L, GpuTelemetryParser.clockMhz(
            "/sys/class/kgsl/kgsl-3d0/gpuclk",
            "750000000"
        ))
    }

    @Test
    fun parsesGenericDevfreqClockInHz() {
        assertEquals(900L, GpuTelemetryParser.clockMhz(
            "/sys/class/devfreq/13000000.gpu/cur_freq",
            "900000000"
        ))
    }

    @Test
    fun parsesTextualGpuUtilization() {
        assertEquals(68, GpuTelemetryParser.loadPercent(
            "/sys/kernel/ged/hal/gpu_utilization",
            "GPU utilization = 68%"
        ))
    }

    @Test
    fun parsesMaliUtilizationAsPercentage() {
        assertEquals(74, GpuTelemetryParser.loadPercent(
            "/sys/class/misc/mali0/device/utilization",
            "74"
        ))
    }

    @Test
    fun parsesKgslBusyRatio() {
        assertEquals(68, GpuTelemetryParser.loadPercent(
            "/sys/class/kgsl/kgsl-3d0/gpubusy",
            "680 1000"
        ))
    }

    @Test
    fun unknownClockUnitsRemainUnavailable() {
        assertNull(GpuTelemetryParser.clockMhz("/some/device/frequency", "800000"))
    }

    @Test
    fun invalidLoadIsNotReportedAsAValidPercentage() {
        assertNull(GpuTelemetryParser.loadPercent("/sys/kernel/ged/hal/gpu_utilization", "GPU load: 188%"))
    }
}
