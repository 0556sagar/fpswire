package com.sagar.fpswire.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val WireBg = Color(0xFF0A0D10)
val WireSurface = Color(0xFF12171C)
val WireCyan = Color(0xFF22E3FF)
val WireGood = Color(0xFF3DF58A)
val WireWarn = Color(0xFFFFB020)
val WireBad = Color(0xFFFF4D5E)

private val WireColorScheme = darkColorScheme(
    primary = WireCyan,
    background = WireBg,
    surface = WireSurface,
    onBackground = Color(0xFFEAF2F8),
    onSurface = Color(0xFFEAF2F8),
    error = WireBad
)

@Composable
fun FPSWireTheme(amoled: Boolean = false, content: @Composable () -> Unit) {
    val scheme = if (amoled) {
        WireColorScheme.copy(background = Color.Black, surface = Color(0xFF080A0C))
    } else {
        WireColorScheme
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
