package com.sagar.fpswire.data.telemetry

import java.util.Locale

/**
 * Parsers for the common Android GPU sysfs/proc interfaces.
 * Unknown or ambiguous values stay null instead of being presented as fake telemetry.
 */
object GpuTelemetryParser {
    private val clockPattern = Regex(
        "(?i)(?:current[_ ]?freq(?:uency)?|cur[_ ]?freq|gpu[_ ]?freq(?:uency)?|freq(?:uency)?)\\s*[:=]?\\s*([0-9]+(?:\\.[0-9]+)?)\\s*(GHz|MHz|KHz|Hz)?"
    )
    private val loadPattern = Regex(
        "(?i)(?:gpu[_ ]?(?:loading|load|util(?:ization)?|busy)|loading|utilization)\\s*[:=]?\\s*([0-9]{1,3})\\s*%?"
    )

    fun clockMhz(path: String, content: String?): Long? {
        val raw = content?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val normalizedPath = path.lowercase(Locale.US)

        // KGSL gpuclk and devfreq cur_freq are integer values in Hz.
        if (normalizedPath.endsWith("/gpuclk") || normalizedPath.endsWith("/cur_freq")) {
            val hz = raw.toLongOrNull() ?: return null
            return (hz / 1_000_000L).takeIf { it in 1L..10_000L }
        }

        val match = clockPattern.find(raw) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        val unit = match.groupValues.getOrNull(2).orEmpty().lowercase(Locale.US)
        val mhz = when (unit) {
            "ghz" -> value * 1_000.0
            "mhz" -> value
            "khz" -> value / 1_000.0
            "hz" -> value / 1_000_000.0
            // MediaTek gpufreq status reports frequency in kHz when no unit is printed.
            else -> if (normalizedPath.contains("gpufreq")) value / 1_000.0 else return null
        }
        return mhz.toLong().takeIf { it in 1L..10_000L }
    }

    fun loadPercent(path: String, content: String?): Int? {
        val raw = content?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val normalizedPath = path.lowercase(Locale.US)

        // KGSL gpubusy uses two integers: busy_time total_time.
        if (normalizedPath.endsWith("/gpubusy")) {
            val values = raw.split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
            val busy = values.getOrNull(0) ?: return null
            val total = values.getOrNull(1) ?: return null
            if (total <= 0L || busy < 0L) return null
            return ((busy * 100L) / total).toInt().coerceIn(0, 100)
        }

        val match = loadPattern.find(raw)
        val value = match?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: raw.removeSuffix("%").toIntOrNull()
            ?: return null
        return value.takeIf { it in 0..100 }
    }
}
