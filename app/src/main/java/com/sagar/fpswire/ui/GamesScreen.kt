package com.sagar.fpswire.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sagar.fpswire.data.storage.GameProfile
import com.sagar.fpswire.data.storage.SessionStore
import com.sagar.fpswire.overlay.FpsOverlayService
import com.sagar.fpswire.overlay.OverlayStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GamesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var profiles by remember { mutableStateOf(SessionStore.loadProfiles(context)) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(launcher, 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .filter { it.first != context.packageName }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
        }
    }

    fun update(new: List<GameProfile>) {
        profiles = new
        SessionStore.saveProfiles(context, new)
    }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(query, { query = it }, label = { Text("Search apps") }, modifier = Modifier.fillMaxWidth())
        val shown = apps.filter { it.second.contains(query, ignoreCase = true) }
            .sortedByDescending { app -> profiles.any { it.packageName == app.first } }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.first }) { (pkg, label) ->
                val profile = profiles.firstOrNull { it.packageName == pkg }
                fun change(p: GameProfile) = update(profiles.map { if (it.packageName == pkg) p else it })
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, Modifier.weight(1f))
                            Checkbox(profile != null, { on ->
                                update(
                                    if (on) profiles + GameProfile(pkg, label, OverlayStyle.PILL.name)
                                    else profiles.filterNot { it.packageName == pkg }
                                )
                            })
                        }
                        if (profile != null) {
                            OverlayStyle.values().toList().chunked(2).forEach { styleRow ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    styleRow.forEach { s ->
                                        FilterChip(
                                            modifier = Modifier.weight(1f),
                                            selected = profile.overlayPreset == s.name,
                                            onClick = { change(profile.copy(overlayPreset = s.name)) },
                                            label = { Text(s.title, maxLines = 1) }
                                        )
                                    }
                                    if (styleRow.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("Record sessions")
                                Switch(profile.autoRecord, { change(profile.copy(autoRecord = it)) })
                            }
                            Button(onClick = {
                                if (!Settings.canDrawOverlays(context)) {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            android.net.Uri.parse("package:${context.packageName}")
                                        )
                                    )
                                    return@Button
                                }
                                runCatching {
                                    context.startForegroundService(Intent(context, FpsOverlayService::class.java))
                                }.onFailure { error ->
                                    com.sagar.fpswire.overlay.LiveStats.startupError.value =
                                        error.message ?: error.javaClass.simpleName
                                }
                                val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                                if (launchIntent != null) {
                                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(launchIntent) }
                                        .onFailure { error ->
                                            android.widget.Toast.makeText(
                                                context,
                                                "Could not launch $label: ${error.message ?: "unknown error"}",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                }
                            }) { Text("Launch") }
                        }
                    }
                }
            }
        }
    }
}
