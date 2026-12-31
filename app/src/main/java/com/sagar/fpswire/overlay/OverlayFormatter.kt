package com.sagar.fpswire.overlay

import com.sagar.fpswire.data.telemetry.TelemetrySnapshot
import java.util.Locale
import kotlin.math.abs

enum class OverlayStyle(val title: String, val description: String) {
    PILL("Minimal pill", "Small balanced capsule"),
    CLASSIC("Classic pill", "Original multi-row overlay"),
    SLIM("Slim bar", "One-line low-height strip"),
    STACK("Micro stack", "Two compact rows"),
    GLASS("Glass capsule", "Light translucent panel"),
    HUD("Corner HUD", "Tiny technical readout"),
    NEON("Neon grid", "Glowing two-row gaming readout"),
    TERMINAL("Terminal", "Monospace command-line layout"),
    VERTICAL("Vertical stack", "One metric per line"),
    DUAL("Dual focus", "Large primary FPS with side stats"),
    RETRO("Retro HUD", "Classic amber instrument panel"),
    OUTLINE("Outline bar", "Thin framed metric strip"),
    FOCUS("Focus panel", "Large FPS number with supporting readings"),
    GRID("Telemetry grid", "Two-row compact metric grid"),
    MICRO("Micro HUD", "Ultra-compact single-line strip"),
    SPLIT("Split focus", "Primary FPS with secondary metrics"),
    RADAR("Radar sweep", "Radar-inspired live telemetry"),
    ORBIT("Orbit", "Layered orbital telemetry"),
    WAVE("Waveform", "Waveform console rows"),
    MATRIX("Matrix rain", "Green terminal data columns"),
    GLITCH("Glitch core", "Esports high-contrast panel"),
    SIDEBAR("Side panel", "Vertical accent performance panel"),
    DASHBOARD("Dashboard", "Dense metric tiles"),
    SPECTRUM("Spectrum", "Color-banded telemetry"),
    TECH("Tech grid", "Technical instrument readout"),
    MONOLITH("Monolith", "Bold stacked performance"),
    RTSS("Legacy RTSS", "Previous detailed layout")
}

enum class Metric(val title: String) {
    FPS("Render FPS"), DISPLAY_FPS("Display FPS"), API("VK / GL"), LOW("1% low"), ZERO_LOW("0.1% low"),
    FRAMETIME("Frame time"), CPU_TEMP("CPU temp"), CPU_CLOCK("CPU clock"),
    GPU_TEMP("GPU temp"), GPU_LOAD("GPU load"), SOC_TEMP("SoC temp"),
    BATT_TEMP("Battery temp"), BATT_LEVEL("Battery %"), WATTS("Power (W)"), RAM("RAM")
}

data class Cell(val metric: Metric, val label: String, val value: String)

object Thermals {
    private fun hottest(zones: Map<String, Float>, vararg keys: String): Float? {
        var hottest: Float? = null
        for ((name, value) in zones) {
            if (value <= 0f || value >= 150f) continue
            val normalized = name.lowercase(Locale.US)
            if (keys.none { normalized.contains(it) }) continue
            if (hottest == null || value > hottest) hottest = value
        }
        return hottest
    }

    // Never substitute one sensor's value for a different sensor.
    fun cpu(z: Map<String, Float>) = hottest(z, "cpu")
    fun gpu(z: Map<String, Float>) = hottest(z, "gpu", "mfg")
    fun soc(z: Map<String, Float>) = hottest(z, "soc", "mtktsap", "ap_ntc")
}

object OverlayFormatter {
    private fun f(pattern: String, v: Any?) = if (v == null) "—" else String.format(Locale.US, pattern, v)

    fun cells(s: TelemetrySnapshot, selected: Set<Metric>): List<Cell> =
        selected.map { m ->
            val z = s.thermalZonesC
            when (m) {
                Metric.FPS -> Cell(m, if (s.uiFpsOnly) "UI" else "FPS", f("%.0f", s.fps))
                Metric.DISPLAY_FPS -> Cell(m, "DSP", f("%.0f", s.displayFps))
                Metric.API -> Cell(m, "API", s.graphicsApi ?: "—")
                Metric.LOW -> Cell(m, "1%", f("%.0f", s.onePercentLowFps))
                Metric.ZERO_LOW -> Cell(m, "0.1%", f("%.0f", s.zeroPointOnePercentLowFps))
                Metric.FRAMETIME -> Cell(m, "FT", f("%.1fms", s.fps?.takeIf { it > 0 }?.let { 1000.0 / it }))
                Metric.CPU_TEMP -> Cell(m, "CPU", f("%.0f°", Thermals.cpu(z)))
                Metric.CPU_CLOCK -> Cell(m, "CLK", f("%dM", s.cpuClocksKhz.values.maxOrNull()?.div(1000)))
                Metric.GPU_TEMP -> Cell(m, "GPU", f("%.0f°", Thermals.gpu(z)))
                Metric.GPU_LOAD -> Cell(m, "LOAD", f("%d%%", s.gpuLoadPercent))
                Metric.SOC_TEMP -> Cell(m, "SOC", f("%.0f°", Thermals.soc(z)))
                Metric.BATT_TEMP -> Cell(m, "BAT", f("%.0f°", s.batteryTempC))
                Metric.BATT_LEVEL -> Cell(m, "BAT", f("%d%%", s.batteryLevelPct))
                Metric.WATTS -> {
                    val ma = s.batteryCurrentMa
                    val v = s.batteryVoltageV
                    Cell(m, "PWR", f("%.1fW", if (ma != null && v != null) abs(ma) * v / 1000f else null))
                }
                Metric.RAM -> Cell(m, "RAM", f("%.1fG", s.ramUsedMb?.div(1024.0)))
            }
        }
}
