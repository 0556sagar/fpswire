package com.sagar.fpswire.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sagar.fpswire.data.root.RootShellManager
import com.sagar.fpswire.overlay.LiveStats
import kotlinx.coroutines.launch

@Composable
fun FpsGraph() {
    val values by LiveStats.history.collectAsState()
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(80.dp)) {
        val max = (values.maxOrNull() ?: 60f).coerceAtLeast(60f)
        val step = size.width / 59f
        values.zipWithNext().forEachIndexed { i, (a, b) ->
            drawLine(
                color, Offset(i * step, size.height * (1 - a / max)),
                Offset((i + 1) * step, size.height * (1 - b / max)), strokeWidth = 4f
            )
        }
    }
}

@Composable
fun RootSetupButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf(false) }
    TextButton({ ask = true }) { Text("Auto setup permissions (root)") }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("Grant with root?") },
        text = { Text("Overlay permission, battery optimisation exemption and the game detect accessibility service.") },
        confirmButton = {
            TextButton({
                ask = false
                scope.launch {
                    RootShellManager.grantRecommendedPermissions(
                        context.packageName,
                        context.packageName + "/com.sagar.fpswire.accessibility.GameDetectAccessibilityService"
                    )
                }
            }) { Text("Grant") }
        },
        dismissButton = { TextButton({ ask = false }) { Text("Cancel") } }
    )
}
