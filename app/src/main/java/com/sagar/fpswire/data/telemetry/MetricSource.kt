package com.sagar.fpswire.data.telemetry

data class TelemetrySnapshot(
    val timestampNs: Long,
    val fps: Double?,
    val onePercentLowFps: Double? = null,
    val zeroPointOnePercentLowFps: Double? = null,
    val stutterCount: Int = 0,
    val cpuClocksKhz: Map<Int, Long>,
    val cpuGovernors: Map<Int, String>,
    val gpuClockMhz: Long?,
    val gpuLoadPercent: Int?,
    val ramUsedMb: Long? = null,
    val ramTotalMb: Long? = null,
    val thermalZonesC: Map<String, Float>,
    val batteryCurrentMa: Float?,
    val batteryVoltageV: Float?,
    val batteryTempC: Float? = null,
    val batteryLevelPct: Int? = null,
    val isThrottling: Boolean = false,
    val frameTimestampsNs: List<Long> = emptyList(),
    val foregroundPackage: String? = null,
    val graphicsApi: String? = null,
    val uiFpsOnly: Boolean = false,
    val displayFps: Double? = null
)

data class ProbedPaths(
    val gpuFreqPath: String? = null,
    val gpuLoadPath: String? = null,
    val thermalZonePaths: Map<String, String> = emptyMap()
)

interface MetricSource {
    suspend fun probePaths(): ProbedPaths
    suspend fun readSnapshot(): TelemetrySnapshot
}
