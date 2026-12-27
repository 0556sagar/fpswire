package com.sagar.fpswire.overlay

import com.sagar.fpswire.data.telemetry.TelemetrySnapshot
import java.util.Locale
import kotlin.math.abs

enum class OverlayStyle { PILL, RTSS }

enum class Metric(val title: String) {
    FPS("FPS"), API("VK / GL"), LOW("1% low"), FRAMETIME("Frame time"),
    CPU_TEMP("CPU temp"), CPU_CLOCK("CPU clock"), GPU_TEMP("GPU temp"), GPU_LOAD("GPU load"),
    SOC_TEMP("SoC temp"), BATT_TEMP("Battery temp"), BATT_LEVEL("Battery %"),
    WATTS("Power (W)"), RAM("RAM")
}

data class Cell(val metric: Metric, val label: String, val value: String)

object Thermals {
    private fun hottest(zones: Map<String, Float>, vararg keys: String): Float? =
        zones.filterKeys { name -> keys.any { name.lowercase(Locale.US).contains(it) } }
            .values.filter { it > 0f && it < 150f }.maxOrNull()

    // No cross-fallback: a missing sensor is N/A, never a copy of another one.
    fun cpu(z: Map<String, Float>) = hottest(z, "cpu")
    fun gpu(z: Map<String, Float>) = hottest(z, "gpu", "mfg")
    fun soc(z: Map<String, Float>) = hottest(z, "soc", "mtktsap", "ap_ntc")
}

object OverlayFormatter {
    private fun f(pattern: String, v: Any?) = if (v == null) "N/A" else String.format(Locale.US, pattern, v)

    fun cells(s: TelemetrySnapshot, selected: Set<Metric>): List<Cell> =
        Metric.values().filter { it in selected && (it != Metric.API || s.graphicsApi != null) }.map { m ->
            val z = s.thermalZonesC
            when (m) {
                Metric.FPS -> Cell(m, "FPS", f("%.0f", s.fps))
                Metric.API -> Cell(m, "API", s.graphicsApi.orEmpty())
                Metric.LOW -> Cell(m, "1%", f("%.0f", s.onePercentLowFps))
                Metric.FRAMETIME -> Cell(m, "FT", f("%.1fms", s.fps?.takeIf { it > 0 }?.let { 1000.0 / it }))
                Metric.CPU_TEMP -> Cell(m, "CPU", f("%.1f°C", Thermals.cpu(z)))
                Metric.CPU_CLOCK -> Cell(m, "CLK", f("%dMHz", s.cpuClocksKhz.values.maxOrNull()?.div(1000)))
                Metric.GPU_TEMP -> Cell(m, "GPU", f("%.1f°C", Thermals.gpu(z)))
                Metric.GPU_LOAD -> Cell(m, "LOAD", f("%d%%", s.gpuLoadPercent))
                Metric.SOC_TEMP -> Cell(m, "SOC", f("%.1f°C", Thermals.soc(z)))
                Metric.BATT_TEMP -> Cell(m, "BATT", f("%.1f°C", s.batteryTempC))
                Metric.BATT_LEVEL -> Cell(m, "BAT", f("%d%%", s.batteryLevelPct))
                Metric.WATTS -> {
                    val ma = s.batteryCurrentMa
                    val v = s.batteryVoltageV
                    Cell(m, "PWR", f("%.1fW", if (ma != null && v != null) abs(ma) * v / 1000f else null))
                }
                Metric.RAM -> Cell(m, "RAM", f("%.1fGB", s.ramUsedMb?.div(1024.0)))
            }
        }
}
