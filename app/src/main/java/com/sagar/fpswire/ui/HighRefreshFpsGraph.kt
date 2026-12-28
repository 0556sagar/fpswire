package com.sagar.fpswire.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sagar.fpswire.overlay.LiveStats
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun HighRefreshFpsGraph(modifier: Modifier = Modifier) {
    val history by LiveStats.history.collectAsState()
    val latestSnapshot by LiveStats.lastGame.collectAsState()
    val maxSeen = history.maxOrNull()?.coerceAtLeast(0f) ?: 0f
    // 60-FPS steps produce a 240-FPS scale at 185 FPS, without a fixed 120/180 cap.
    val scaleMax = maxOf(60f, ceil((maxSeen + 1f) / 60f) * 60f)
    val primary = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val track = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Render-ready FPS", style = MaterialTheme.typography.titleMedium)
                Text("0–${scaleMax.roundToInt()} FPS", style = MaterialTheme.typography.labelMedium, color = primary)
            }
            Canvas(Modifier.fillMaxWidth().height(104.dp)) {
                val left = 2.dp.toPx()
                val right = size.width - 2.dp.toPx()
                val top = 4.dp.toPx()
                val bottom = size.height - 4.dp.toPx()
                val usableHeight = bottom - top
                val usableWidth = right - left

                // Light grid and baseline; no extra chart library or animation frame loop.
                for (row in 0..4) {
                    val y = top + usableHeight * row / 4f
                    drawLine(
                        color = grid,
                        start = Offset(left, y),
                        end = Offset(right, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                drawLine(
                    color = track,
                    start = Offset(left, bottom),
                    end = Offset(right, bottom),
                    strokeWidth = 1.dp.toPx()
                )

                if (history.size >= 2) {
                    val path = Path()
                    history.forEachIndexed { index, value ->
                        val x = left + usableWidth * index / (history.size - 1).toFloat()
                        val y = bottom - (value.coerceIn(0f, scaleMax) / scaleMax) * usableHeight
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = primary,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val latest = history.last().coerceIn(0f, scaleMax)
                    val x = right
                    val y = bottom - (latest / scaleMax) * usableHeight
                    drawCircle(color = primary, radius = 4.dp.toPx(), center = Offset(x, y))
                }
            }
            Text(
                if (history.isEmpty()) "Waiting for frame samples" else
                    "Render-ready: ${history.last().roundToInt()} FPS  •  Displayed: ${latestSnapshot?.displayFps?.roundToInt()?.let { "$it FPS" } ?: "N/A"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
