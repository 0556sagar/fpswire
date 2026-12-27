package com.sagar.fpswire.overlay

import android.content.Context

data class OverlayConfig(
    val style: OverlayStyle = OverlayStyle.PILL,
    val metrics: Set<Metric> = setOf(Metric.FPS, Metric.API, Metric.CPU_TEMP, Metric.GPU_TEMP, Metric.SOC_TEMP, Metric.BATT_TEMP),
    val textSize: Float = 13f,
    val opacity: Float = 0.8f,
    val locked: Boolean = false,
    val startOnBoot: Boolean = false,
    val autoStart: Boolean = false
) {
    fun save(c: Context) {
        prefs(c).edit().putString("style", style.name)
            .putString("order", metrics.joinToString(",") { it.name })
            .putFloat("size", textSize).putFloat("opacity", opacity)
            .putBoolean("locked", locked).putBoolean("boot", startOnBoot).putBoolean("auto", autoStart).apply()
    }

    companion object {
        fun prefs(c: Context) = c.getSharedPreferences("overlay_config", Context.MODE_PRIVATE)

        fun load(c: Context): OverlayConfig {
            val p = prefs(c)
            val d = OverlayConfig()
            return OverlayConfig(
                style = OverlayStyle.values().firstOrNull { it.name == p.getString("style", null) } ?: d.style,
                metrics = p.getString("order", null)?.split(",")
                    ?.mapNotNull { n -> Metric.values().firstOrNull { it.name == n } }?.toSet() ?: d.metrics,
                textSize = p.getFloat("size", d.textSize),
                opacity = p.getFloat("opacity", d.opacity),
                locked = p.getBoolean("locked", false),
                startOnBoot = p.getBoolean("boot", false),
                autoStart = p.getBoolean("auto", false)
            )
        }
    }
}
