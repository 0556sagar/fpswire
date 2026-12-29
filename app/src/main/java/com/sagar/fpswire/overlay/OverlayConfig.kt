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
    val autoStart: Boolean = true,
    // Pass-through mode lets game touches reach controls beneath the overlay.
    // It temporarily disables dragging until turned off again.
    val touchThrough: Boolean = false,
    val showOnlyInGames: Boolean = false
) {
    fun save(c: Context) {
        val safeMetrics = metrics.takeIf { it.isNotEmpty() } ?: defaultMetrics()
        prefs(c).edit().putString("style", style.name)
            .putString("order", safeMetrics.joinToString(",") { it.name })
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
        private fun defaultMetrics(): Set<Metric> =
            linkedSetOf(Metric.FPS, Metric.CPU_TEMP, Metric.GPU_TEMP)

        fun normalizeMetrics(savedOrder: String?): Set<Metric> {
            val parsed = savedOrder?.split(",")
                ?.mapNotNull { name -> Metric.values().firstOrNull { it.name == name } }
                ?.toCollection(linkedSetOf())
            return parsed?.takeIf { it.isNotEmpty() } ?: defaultMetrics()
        }

        fun prefs(c: Context) = c.getSharedPreferences("overlay_config", Context.MODE_PRIVATE)

        fun load(c: Context): OverlayConfig {
            val p = prefs(c)
            // One-time migration: the old default hid the overlay outside recognized games,
            // which made a successful manual Start look like a failed service on many devices.
            if (!p.getBoolean("overlay_visibility_migrated_v1", false)) {
                p.edit()
                    .putBoolean("show_only_games", false)
                    .putBoolean("overlay_visibility_migrated_v1", true)
                    .apply()
            }
            // Enable game-launch automation by default for existing installs as well as new ones.
            // Users can still switch it off; the migration runs only once.
            if (!p.getBoolean("auto_start_migrated_v1", false)) {
                p.edit()
                    .putBoolean("auto", true)
                    .putBoolean("auto_start_migrated_v1", true)
                    .apply()
            }
            val d = OverlayConfig()
            val savedStyle = p.getString("style", null)
            return OverlayConfig(
                // Preserve all saved legacy and current overlay styles.
                style = OverlayStyle.values().firstOrNull { it.name == savedStyle } ?: d.style,
                metrics = normalizeMetrics(p.getString("order", null)),
                textSize = p.getFloat("size", d.textSize).coerceIn(10f, 16f),
                opacity = p.getFloat("opacity", d.opacity).coerceIn(0.12f, 0.65f),
                sizeScale = p.getFloat("scale", d.sizeScale).coerceIn(0.75f, 1.25f),
                locked = p.getBoolean("locked", false),
                startOnBoot = p.getBoolean("boot", false),
                autoStart = p.getBoolean("auto", d.autoStart),
                touchThrough = p.getBoolean("touch_through", false),
                showOnlyInGames = p.getBoolean("show_only_games", false)
            )
        }
    }
}
