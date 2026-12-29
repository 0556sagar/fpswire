package com.sagar.fpswire.domain.metrics

data class BatteryDrainResult(
    val percentPerHour: Double?,
    val avgWatts: Double?
)

object BatteryDrainCalculator {
    fun computeFromTotals(
        startLevelPct: Int?,
        endLevelPct: Int?,
        durationMs: Long,
        powerSumWatts: Double,
        powerSampleCount: Long
    ): BatteryDrainResult {
        val hours = durationMs / 3_600_000.0
        val pctPerHour = if (startLevelPct != null && endLevelPct != null && hours > 0.0) {
            ((startLevelPct - endLevelPct).coerceAtLeast(0)) / hours
        } else null
        val avgWatts = if (powerSampleCount > 0L && powerSumWatts.isFinite() && powerSumWatts >= 0.0) {
            (powerSumWatts / powerSampleCount).takeIf { it.isFinite() && it >= 0.0 }
        } else null
        return BatteryDrainResult(pctPerHour, avgWatts)
    }

    fun compute(
        startLevelPct: Int?,
        endLevelPct: Int?,
        durationMs: Long,
        powerSamplesWatts: List<Double>
    ): BatteryDrainResult {
        val hours = durationMs / 3_600_000.0
        val pctPerHour = if (startLevelPct != null && endLevelPct != null && hours > 0.0) {
            ((startLevelPct - endLevelPct).coerceAtLeast(0)) / hours
        } else null

        val validSamples = powerSamplesWatts.filter { it.isFinite() && it >= 0.0 }
        val avgWatts = validSamples.takeIf { it.isNotEmpty() }?.average()

        return BatteryDrainResult(pctPerHour, avgWatts)
    }
}
