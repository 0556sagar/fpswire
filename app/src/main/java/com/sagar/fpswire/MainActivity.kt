package com.sagar.fpswire

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sagar.fpswire.data.root.RootShellManager
import com.sagar.fpswire.data.storage.SessionStore
import com.sagar.fpswire.overlay.FpsOverlayService
import com.sagar.fpswire.ui.SettingsScreen
import com.sagar.fpswire.ui.GamesScreen
import com.sagar.fpswire.ui.SessionsScreen
import com.sagar.fpswire.ui.HighRefreshFpsGraph
import com.sagar.fpswire.ui.RootSetupButton
import com.sagar.fpswire.overlay.LiveStats
import com.sagar.fpswire.overlay.Thermals
import androidx.compose.runtime.collectAsState
import rikka.shizuku.Shizuku
import com.sagar.fpswire.ui.theme.FPSWireTheme
import com.sagar.fpswire.ui.theme.FPSWireStyleTheme
import com.sagar.fpswire.ui.theme.UiStyle
import com.sagar.fpswire.ui.theme.WireCyan
import com.sagar.fpswire.ui.theme.WireGood
import com.sagar.fpswire.ui.theme.WireSurface
import com.sagar.fpswire.ui.theme.WireWarn

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var amoled by remember {
                mutableStateOf(
                    getSharedPreferences("fpswire_ui", MODE_PRIVATE).getBoolean("amoled", false)
                )
            }
            var uiStyle by remember { mutableStateOf(UiStyle.load(this@MainActivity)) }
            FPSWireTheme(amoled = amoled) {
                FPSWireStyleTheme(style = uiStyle, amoled = amoled) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        FPSWireScaffold(
                            amoled = amoled,
                            onToggleAmoled = {
                                amoled = it
                                getSharedPreferences("fpswire_ui", MODE_PRIVATE).edit().putBoolean("amoled", it).apply()
                            },
                            uiStyle = uiStyle,
                            onUiStyleChange = {
                                uiStyle = it
                                it.save(this@MainActivity)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FPSWireScaffold(amoled: Boolean, onToggleAmoled: (Boolean) -> Unit, uiStyle: UiStyle, onUiStyleChange: (UiStyle) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Dashboard", "Games", "Sessions", "Settings")
    val icons = listOf(
        Icons.Filled.Dashboard,
        Icons.Filled.SportsEsports,
        Icons.Filled.History,
        Icons.Filled.Settings
    )

    com.sagar.fpswire.ui.StartupDialogs()

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icons[index], contentDescription = title) },
                        label = { Text(title) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> DashboardScreen(Modifier.padding(padding), uiStyle)
            1 -> GamesScreen(Modifier.padding(padding))
            2 -> SessionsScreen(Modifier.padding(padding))
            3 -> SettingsScreen(Modifier.padding(padding), amoled, onToggleAmoled, uiStyle, onUiStyleChange)
        }
    }
}

