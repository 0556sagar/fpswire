package com.sagar.fpswire.domain.metrics

data class BatteryDrainResult(
    val percentPerHour: Double?,
    val avgWatts: Double?
)

object BatteryDrainCalculator {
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

        val avgWatts = if (powerSamplesWatts.isNotEmpty()) {
            powerSamplesWatts.average()
        } else null

        return BatteryDrainResult(pctPerHour, avgWatts)
    }
}
