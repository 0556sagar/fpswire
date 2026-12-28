package com.sagar.fpswire.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.sagar.fpswire.data.storage.SessionRecord
import java.io.File

object Report {
    private fun lines(s: SessionRecord): List<String> {
        fun n(v: Double?) = v?.let { "%.1f".format(it) } ?: "N/A"
        return listOf(
            s.packageName, "Avg render-ready FPS: ${n(s.avgFps)}", "Avg displayed FPS: ${n(s.avgDisplayFps)}", "1% low: ${n(s.onePercentLow)}",
            "0.1% low: ${n(s.zeroPointOnePercentLow)}", "Peak temperature: ${n(s.maxTemperatureC)} C",
            "Stutters: ${s.stutters}", "Thermal throttle events: ${s.throttleCount}", "Duration: ${s.durationMs / 60000} min",
            "Drain: ${n(s.drainPctPerHour)} %/h", "Power: ${n(s.avgWatts)} W"
        )
    }

    private fun draw(c: Canvas, s: SessionRecord) {
        c.drawColor(Color.rgb(10, 13, 16))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 24f; color = Color.WHITE }
        c.drawText("FPSWire", 32f, 56f, p.apply { color = Color.rgb(34, 227, 255) })
        p.color = Color.WHITE
        lines(s).forEachIndexed { i, t -> c.drawText(t, 32f, 112f + i * 44f, p) }
    }

    private fun send(context: Context, file: File, type: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val intent = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Share"))
    }

    fun card(context: Context, s: SessionRecord) {
        val bitmap = Bitmap.createBitmap(640, 600, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap), s)
        val file = File(context.cacheDir, "fpswire-card.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        send(context, file, "image/png")
    }

    fun pdf(context: Context, s: SessionRecord) {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(640, 600, 1).create())
        draw(page.canvas, s)
        doc.finishPage(page)
        val file = File(context.cacheDir, "fpswire-report.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        send(context, file, "application/pdf")
    }
}
