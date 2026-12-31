package com.sagar.fpswire.overlay

import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.widget.TextView
import kotlin.math.roundToInt

object OverlayRenderer {
    private data class RenderState(val textKey: String, val backgroundKey: String)

    private data class Palette(
        val accent: Int,
        val value: Int,
        val muted: Int,
        val background: Int,
        val border: Int,
        val radiusDp: Float,
        val horizontalPaddingDp: Int,
        val verticalPaddingDp: Int,
        val maxItems: Int,
        val maxLines: Int
    )

    private const val CYAN = 0xFF52E8FF.toInt()
    private const val AMBER = 0xFFFFD166.toInt()
    private const val WHITE = 0xFFF5F7FA.toInt()

    private fun dp(view: TextView, value: Int): Int =
        (value * view.resources.displayMetrics.density).roundToInt()

    fun render(view: TextView, config: OverlayConfig, cells: List<Cell>) {
        val style = config.style
        val palette = when (style) {
            OverlayStyle.PILL -> Palette(CYAN, WHITE, 0xFF9FB5C0.toInt(), 0xFF0A151C.toInt(), 0xFF38D8EE.toInt(), 24f, 9, 4, 3, 1)
            OverlayStyle.CLASSIC -> Palette(CYAN, WHITE, 0xFF9FB5C0.toInt(), 0xFF0A151C.toInt(), 0xFF38D8EE.toInt(), 20f, 10, 5, 16, 5)
            OverlayStyle.SLIM -> Palette(0xFF9BFFB0.toInt(), WHITE, 0xFFA7B3AC.toInt(), 0xFF0C1511.toInt(), 0xFF37D46A.toInt(), 10f, 7, 3, 3, 1)
            OverlayStyle.STACK -> Palette(CYAN, WHITE, 0xFF91A7B3.toInt(), 0xFF0B1119.toInt(), 0xFF3B85A7.toInt(), 12f, 8, 5, 4, 2)
            OverlayStyle.GLASS -> Palette(0xFFD6CBFF.toInt(), WHITE, 0xFFBEC3D7.toInt(), 0xFF1E1B39.toInt(), 0xFF8E83FF.toInt(), 22f, 10, 5, 3, 1)
            OverlayStyle.HUD -> Palette(AMBER, 0xFFF9F1D9.toInt(), 0xFFC6B88D.toInt(), 0xFF1A1A13.toInt(), 0xFF9B8648.toInt(), 5f, 7, 3, 3, 1)
            OverlayStyle.NEON -> Palette(0xFF65F4FF.toInt(), 0xFFE9FCFF.toInt(), 0xFF83AEB8.toInt(), 0xFF06151D.toInt(), 0xFF00CBEA.toInt(), 15f, 9, 5, 5, 3)
            OverlayStyle.TERMINAL -> Palette(0xFF80FF9B.toInt(), 0xFFD9FFE1.toInt(), 0xFF69A97B.toInt(), 0xFF07140B.toInt(), 0xFF36BD62.toInt(), 5f, 8, 4, 5, 2)
            OverlayStyle.VERTICAL -> Palette(0xFFC5A5FF.toInt(), 0xFFF1ECFF.toInt(), 0xFFA9A0C5.toInt(), 0xFF151126.toInt(), 0xFF8065D9.toInt(), 14f, 10, 6, 5, 5)
            OverlayStyle.DUAL -> Palette(0xFFFFB56B.toInt(), 0xFFFFF5E8.toInt(), 0xFFC3A58B.toInt(), 0xFF1D1512.toInt(), 0xFFDB8747.toInt(), 18f, 11, 6, 5, 2)
            OverlayStyle.RETRO -> Palette(0xFFFFD166.toInt(), 0xFFEFFFCB.toInt(), 0xFFB6C18D.toInt(), 0xFF11170C.toInt(), 0xFF9BAE42.toInt(), 4f, 9, 4, 5, 2)
            OverlayStyle.OUTLINE -> Palette(0xFF8EB7FF.toInt(), 0xFFEAF2FF.toInt(), 0xFF9AAFCB.toInt(), 0xFF0C1728.toInt(), 0xFF548BDD.toInt(), 6f, 8, 3, 5, 1)
            OverlayStyle.FOCUS -> Palette(0xFF67E8F9.toInt(), 0xFFF0FCFF.toInt(), 0xFF9CBAC5.toInt(), 0xFF071923.toInt(), 0xFF28B6D6.toInt(), 18f, 14, 9, 5, 4)
            OverlayStyle.GRID -> Palette(0xFF89F0C2.toInt(), 0xFFE9FFF4.toInt(), 0xFF9ABCAE.toInt(), 0xFF0B1A15.toInt(), 0xFF3DAB7A.toInt(), 14f, 11, 7, 8, 4)
            OverlayStyle.MICRO -> Palette(0xFFFFD166.toInt(), 0xFFFFF8E6.toInt(), 0xFFB9A77A.toInt(), 0xFF171309.toInt(), 0xFFB38B34.toInt(), 8f, 6, 3, 4, 1)
            OverlayStyle.SPLIT -> Palette(0xFFC5A5FF.toInt(), 0xFFF5F0FF.toInt(), 0xFFB4A8D0.toInt(), 0xFF171326.toInt(), 0xFF8B72D8.toInt(), 16f, 12, 7, 5, 3)
            OverlayStyle.RTSS -> Palette(0xFFFF8C1A.toInt(), WHITE, 0xFF9FB5C0.toInt(), 0xFF0A0D10.toInt(), 0xFF607D8B.toInt(), 10f, 10, 7, 16, 16)
        }

        val chosen = if (style == OverlayStyle.RTSS) cells else cells.take(palette.maxItems)
        val out = SpannableStringBuilder()
        fun add(text: String, color: Int, bold: Boolean = false) {
            val start = out.length
            out.append(text)
            out.setSpan(ForegroundColorSpan(color), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (bold) out.setSpan(StyleSpan(Typeface.BOLD), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        fun compact(cell: Cell): String {
            val label = cell.label
            return if (label.isEmpty()) cell.value else label + " " + cell.value
        }

        when (style) {
            OverlayStyle.PILL -> {
                chosen.forEachIndexed { i, cell ->
                    if (i > 0) add("  ·  ", palette.muted)
                    add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                }
            }
            OverlayStyle.CLASSIC -> {
                val (primary, secondary) = chosen.partition { it.metric.ordinal <= Metric.FRAMETIME.ordinal }
                val rows = listOf(primary) + secondary.chunked(4)
                rows.filter { it.isNotEmpty() }.forEachIndexed { rowIndex, row ->
                    if (rowIndex > 0) out.append("\n")
                    row.forEachIndexed { index, cell ->
                        if (index > 0) add("  |  ", palette.muted)
                        if (cell.metric == Metric.API) {
                            add(cell.value, if (cell.value == "VK") 0xFFFF5722.toInt() else 0xFF2F9BFF.toInt())
                        } else {
                            add(cell.label + " ", palette.accent, true)
                            add(cell.value, if (cell.metric == Metric.FPS) 0xFF2BFF4E.toInt() else palette.value)
                        }
                    }
                }
            }
            OverlayStyle.SLIM -> {
                chosen.forEachIndexed { i, cell ->
                    if (i > 0) add(" / ", palette.muted)
                    add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value)
                }
            }
            OverlayStyle.STACK -> {
                chosen.chunked(2).forEachIndexed { row, items ->
                    if (row > 0) out.append("\n")
                    items.forEachIndexed { i, cell ->
                        if (i > 0) add("   ", palette.muted)
                        add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                    }
                }
            }
            OverlayStyle.GLASS -> {
                chosen.forEachIndexed { i, cell ->
                    if (i > 0) add("   ", palette.muted)
                    add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value)
                }
            }
            OverlayStyle.HUD -> {
                chosen.forEachIndexed { i, cell ->
                    if (i > 0) add(" | ", palette.muted)
                    if (cell.metric == Metric.FPS) add("FPS ", palette.accent, true)
                    add(cell.value, palette.value, true)
                }
            }
            OverlayStyle.NEON -> {
                chosen.chunked(2).forEachIndexed { row, items ->
                    if (row > 0) out.append("\n")
                    add("◈ ", palette.accent, true)
                    items.forEachIndexed { i, cell ->
                        if (i > 0) add("   ·   ", palette.muted)
                        add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                    }
                }
            }
            OverlayStyle.TERMINAL -> {
                chosen.forEachIndexed { i, cell ->
                    if (i > 0) add("   ", palette.muted)
                    add("$ ", palette.accent, true)
                    add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                }
            }
            OverlayStyle.VERTICAL -> {
                chosen.forEachIndexed { i, cell ->
                    if (i > 0) out.append("\n")
                    add(cell.label.padEnd(5), palette.muted, true)
                    add("  ", palette.muted)
                    add(cell.value, if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                }
            }
            OverlayStyle.DUAL -> {
                chosen.firstOrNull()?.let { focus ->
                    add(focus.label + "  ", palette.accent, true)
                    add(focus.value, palette.value, true)
                }
                if (chosen.size > 1) {
                    out.append("\n")
                    for (index in 1 until chosen.size) {
                        val cell = chosen[index]
                        if (index > 1) add("   ·   ", palette.muted)
                        add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                    }
                }
            }
            OverlayStyle.RETRO -> {
                add("[ ", palette.accent, true)
                chosen.forEachIndexed { i, cell ->
                    if (i > 0) add("  |  ", palette.muted)
                    add(cell.label + ":" + cell.value, if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                }
                add(" ]", palette.accent, true)
            }
            OverlayStyle.OUTLINE -> {
                add("‹ ", palette.accent, true)
                chosen.forEachIndexed { i, cell ->
                    if (i > 0) add("  •  ", palette.muted)
                    add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value)
                }
                add(" ›", palette.accent, true)
            }
            OverlayStyle.FOCUS -> {
                val focus = chosen.firstOrNull { it.metric == Metric.FPS } ?: chosen.firstOrNull()
                if (focus != null) {
                    add(focus.value + " FPS", palette.value, true)
                    chosen.filterNot { it == focus }.take(4).forEachIndexed { index, cell ->
                        if (index == 0) out.append("\n") else add("   ·   ", palette.muted)
                        add(compact(cell), palette.muted, index == 0)
                    }
                }
            }
            OverlayStyle.GRID -> {
                chosen.chunked(2).forEachIndexed { row, items ->
                    if (row > 0) out.append("\n")
                    items.forEachIndexed { index, cell ->
                        if (index > 0) add("     ", palette.muted)
                        add(cell.label + " ", palette.muted, true)
                        add(cell.value, if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                    }
                }
            }
            OverlayStyle.MICRO -> {
                chosen.forEachIndexed { index, cell ->
                    if (index > 0) add("  ·  ", palette.muted)
                    add(compact(cell), if (cell.metric == Metric.FPS) palette.accent else palette.value, true)
                }
            }
            OverlayStyle.SPLIT -> {
                val focus = chosen.firstOrNull { it.metric == Metric.FPS } ?: chosen.firstOrNull()
                if (focus != null) {
                    add(focus.label + "  ", palette.muted)
                    add(focus.value, palette.accent, true)
                    chosen.filterNot { it == focus }.take(4).forEachIndexed { index, cell ->
                        if (index == 0) out.append("\n") else add("   │   ", palette.muted)
                        add(compact(cell), palette.value, true)
                    }
                }
            }
            OverlayStyle.RTSS -> {
                val deviceName = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE
                add(deviceName, palette.value, true)
                chosen.forEach { cell ->
                    out.append("\n")
                    val labelColor = when (cell.metric) {
                        Metric.GPU_TEMP, Metric.GPU_LOAD -> 0xFF2BFF4E.toInt()
                        Metric.CPU_TEMP, Metric.CPU_CLOCK -> 0xFF2F9BFF.toInt()
                        Metric.SOC_TEMP -> CYAN
                        Metric.BATT_TEMP, Metric.BATT_LEVEL, Metric.WATTS -> 0xFFFF8C1A.toInt()
                        Metric.RAM -> 0xFFC77DFF.toInt()
                        else -> 0xFFFF7A7A.toInt()
                    }
                    add(cell.label.padEnd(6), labelColor, true)
                    add(cell.value, 0xFFFF8C1A.toInt())
                }
            }
        }

        val nextText = out.toString()
        val styleScale = when (style) {
            OverlayStyle.FOCUS -> 1.18f
            OverlayStyle.MICRO -> 0.90f
            else -> 1f
        }
        val effectiveTextSize = config.textSize.coerceIn(10f, 16f) * config.sizeScale.coerceIn(0.75f, 1.25f) * styleScale
        val gravity = if (style in setOf(OverlayStyle.HUD, OverlayStyle.TERMINAL, OverlayStyle.VERTICAL, OverlayStyle.RTSS)) {
            Gravity.CENTER_VERTICAL or Gravity.START
        } else {
            Gravity.CENTER
        }
        val horizontalPadding = dp(view, (palette.horizontalPaddingDp * config.sizeScale).roundToInt())
        val verticalPadding = dp(view, (palette.verticalPaddingDp * config.sizeScale).roundToInt())
        val widthFraction = when (style) {
            OverlayStyle.DUAL, OverlayStyle.SPLIT -> 0.64f
            OverlayStyle.FOCUS, OverlayStyle.GRID -> 0.70f
            OverlayStyle.RTSS -> 0.90f
            else -> 0.48f
        }
        val widthCap = if (style == OverlayStyle.RTSS) 0.96f else 0.72f
        val maxWidth = (view.resources.displayMetrics.widthPixels * widthFraction * config.sizeScale).roundToInt()
            .coerceAtMost((view.resources.displayMetrics.widthPixels * widthCap).roundToInt())
        val textKey = listOf(style.name, nextText, palette.accent, palette.value, palette.muted).joinToString(":")
        val backgroundKey = listOf(
            style.name, config.opacity, config.sizeScale, effectiveTextSize, palette.value,
            palette.maxLines, gravity, palette.background, palette.border, maxWidth
        ).joinToString(":")
        val cachedState = view.tag as? RenderState
        if (view.text.toString() != nextText || cachedState?.textKey != textKey) {
            view.text = out
        }
        if (cachedState?.backgroundKey != backgroundKey) {
            view.textSize = effectiveTextSize
            view.setTextColor(palette.value)
            view.typeface = if (style in setOf(OverlayStyle.HUD, OverlayStyle.TERMINAL, OverlayStyle.RETRO, OverlayStyle.RTSS)) {
                Typeface.MONOSPACE
            } else {
                Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            view.includeFontPadding = false
            view.maxLines = palette.maxLines
            view.ellipsize = TextUtils.TruncateAt.END
            view.gravity = gravity
            view.setLineSpacing(0f, 0.92f)
            if (view.paddingLeft != horizontalPadding || view.paddingTop != verticalPadding ||
                view.paddingRight != horizontalPadding || view.paddingBottom != verticalPadding) {
                view.setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding)
            }
            if (view.maxWidth != maxWidth) view.maxWidth = maxWidth
            view.background = GradientDrawable().apply {
                val userAlpha = (config.opacity.coerceIn(0.12f, 0.65f) * 255).roundToInt()
                val styleFactor = when (style) {
                    OverlayStyle.GLASS -> 0.62f
                    OverlayStyle.SLIM -> 0.78f
                    OverlayStyle.NEON -> 0.90f
                    else -> 1f
                }
                val baseAlpha = (userAlpha * styleFactor).roundToInt().coerceIn(18, 150)
                setColor(Color.argb(baseAlpha, Color.red(palette.background), Color.green(palette.background), Color.blue(palette.background)))
                cornerRadius = dp(view, palette.radiusDp.roundToInt()).toFloat()
                setStroke(dp(view, 1), Color.argb(95, Color.red(palette.border), Color.green(palette.border), Color.blue(palette.border)))
            }
        }
        view.tag = RenderState(textKey, backgroundKey)
    }
}
