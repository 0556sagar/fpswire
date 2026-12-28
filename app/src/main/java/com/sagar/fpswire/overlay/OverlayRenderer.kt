package com.sagar.fpswire.overlay

import android.graphics.Color
import android.graphics.Typeface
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
        val style = if (config.style == OverlayStyle.RTSS) OverlayStyle.STACK else config.style
        val palette = when (style) {
            OverlayStyle.PILL -> Palette(CYAN, WHITE, 0xFF9FB5C0.toInt(), 0xFF0A151C.toInt(), 0xFF38D8EE.toInt(), 24f, 9, 4, 3, 1)
            OverlayStyle.SLIM -> Palette(0xFF9BFFB0.toInt(), WHITE, 0xFFA7B3AC.toInt(), 0xFF0C1511.toInt(), 0xFF37D46A.toInt(), 10f, 7, 3, 3, 1)
            OverlayStyle.STACK -> Palette(CYAN, WHITE, 0xFF91A7B3.toInt(), 0xFF0B1119.toInt(), 0xFF3B85A7.toInt(), 12f, 8, 5, 4, 2)
            OverlayStyle.GLASS -> Palette(0xFFD6CBFF.toInt(), WHITE, 0xFFBEC3D7.toInt(), 0xFF1E1B39.toInt(), 0xFF8E83FF.toInt(), 22f, 10, 5, 3, 1)
            OverlayStyle.HUD -> Palette(AMBER, 0xFFF9F1D9.toInt(), 0xFFC6B88D.toInt(), 0xFF1A1A13.toInt(), 0xFF9B8648.toInt(), 5f, 7, 3, 3, 1)
            OverlayStyle.RTSS -> error("Legacy style is normalized above")
        }

        val chosen = cells.take(palette.maxItems)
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
            OverlayStyle.RTSS -> Unit
        }

        val nextText = out.toString()
        if (view.text.toString() != nextText) view.text = out
        val effectiveTextSize = config.textSize.coerceIn(10f, 16f) * config.sizeScale.coerceIn(0.75f, 1.25f)
        val gravity = if (style == OverlayStyle.HUD) Gravity.CENTER_VERTICAL or Gravity.START else Gravity.CENTER
        val horizontalPadding = dp(view, (palette.horizontalPaddingDp * config.sizeScale).roundToInt())
        val verticalPadding = dp(view, (palette.verticalPaddingDp * config.sizeScale).roundToInt())
        val maxWidth = (view.resources.displayMetrics.widthPixels * 0.48f * config.sizeScale).roundToInt()
            .coerceAtMost((view.resources.displayMetrics.widthPixels * 0.58f).roundToInt())
        val backgroundKey = listOf(
            style.name, config.opacity, config.sizeScale, effectiveTextSize, palette.value,
            palette.maxLines, gravity, palette.background, palette.border, maxWidth
        ).joinToString(":")
        if (view.tag != backgroundKey) {
            view.textSize = effectiveTextSize
            view.setTextColor(palette.value)
            view.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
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
                val styleFactor = if (style == OverlayStyle.GLASS) 0.62f else if (style == OverlayStyle.SLIM) 0.78f else 1f
                val baseAlpha = (userAlpha * styleFactor).roundToInt().coerceIn(18, 150)
                setColor(Color.argb(baseAlpha, Color.red(palette.background), Color.green(palette.background), Color.blue(palette.background)))
                cornerRadius = dp(view, palette.radiusDp.roundToInt()).toFloat()
                setStroke(dp(view, 1), Color.argb(95, Color.red(palette.border), Color.green(palette.border), Color.blue(palette.border)))
            }
            view.tag = backgroundKey
        }
    }
}
