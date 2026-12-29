package com.sagar.fpswire.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sagar.fpswire.data.root.RootShellManager
import com.sagar.fpswire.data.telemetry.RootMetricSource
import java.io.File
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun setIcon(context: Context, use: String) = listOf("IconCyan", "IconGreen")
    .sortedByDescending { it == use }
    .forEach {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, context.packageName + "." + it),
            if (it == use) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }

private suspend fun diagnostics(): String {
    val paths = RootMetricSource().probePaths()
    return "${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n" +
        "Root: ${RootShellManager.isRootAvailable()}, Shizuku: ${RootShellManager.isShizukuReady()}\n" +
        "GPU load: ${paths.gpuLoadPath ?: "not found"}\n" +
        "Thermal zones: ${paths.thermalZonePaths.keys.joinToString()}"
}

private suspend fun logs(): String = withContext(Dispatchers.IO) {
    Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "200", "--pid", android.os.Process.myPid().toString()))
        .inputStream.bufferedReader().readText()
}

private suspend fun latestRelease(): String = withContext(Dispatchers.IO) {
    runCatching {
        val connection = URL("https://api.github.com/repos/0556sagar/fpswire/releases/latest")
            .openConnection() as java.net.HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.inputStream.bufferedReader().use { reader ->
                JSONObject(reader.readText()).optString("tag_name").ifBlank { "unknown" }
            }
        } finally {
            connection.disconnect()
        }
    }.getOrDefault("unknown (check failed)")
}

@Composable
private fun Info(title: String, body: String, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = { Text(body, Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) },
    confirmButton = { TextButton(onClose) { Text("Close") } }
)

@Composable
fun ToolsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }
    Column {
        TextButton({ context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Enable game detection") }
        TextButton({ scope.launch { info = "Diagnostics" to diagnostics() } }) { Text("Diagnostics") }
        TextButton({ scope.launch { info = "Logs" to logs() } }) { Text("Logs") }
        TextButton({ scope.launch { info = "Updates" to "Latest release: " + latestRelease() } }) { Text("Check for update") }
        TextButton({
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/0556sagar/fpswire/releases")))
        }) { Text("Open releases") }
        Row {
            TextButton({ setIcon(context, "IconCyan") }) { Text("Cyan icon") }
            TextButton({ setIcon(context, "IconGreen") }) { Text("Green icon") }
        }
    }
    info?.let { (t, b) -> Info(t, b) { info = null } }
}

/** Last crash report first, then the one-time setup steps. */
@Composable
fun StartupDialogs() {
    val context = LocalContext.current
    val crash = remember { File(context.filesDir, "crash.txt") }
    var report by remember { mutableStateOf(if (crash.exists()) crash.readText() else null) }
    val prefs = remember { context.getSharedPreferences("setup", Context.MODE_PRIVATE) }
    var setup by remember { mutableStateOf(!prefs.getBoolean("done", false)) }
    val current = report
    if (current != null) Info("FPSWire crashed last time", current) { crash.delete(); report = null }
    else if (setup) AlertDialog(
        onDismissRequest = {},
        title = { Text("Setup") },
        text = {
            Column {
                Text("1. Allow overlay. 2. Grant root or Shizuku. 3. Add games. 4. Enable game detection for auto start.")
                TextButton({
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
                    )
                }) { Text("Overlay permission") }
                RootSetupButton()
            }
        },
        confirmButton = { TextButton({ prefs.edit().putBoolean("done", true).apply(); setup = false }) { Text("Done") } }
    )
}
