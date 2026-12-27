package com.sagar.fpswire.domain.metrics

data class ThrottleSample(
    val timestampMs: Long,
    val fps: Double?,
    val maxTempC: Float?,
    val maxCpuClockKhz: Long?
)

data class ThrottleEvent(
    val timestampMs: Long,
    val reason: String,
    val fpsBefore: Double,
    val fpsAfter: Double,
    val tempDeltaC: Float?,
    val clockDropPercent: Float?
)

class ThermalThrottlingDetector(
    private val minFpsDropPercent: Double = 10.0,
    private val minTempRiseC: Float = 1.5f,
    private val minClockDropPercent: Float = 10.0f
) {
    private val history = ArrayDeque<ThrottleSample>()
    private val maxHistory = 30

    fun evaluate(sample: ThrottleSample): ThrottleEvent? {
        val baseline = history.firstOrNull()
        history.addLast(sample)
        if (history.size > maxHistory) history.removeFirst()

        if (baseline == null) return null
        val fpsBefore = baseline.fps ?: return null
        val fpsAfter = sample.fps ?: return null
        if (fpsBefore <= 0.0) return null

        val fpsDropPct = ((fpsBefore - fpsAfter) / fpsBefore) * 100.0
        if (fpsDropPct < minFpsDropPercent) return null

        val tempDelta = if (baseline.maxTempC != null && sample.maxTempC != null) {
            sample.maxTempC - baseline.maxTempC
        } else null

        val clockDropPct = if (baseline.maxCpuClockKhz != null && sample.maxCpuClockKhz != null && baseline.maxCpuClockKhz > 0) {
            ((baseline.maxCpuClockKhz - sample.maxCpuClockKhz).toFloat() / baseline.maxCpuClockKhz) * 100f
        } else null

        val tempRising = tempDelta != null && tempDelta >= minTempRiseC
        val clockFalling = clockDropPct != null && clockDropPct >= minClockDropPercent

        return if (tempRising || clockFalling) {
            val reason = buildString {
                if (tempRising) append("Temp +%.1f°C".format(tempDelta))
                if (tempRising && clockFalling) append(" & ")
                if (clockFalling) append("Clock -%.1f%%".format(clockDropPct))
            }
            ThrottleEvent(
                timestampMs = sample.timestampMs,
                reason = reason,
                fpsBefore = fpsBefore,
                fpsAfter = fpsAfter,
                tempDeltaC = tempDelta,
                clockDropPercent = clockDropPct
            )
        } else null
    }

    fun reset() = history.clear()
}
