package com.sagar.fpswire.overlay

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.widget.TextView

object OverlayRenderer {
    private const val CYAN = 0xFF00E5FF.toInt()
    private const val GREEN = 0xFF2BFF4E.toInt()
    private const val ORANGE = 0xFFFF8C1A.toInt()

    fun render(view: TextView, config: OverlayConfig, cells: List<Cell>) {
        val out = SpannableStringBuilder()
        fun add(text: String, color: Int) {
            val start = out.length
            out.append(text)
            out.setSpan(ForegroundColorSpan(color), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        if (config.style == OverlayStyle.PILL) {
            val (top, rest) = cells.partition { it.metric.ordinal <= Metric.FRAMETIME.ordinal }
            val rows = listOf(top) + rest.chunked(4)
            rows.filter { it.isNotEmpty() }.forEachIndexed { r, row ->
                if (r > 0) out.append("\n")
                row.forEachIndexed { i, c ->
                    if (i > 0) add("  |  ", Color.GRAY)
                    if (c.metric == Metric.API) {
                        add(c.value, if (c.value == "VK") 0xFFFF5722.toInt() else 0xFF2F9BFF.toInt())
                    } else {
                        add(c.label + " ", CYAN)
                        add(c.value, if (c.metric == Metric.FPS) GREEN else Color.WHITE)
                    }
                }
            }
            view.gravity = Gravity.CENTER
        } else {
            val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE
            add(soc, Color.WHITE)
            cells.forEach { c ->
                out.append("\n")
                add(c.label.padEnd(5), rtssColor(c.metric))
                add(c.value, ORANGE)
            }
            view.gravity = Gravity.START
        }

        view.text = out
        view.textSize = config.textSize
        view.background = GradientDrawable().apply {
            setColor(Color.argb((config.opacity * 255).toInt(), 10, 13, 16))
            cornerRadius = if (config.style == OverlayStyle.PILL) 36f else 10f
        }
    }

    private fun rtssColor(m: Metric) = when (m) {
        Metric.GPU_TEMP, Metric.GPU_LOAD -> GREEN
        Metric.CPU_TEMP, Metric.CPU_CLOCK -> 0xFF2F9BFF.toInt()
        Metric.SOC_TEMP -> CYAN
        Metric.BATT_TEMP, Metric.BATT_LEVEL, Metric.WATTS -> ORANGE
        Metric.RAM -> 0xFFC77DFF.toInt()
        else -> 0xFFFF7A7A.toInt()
    }
}
