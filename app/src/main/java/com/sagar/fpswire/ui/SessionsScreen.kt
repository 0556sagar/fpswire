package com.sagar.fpswire.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sagar.fpswire.data.storage.SessionRecord
import com.sagar.fpswire.data.storage.SessionStore
import java.text.DateFormat
import java.util.Date

private fun share(context: Context, title: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, title))
}

private fun num(v: Double?) = v?.let { "%.1f".format(it) } ?: "N/A"

private fun summary(s: SessionRecord) =
    "Render ${num(s.avgFps)} FPS | Display ${num(s.avgDisplayFps)} FPS\n" +
        "1% ${num(s.onePercentLow)} | 0.1% ${num(s.zeroPointOnePercentLow)}\n" +
        "Peak temp ${s.maxTemperatureC?.let { "%.1f°C".format(it) } ?: "N/A"} | Stutters ${s.stutters} | Throttle ${s.throttleCount}\n" +
        "${s.durationMs / 60000} min | ${num(s.drainPctPerHour)} %/h | ${num(s.avgWatts)} W"

@Composable
fun SessionsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var sessions by remember { mutableStateOf(SessionStore.loadSessions(context)) }
    var picked by remember { mutableStateOf(listOf<String>()) }

    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val ok = runCatching {
                val json = context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                SessionStore.importBackupJson(context, json)
            }.getOrDefault(false)
            sessions = SessionStore.loadSessions(context)
            Toast.makeText(context, if (ok) "Restored" else "Restore failed", Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row {
            TextButton({ share(context, "Export CSV", SessionStore.toCsv(sessions)) }) { Text("CSV") }
            TextButton({ share(context, "Backup", SessionStore.exportBackupJson(context)) }) { Text("Backup") }
            TextButton({ restore.launch(arrayOf("*/*")) }) { Text("Restore") }
        }
        val compare = picked.mapNotNull { id -> sessions.firstOrNull { it.id == id } }
        if (compare.size == 2) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                compare.forEach {
                    Card(Modifier.weight(1f)) {
                        Text(it.packageName + "\n" + summary(it), Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (sessions.isEmpty()) Text("No recorded sessions yet.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sessions, key = { it.id }) { s ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(s.packageName, color = MaterialTheme.colorScheme.primary)
                        Text(DateFormat.getDateTimeInstance().format(Date(s.startTimeMs)))
                        Text(summary(s))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(s.id in picked, { on ->
                                picked = if (on) (picked + s.id).takeLast(2) else picked - s.id
                            })
                            Text("Compare", Modifier.weight(1f))
                            TextButton({ Report.card(context, s) }) { Text("Card") }
                            TextButton({ Report.pdf(context, s) }) { Text("PDF") }
                            TextButton({
                                SessionStore.deleteSession(context, s.id)
                                picked = picked - s.id
                                sessions = SessionStore.loadSessions(context)
                            }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
}
