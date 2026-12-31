package com.sagar.fpswire.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sagar.fpswire.data.storage.GameProfile
import com.sagar.fpswire.data.storage.SessionStore
import com.sagar.fpswire.overlay.FpsOverlayService
import com.sagar.fpswire.overlay.LiveStats
import com.sagar.fpswire.overlay.OverlayStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GamesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var profiles by remember { mutableStateOf(SessionStore.loadProfiles(context)) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        loading = true
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(launcher, 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .filter { it.first != context.packageName }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
        }
        loading = false
    }

    fun saveProfiles(next: List<GameProfile>) {
        profiles = next
        SessionStore.saveProfiles(context, next)
    }

    val shown = apps.filter { it.second.contains(query, ignoreCase = true) || it.first.contains(query, ignoreCase = true) }
        .sortedWith(compareByDescending<Pair<String, String>> { app -> profiles.any { it.packageName == app.first } }
            .thenBy { it.second.lowercase() })

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Your games", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text("Choose apps for FPSWire monitoring. Selection is saved with one tap.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GameCountCard("TRACKED", profiles.size.toString(), Modifier.weight(1f))
            GameCountCard("AVAILABLE", apps.size.toString(), Modifier.weight(1f))
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Search installed apps") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)
        )
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            shown.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (query.isBlank()) "No launchable apps were found." else "No apps match your search.")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(shown, key = { it.first }) { (pkg, label) ->
                    val profile = profiles.firstOrNull { it.packageName == pkg }
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                                    shape = RoundedCornerShape(13.dp),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(label.take(1).uppercase(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, maxLines = 1)
                                    Text(pkg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                                Switch(
                                    checked = profile != null,
                                    onCheckedChange = { enabled ->
                                        saveProfiles(
                                            if (enabled) profiles + GameProfile(pkg, label, OverlayStyle.PILL.name)
                                            else profiles.filterNot { it.packageName == pkg }
                                        )
                                    }
                                )
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (profile != null) "Monitoring enabled" else "Not in your game list",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (profile != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (profile != null) {
                                    Text("Auto record", style = MaterialTheme.typography.labelSmall)
                                    Switch(
                                        checked = profile.autoRecord,
                                        onCheckedChange = { enabled ->
                                            saveProfiles(profiles.map { if (it.packageName == pkg) profile.copy(autoRecord = enabled) else it })
                                        }
                                    )
                                }
                            }
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (profile == null) saveProfiles(profiles + GameProfile(pkg, label, OverlayStyle.PILL.name))
                                    if (!Settings.canDrawOverlays(context)) {
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                        return@Button
                                    }
                                    try {
                                        val serviceIntent = Intent(context, FpsOverlayService::class.java)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(serviceIntent)
                                        else context.startService(serviceIntent)
                                        LiveStats.startupError.value = null
                                    } catch (error: Exception) {
                                        LiveStats.startupError.value = error.message ?: error.javaClass.simpleName
                                    }
                                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                                    if (launchIntent != null) {
                                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        runCatching { context.startActivity(launchIntent) }
                                            .onFailure { error ->
                                                android.widget.Toast.makeText(context, "Could not launch $label: ${error.message ?: "unknown error"}", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                    } else {
                                        android.widget.Toast.makeText(context, "No launch activity for $label", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) { Text("Launch and monitor") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameCountCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}
