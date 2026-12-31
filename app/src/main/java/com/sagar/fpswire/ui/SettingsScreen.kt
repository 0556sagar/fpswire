package com.sagar.fpswire.ui

import android.widget.TextView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlin.math.abs

private val sample = TelemetrySnapshot(
    timestampNs = 0, fps = 60.0, displayFps = 60.0, onePercentLowFps = 52.0,
    cpuClocksKhz = mapOf(0 to 2000000L), cpuGovernors = emptyMap(),
    gpuClockMhz = null, gpuLoadPercent = 71, ramUsedMb = 4608,
    thermalZonesC = mapOf("cpu" to 59.5f, "gpu" to 55.2f, "soc" to 57.0f),
    batteryCurrentMa = 900f, batteryVoltageV = 4.0f, batteryTempC = 37.7f, batteryLevelPct = 56, graphicsApi = "VK"
)

@Composable
private fun SettingsSection(title: String, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = {
            Text(title, style = MaterialTheme.typography.titleLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            content()
        })
    }
}

@Composable
private fun SettingToggle(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsScreen(modifier: Modifier, amoled: Boolean, onToggleAmoled: (Boolean) -> Unit, uiStyle: UiStyle, onUiStyleChange: (UiStyle) -> Unit) {
    val context = LocalContext.current
    val web = androidx.compose.ui.platform.LocalUriHandler.current
    var config by remember { mutableStateOf(OverlayConfig.load(context)) }
    fun update(new: OverlayConfig) {
        config = new
        new.save(context)
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
            Text("Personalize the app and the floating performance HUD.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SettingsSection("App appearance", "Choose one app-wide theme. Your selection is saved instantly.") {
            UiStyle.values().toList().chunked(2).forEach { rowStyles ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowStyles.forEach { style ->
                        FilterChip(
                            modifier = Modifier.weight(1f), selected = uiStyle == style,
                            onClick = { onUiStyleChange(style) },
                            label = { Text(style.title, maxLines = 1) }
                        )
                    }
                    if (rowStyles.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Text(uiStyle.subtitle, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            SettingToggle("AMOLED black background", "Use deeper blacks on supported dark themes.", amoled, onToggleAmoled)
        }

        SettingsSection("Floating overlay", "Preview changes before using them in a game.") {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp),
                        factory = { TextView(it).apply { typeface = android.graphics.Typeface.MONOSPACE; gravity = android.view.Gravity.CENTER } },
                        update = {
                            OverlayRenderer.render(
                                it, config,
                                OverlayFormatter.cells(sample, if (config.style == OverlayStyle.RTSS) Metric.values().toSet() else config.metrics)
                            )
                        }
                    )
                }
            }
            Text("Overlay layout", style = MaterialTheme.typography.titleMedium)
            OverlayStyle.values().toList().chunked(2).forEach { styleRow ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    styleRow.forEach { style ->
                        FilterChip(
                            modifier = Modifier.weight(1f), selected = config.style == style,
                            onClick = { update(config.copy(style = style)) },
                            label = { Text(style.title, maxLines = 1) }
                        )
                    }
                    if (styleRow.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Text(config.style.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        SettingsSection("Overlay tuning", "Adjust size and legibility.") {
            Text("Text size · ${config.textSize.toInt()} sp", style = MaterialTheme.typography.labelLarge)
            Slider(config.textSize, { update(config.copy(textSize = it)) }, valueRange = 10f..16f)
            Text("Background opacity · ${(config.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
            Slider(config.opacity, { update(config.copy(opacity = it)) }, valueRange = 0.12f..0.65f)
            Text("Overlay scale · ${(config.sizeScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
            Slider(config.sizeScale, { update(config.copy(sizeScale = it)) }, valueRange = 0.75f..1.25f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Small" to 0.8f, "Normal" to 1.0f, "Large" to 1.15f).forEach { (name, scale) ->
                    FilterChip(
                        selected = abs(config.sizeScale - scale) < 0.03f,
                        onClick = { update(config.copy(sizeScale = scale)) },
                        label = { Text(name) }
                    )
                }
            }
        }

        SettingsSection("Readings", "Select what appears in the live overlay. At least one stays enabled.") {
            Metric.values().toList().chunked(2).forEach { rowMetrics ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowMetrics.forEach { metric ->
                        FilterChip(
                            modifier = Modifier.weight(1f), selected = metric in config.metrics,
                            onClick = {
                                val next = when {
                                    metric !in config.metrics -> config.metrics + metric
                                    config.metrics.size > 1 -> config.metrics - metric
                                    else -> config.metrics
                                }
                                update(config.copy(metrics = next))
                            },
                            label = { Text(metric.title, maxLines = 1) }
                        )
                    }
                    if (rowMetrics.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Text("Display order", style = MaterialTheme.typography.titleSmall)
            config.metrics.toList().forEachIndexed { index, metric ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(metric.title, Modifier.weight(1f))
                    TextButton(enabled = index > 0, onClick = {
                        val ordered = config.metrics.toMutableList()
                        val previous = ordered[index - 1]
                        ordered[index - 1] = metric
                        ordered[index] = previous
                        update(config.copy(metrics = ordered.toSet()))
                    }) { Text("Move up") }
                }
            }
        }

        SettingsSection("Automation & controls", "Choose when the HUD appears and how it interacts with games.") {
            SettingToggle("Auto start on game launch", "Start FPSWire when a tracked game opens.", config.autoStart) { update(config.copy(autoStart = it)) }
            SettingToggle("Show only in recognized games", "Hide the HUD over unrelated apps.", config.showOnlyInGames) { update(config.copy(showOnlyInGames = it)) }
            SettingToggle("Lock overlay position", "Prevent accidental movement.", config.locked) { update(config.copy(locked = it)) }
            SettingToggle("Touch-through", "Pass game taps through the floating HUD.", config.touchThrough) { update(config.copy(touchThrough = it)) }
            SettingToggle("Start on boot", "Start monitoring service after device boot.", config.startOnBoot) { update(config.copy(startOnBoot = it)) }
            if (config.touchThrough) Text("Touch-through is active. Turn it off before moving the overlay.", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = {
                runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }) { Text("Enable game detection") }
        }

        SettingsSection("Tools & support", "Diagnostics, logs, updates and project links.") {
            ToolsSection()
            TextButton(onClick = { web.openUri("https://github.com/0556sagar/fpswire/releases") }) { Text("View latest releases") }
            TextButton(onClick = { web.openUri("https://0556sagar.github.io/") }) { Text("FPSWire website") }
        }
    }
}
