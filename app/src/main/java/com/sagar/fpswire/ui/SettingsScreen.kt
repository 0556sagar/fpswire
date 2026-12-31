package com.sagar.fpswire.ui

import android.widget.TextView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sagar.fpswire.data.telemetry.TelemetrySnapshot
import com.sagar.fpswire.overlay.*
import com.sagar.fpswire.ui.theme.UiStyle

private val sample = TelemetrySnapshot(
    timestampNs = 0, fps = 60.0, displayFps = 60.0, onePercentLowFps = 52.0,
    cpuClocksKhz = mapOf(0 to 2000000L), cpuGovernors = emptyMap(),
    gpuClockMhz = null, gpuLoadPercent = 71, ramUsedMb = 4608,
    thermalZonesC = mapOf("cpu" to 59.5f, "gpu" to 55.2f, "soc" to 57.0f),
    batteryCurrentMa = 900f, batteryVoltageV = 4.0f, batteryTempC = 37.7f, batteryLevelPct = 56, graphicsApi = "VK"
)

@Composable
private fun Toggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsScreen(modifier: Modifier, amoled: Boolean, onToggleAmoled: (Boolean) -> Unit, uiStyle: UiStyle, onUiStyleChange: (UiStyle) -> Unit) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(OverlayConfig.load(context)) }
    fun update(new: OverlayConfig) { config = new; new.save(context) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("App appearance", style = MaterialTheme.typography.titleLarge)
        Text("16 complete interface presets. Tap once to apply and save. This is the only app-wide UI selector; per-game overlay layouts are separate.", style = MaterialTheme.typography.bodySmall)
        UiStyle.values().toList().chunked(2).forEach { rowStyles ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowStyles.forEach { style ->
                    FilterChip(
                        modifier = Modifier.weight(1f),
                        selected = uiStyle == style,
                        onClick = { onUiStyleChange(style) },
                        label = { Text(style.title, maxLines = 1) }
                    )
                }
                if (rowStyles.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text(uiStyle.subtitle, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Text("Overlay preview · sample values", style = MaterialTheme.typography.titleMedium)
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { TextView(it).apply { typeface = android.graphics.Typeface.MONOSPACE; setPadding(24, 12, 24, 12) } },
            update = { OverlayRenderer.render(
                it,
                config,
                OverlayFormatter.cells(sample, if (config.style == OverlayStyle.RTSS) Metric.values().toSet() else config.metrics)
            ) }
        )
        Text("Overlay Style", style = MaterialTheme.typography.titleMedium)
        OverlayStyle.values().toList().chunked(2).forEach { styleRow ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                styleRow.forEach { s ->
                    FilterChip(
                        modifier = Modifier.weight(1f),
                        selected = config.style == s,
                        onClick = { update(config.copy(style = s)) },
                        label = { Text(s.title, maxLines = 1) }
                    )
                }
                if (styleRow.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text(config.style.description, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        Text("Text size")
        Slider(config.textSize, { update(config.copy(textSize = it)) }, valueRange = 10f..16f)
        Text("Background opacity")
        Slider(config.opacity, { update(config.copy(opacity = it)) }, valueRange = 0.12f..0.65f)
        Text("Overlay size")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Small" to 0.8f, "Normal" to 1.0f, "Large" to 1.15f).forEach { (name, scale) ->
                FilterChip(
                    selected = kotlin.math.abs(config.sizeScale - scale) < 0.03f,
                    onClick = { update(config.copy(sizeScale = scale)) },
                    label = { Text(name) }
                )
            }
        }
        Slider(config.sizeScale, { update(config.copy(sizeScale = it)) }, valueRange = 0.75f..1.25f)
        Text("Position")
        Text("Drag the floating window while Touch-through is off. Its position is saved automatically.", style = MaterialTheme.typography.bodySmall)
        Text("Metrics", style = MaterialTheme.typography.titleMedium)
        Text("Select the readings you want. Detailed RTSS layout can show all selected metrics at once.", style = MaterialTheme.typography.bodySmall)
        Text("High-detail sampling: hardware every 500 ms and game frame data every 100 ms. Full game FPS and vendor hardware sensors require Root or Shizuku; accessibility helps detect the foreground game in normal-app mode.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        TextButton(onClick = {
            runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }) { Text("Enable FPSWire game detection") }
        Metric.values().forEach { m ->
            Toggle(m.title, m in config.metrics) { on ->
                val nextMetrics = when {
                    on -> config.metrics + m
                    config.metrics.size > 1 -> config.metrics - m
                    else -> config.metrics
                }
                update(config.copy(metrics = nextMetrics))
            }
        }
        Text("Order")
        config.metrics.toList().forEachIndexed { i, m ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(m.title)
                TextButton(enabled = i > 0, onClick = {
                    val list = config.metrics.toMutableList()
                    list[i] = list[i - 1]
                    list[i - 1] = m
                    update(config.copy(metrics = list.toSet()))
                }) { Text("Up") }
            }
        }
        Toggle("Show only in recognized games", config.showOnlyInGames) {
            update(config.copy(showOnlyInGames = it))
        }
        Toggle("Auto start on game launch", config.autoStart) { update(config.copy(autoStart = it)) }
        Toggle("Lock position", config.locked) { update(config.copy(locked = it)) }
        Toggle("Touch-through (game taps pass behind overlay)", config.touchThrough) {
            update(config.copy(touchThrough = it))
        }
        if (config.touchThrough) {
            Text("Touch-through is active: the overlay will not capture game touches. Turn it off before dragging the overlay to a new position.", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }
        Toggle("Start on boot", config.startOnBoot) { update(config.copy(startOnBoot = it)) }
        Toggle("AMOLED Black Theme", amoled, onToggleAmoled)
        ToolsSection()
        val web = androidx.compose.ui.platform.LocalUriHandler.current
        Text("FPSWire", style = MaterialTheme.typography.titleMedium)
        TextButton({ web.openUri("https://0556sagar.github.io/") }) { Text("0556sagar.github.io") }
    }
}