@Composable
private fun DashboardScreen(modifier: Modifier = Modifier, uiStyle: UiStyle) {
    val context = LocalContext.current
    var rootGranted by remember { mutableStateOf<Boolean?>(null) }
    val overlayRunning by LiveStats.running.collectAsState()
    val overlayBackend by LiveStats.backend.collectAsState()
    val overlayError by LiveStats.startupError.collectAsState()
    val telemetryError by LiveStats.telemetryError.collectAsState()
    val last by LiveStats.lastGame.collectAsState()
    val deviceTelemetry by LiveStats.deviceTelemetry.collectAsState()
    val hardware = deviceTelemetry ?: last
    val foregroundPackage = deviceTelemetry?.foregroundPackage ?: last?.foregroundPackage
    val fps = last?.fps?.let { "%.0f".format(it) } ?: "--"
    val fpsTitle = when {
        last?.uiFpsOnly == true -> "Android UI FPS"
        last?.fps != null -> "Render-ready FPS"
        else -> "FPS"
    }
    val accent = MaterialTheme.colorScheme.primary

    LaunchedEffect(Unit) { rootGranted = RootShellManager.isRootAvailable() }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = if (uiStyle == UiStyle.CYBER || uiStyle == UiStyle.GLASS) Alignment.CenterHorizontally else Alignment.Start
    ) {
        Text("FPSWIRE", style = MaterialTheme.typography.labelLarge, color = accent)
        Text(
            when (uiStyle) {
                UiStyle.CYBER, UiStyle.MATRIX, UiStyle.RETRO -> "GAMING CONSOLE"
                UiStyle.PRO, UiStyle.STEALTH, UiStyle.MONO -> "Performance overview"
                UiStyle.GLASS, UiStyle.AURORA, UiStyle.VIOLET -> "Live telemetry"
                UiStyle.STUDIO, UiStyle.ARCTIC -> "Device performance"
                UiStyle.TACTICAL, UiStyle.AMOLED, UiStyle.OCEAN, UiStyle.SUNSET, UiStyle.CRIMSON -> "SYSTEM MONITOR"
            },
            style = MaterialTheme.typography.headlineMedium
        )

        when (uiStyle) {
            UiStyle.CYBER, UiStyle.MATRIX, UiStyle.RETRO -> Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("CURRENT FRAME RATE", color = accent, style = MaterialTheme.typography.labelMedium)
                    Text("$fpsTitle: $fps", fontSize = 32.sp, fontFamily = FontFamily.Monospace)
                    Text(
                        foregroundPackage ?: if (overlayRunning) "Monitoring active · waiting for foreground app" else "Start overlay to monitor",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            UiStyle.PRO, UiStyle.STEALTH, UiStyle.MONO -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(Modifier.weight(1f)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(fpsTitle, color = accent)
                        Text(fps, fontSize = 36.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                Card(Modifier.weight(1f)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("BACKEND", color = accent)
                        Text(if (rootGranted == true) "ROOT" else "CHECK", style = MaterialTheme.typography.titleLarge)
                        Text(if (overlayRunning) "Overlay active" else "Overlay stopped", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            UiStyle.GLASS, UiStyle.AURORA, UiStyle.VIOLET -> Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fpsTitle, color = accent)
                    Text(fps, fontSize = 58.sp, fontFamily = FontFamily.Monospace)
                    Text(foregroundPackage ?: if (overlayRunning) "Device monitoring active" else "No active game detected")
                }
            }
            UiStyle.STUDIO, UiStyle.ARCTIC -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(Modifier.weight(1f)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(fpsTitle, style = MaterialTheme.typography.labelMedium)
                        Text(fps, fontSize = 38.sp, color = accent)
                    }
                }
                Card(Modifier.weight(1f)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Monitor status", style = MaterialTheme.typography.labelMedium)
                        Text(if (overlayRunning) "Running" else "Ready", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            UiStyle.TACTICAL, UiStyle.AMOLED, UiStyle.OCEAN, UiStyle.SUNSET, UiStyle.CRIMSON -> Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("FRAME TELEMETRY", color = accent)
                        Text("SYSTEM / 01", style = MaterialTheme.typography.labelSmall)
                    }
                    Text("$fpsTitle: $fps", fontSize = 24.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        val statusText = when (rootGranted) {
            true -> "Root backend ready (libsu)"
            false -> "Root unavailable — fallback mode"
            null -> "Probing root shell..."
        }
        val statusColor = when (rootGranted) {
            true -> WireGood
            false -> WireWarn
            null -> WireCyan
        }
        Text(statusText, color = statusColor)
        Text("Overlay backend: $overlayBackend", style = MaterialTheme.typography.bodySmall)
        overlayError?.let { Text("Overlay start failed: $it", color = WireWarn, style = MaterialTheme.typography.bodySmall) }
        telemetryError?.let { Text("Telemetry warning: $it", color = WireWarn, style = MaterialTheme.typography.bodySmall) }
        foregroundPackage?.let { Text("Foreground app: $it", style = MaterialTheme.typography.bodySmall) }
        if (overlayRunning && deviceTelemetry != null && foregroundPackage == null) {
            Text("Device telemetry is updating; game detection has not identified the foreground app yet.", style = MaterialTheme.typography.bodySmall, color = WireWarn)
        }

        if (rootGranted == false) {
            var shizuku by remember { mutableStateOf(RootShellManager.isShizukuReady()) }
            Text(if (shizuku) "Shizuku ready" else "Android fallback is active. Enable accessibility for game detection; allow Shizuku or Root for detailed telemetry.")
            if (!shizuku) Button(onClick = {
                runCatching { Shizuku.requestPermission(1) }
                shizuku = RootShellManager.isShizukuReady()
            }) { Text("Allow Shizuku") }
            androidx.compose.material3.OutlinedButton(
                onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Enable FPSWire game detection") }
        }

        Text("Hardware telemetry", style = MaterialTheme.typography.titleMedium)
        val thermalZones = hardware?.thermalZonesC.orEmpty()
        if (hardware?.cpuClocksKhz?.isNotEmpty() == true) {
            Text("CPU core clocks", style = MaterialTheme.typography.titleMedium)
            hardware.cpuClocksKhz.toSortedMap().entries.chunked(4).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { (core, khz) ->
                        Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(10.dp)) {
                                Text("CPU$core", style = MaterialTheme.typography.labelSmall)
                                Text("${khz / 1000} MHz", style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace)
                                hardware.cpuGovernors[core]?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                    repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (thermalZones.isNotEmpty()) {
            Text("All thermal sensors", style = MaterialTheme.typography.titleMedium)
            thermalZones.toSortedMap().forEach { (sensor, temperature) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(sensor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text("%.1f°C".format(temperature), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
        val telemetryCards = listOf(
            "CPU TEMP" to (Thermals.cpu(thermalZones)?.let { "%.1f°C".format(it) } ?: "N/A"),
            "GPU TEMP" to (Thermals.gpu(thermalZones)?.let { "%.1f°C".format(it) } ?: "N/A"),
            "SOC TEMP" to (Thermals.soc(thermalZones)?.let { "%.1f°C".format(it) } ?: "N/A"),
            "CPU CLOCK" to (hardware?.cpuClocksKhz?.values?.maxOrNull()?.div(1000L)?.let { it.toString() + " MHz" } ?: "N/A"),
            "GPU LOAD" to (hardware?.gpuLoadPercent?.let { it.toString() + "%" } ?: "N/A"),
            "GPU CLOCK" to (hardware?.gpuClockMhz?.let { it.toString() + " MHz" } ?: "N/A"),
            "RAM USED" to (hardware?.ramUsedMb?.let { "%.1f GB".format(it / 1024.0) } ?: "N/A"),
            "BATTERY" to (hardware?.batteryLevelPct?.let { it.toString() + "%" } ?: "N/A"),
            "BATTERY TEMP" to (hardware?.batteryTempC?.let { "%.1f°C".format(it) } ?: "N/A"),
            "DISPLAY FPS" to (last?.displayFps?.let { "%.0f FPS".format(it) } ?: "N/A"),
            "1% LOW" to (last?.onePercentLowFps?.let { "%.0f FPS".format(it) } ?: "N/A"),
            "0.1% LOW" to (last?.zeroPointOnePercentLowFps?.let { "%.0f FPS".format(it) } ?: "N/A")
        )
        telemetryCards.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (label, value) ->
                    Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        HighRefreshFpsGraph()
        if (rootGranted == true) RootSetupButton()
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (!Settings.canDrawOverlays(context)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                    return@Button
                }
                val serviceIntent = Intent(context, FpsOverlayService::class.java)
                try {
                    if (overlayRunning) {
                        context.stopService(serviceIntent)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                    LiveStats.startupError.value = null
                } catch (error: Exception) {
                    LiveStats.startupError.value = error.message ?: error.javaClass.simpleName
                }
            }
        ) { Text(if (overlayRunning) "Stop Overlay" else "Start Overlay") }
    }
}
