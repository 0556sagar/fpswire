package com.sagar.fpswire.overlay

import android.content.Context

data class OverlayConfig(
    val style: OverlayStyle = OverlayStyle.PILL,
    // The default overlay is deliberately limited to three high-value readings.
    val metrics: Set<Metric> = linkedSetOf(Metric.FPS, Metric.CPU_TEMP, Metric.GPU_TEMP),
    val textSize: Float = 12f,
    // Background opacity only; text stays crisp and readable.
    val opacity: Float = 0.30f,
    val sizeScale: Float = 1.0f,
    val locked: Boolean = false,
    val startOnBoot: Boolean = false,
    val autoStart: Boolean = false,
    // Pass-through mode lets game touches reach controls beneath the overlay.
    // It temporarily disables dragging until turned off again.
    val touchThrough: Boolean = false,
    val showOnlyInGames: Boolean = true
) {
    fun save(c: Context) {
        prefs(c).edit().putString("style", style.name)
            .putString("order", metrics.joinToString(",") { it.name })
            .putFloat("size", textSize.coerceIn(10f, 16f))
            .putFloat("opacity", opacity.coerceIn(0.12f, 0.65f))
            .putFloat("scale", sizeScale.coerceIn(0.75f, 1.25f))
            .putBoolean("locked", locked)
            .putBoolean("boot", startOnBoot)
            .putBoolean("auto", autoStart)
            .putBoolean("touch_through", touchThrough)
            .putBoolean("show_only_games", showOnlyInGames)
            .apply()
    }

    companion object {
        fun prefs(c: Context) = c.getSharedPreferences("overlay_config", Context.MODE_PRIVATE)

        fun load(c: Context): OverlayConfig {
            val p = prefs(c)
            val d = OverlayConfig()
            val savedStyle = p.getString("style", null)
            return OverlayConfig(
                // Keep old PILL/RTSS settings readable while mapping the old RTSS layout
                // to the new compact stack rather than restoring a large overlay by surprise.
                style = when (savedStyle) {
                    "RTSS" -> OverlayStyle.STACK
                    else -> OverlayStyle.values().firstOrNull { it.name == savedStyle && it != OverlayStyle.RTSS } ?: d.style
                },
                metrics = p.getString("order", null)?.split(",")
                    ?.mapNotNull { n -> Metric.values().firstOrNull { it.name == n } }
                    ?.toCollection(linkedSetOf()) ?: d.metrics,
                textSize = p.getFloat("size", d.textSize).coerceIn(10f, 16f),
                opacity = p.getFloat("opacity", d.opacity).coerceIn(0.12f, 0.65f),
                sizeScale = p.getFloat("scale", d.sizeScale).coerceIn(0.75f, 1.25f),
                locked = p.getBoolean("locked", false),
                startOnBoot = p.getBoolean("boot", false),
                autoStart = p.getBoolean("auto", false),
                touchThrough = p.getBoolean("touch_through", false),
                showOnlyInGames = p.getBoolean("show_only_games", true)
            )
        }
    }
}
