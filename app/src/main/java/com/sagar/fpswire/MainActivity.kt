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
import androidx.compose.material3.Switch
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
import com.sagar.fpswire.ui.theme.FPSWireTheme
import com.sagar.fpswire.ui.theme.WireCyan
import com.sagar.fpswire.ui.theme.WireGood
import com.sagar.fpswire.ui.theme.WireSurface
import com.sagar.fpswire.ui.theme.WireWarn

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var amoled by remember { mutableStateOf(false) }
            FPSWireTheme(amoled = amoled) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FPSWireScaffold(
                        amoled = amoled,
                        onToggleAmoled = { amoled = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun FPSWireScaffold(amoled: Boolean, onToggleAmoled: (Boolean) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Dashboard", "Games", "Sessions", "Settings")
    val icons = listOf(
        Icons.Filled.Dashboard,
        Icons.Filled.SportsEsports,
        Icons.Filled.History,
        Icons.Filled.Settings
    )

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
            0 -> DashboardScreen(Modifier.padding(padding))
            1 -> GamesScreen(Modifier.padding(padding))
            2 -> SessionsScreen(Modifier.padding(padding))
            3 -> SettingsScreen(Modifier.padding(padding), amoled, onToggleAmoled)
        }
    }
}

@Composable
private fun DashboardScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var rootGranted by remember { mutableStateOf<Boolean?>(null) }
    var overlayRunning by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        rootGranted = RootShellManager.isRootAvailable()
    }

    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("FPSWire", style = MaterialTheme.typography.headlineLarge, color = WireCyan)
        Text(
            text = "-- FPS",
            fontSize = 48.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(vertical = 16.dp)
        )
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
        Spacer(Modifier.height(24.dp))
        Button(onClick = {
            if (!Settings.canDrawOverlays(context)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                context.startActivity(intent)
                return@Button
            }
            val serviceIntent = Intent(context, FpsOverlayService::class.java)
            if (overlayRunning) {
                context.stopService(serviceIntent)
                overlayRunning = false
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
                overlayRunning = true
            }
        }) {
            Text(if (overlayRunning) "Stop Overlay" else "Start Overlay")
        }
    }
}

@Composable
private fun GamesScreen(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text("Games & Per-Game Profiles", style = MaterialTheme.typography.titleLarge, color = WireCyan)
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = WireSurface), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("No game profiles configured yet.", fontFamily = FontFamily.Monospace)
                Text("Foreground detection uses GameDetectAccessibilityService.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SessionsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val sessions = remember { SessionStore.loadSessions(context) }

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text("Sessions", style = MaterialTheme.typography.titleLarge, color = WireCyan)
        Spacer(Modifier.height(12.dp))
        if (sessions.isEmpty()) {
            Text("No recorded sessions yet.", fontFamily = FontFamily.Monospace)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sessions) { s ->
                    Card(colors = CardDefaults.cardColors(containerColor = WireSurface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(s.packageName, color = WireCyan)
                            Text(
                                "Avg: ${s.avgFps?.let { "%.1f".format(it) } ?: "N/A"} FPS | " +
                                    "1%: ${s.onePercentLow?.let { "%.1f".format(it) } ?: "N/A"} | " +
                                    "Stutters: ${s.stutters}",
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    modifier: Modifier = Modifier,
    amoled: Boolean,
    onToggleAmoled: (Boolean) -> Unit
) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.titleLarge, color = WireCyan)
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("AMOLED Black Theme")
            Switch(checked = amoled, onCheckedChange = onToggleAmoled)
        }
        Spacer(Modifier.height(16.dp))
        Text("About", style = MaterialTheme.typography.titleMedium, color = WireCyan)
        Text("FPSWire — Based on FPS Meter by rdevz-ph (MIT License).")
    }
}
