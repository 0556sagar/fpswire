package com.sagar.fpswire.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class UiStyle(val title: String, val subtitle: String) {
    CYBER("Cyber Gaming", "Neon cyan • high contrast"),
    PRO("Pro Monitor", "Graphite • precision green"),
    GLASS("Liquid Glass", "Indigo • soft translucent surfaces"),
    STUDIO("Clean Studio", "Bright • minimal blue"),
    TACTICAL("Tactical HUD", "Olive • amber instrumentation");

    fun save(context: Context) {
        context.getSharedPreferences("fpswire_ui", Context.MODE_PRIVATE)
            .edit().putString("style", name).apply()
    }

    companion object {
        fun load(context: Context): UiStyle =
            runCatching {
                valueOf(context.getSharedPreferences("fpswire_ui", Context.MODE_PRIVATE)
                    .getString("style", CYBER.name) ?: CYBER.name)
            }.getOrDefault(CYBER)
    }
}

@Composable
fun FPSWireStyleTheme(style: UiStyle, amoled: Boolean, content: @Composable () -> Unit) {
    val colors = when (style) {
        UiStyle.CYBER -> darkColorScheme(
            primary = Color(0xFF00E5FF), onPrimary = Color(0xFF002B32),
            secondary = Color(0xFF7CFFCB), tertiary = Color(0xFF8EA7FF),
            background = if (amoled) Color.Black else Color(0xFF071116),
            surface = if (amoled) Color(0xFF05090C) else Color(0xFF101F27),
            surfaceVariant = Color(0xFF19313B), onSurface = Color(0xFFE7FAFF)
        )
        UiStyle.PRO -> darkColorScheme(
            primary = Color(0xFFB6F36B), onPrimary = Color(0xFF1B2A08),
            secondary = Color(0xFF80CBC4), tertiary = Color(0xFFFFC56D),
            background = if (amoled) Color.Black else Color(0xFF111412),
            surface = if (amoled) Color(0xFF050605) else Color(0xFF1B211D),
            surfaceVariant = Color(0xFF29332C), onSurface = Color(0xFFE8F0E9)
        )
        UiStyle.GLASS -> darkColorScheme(
            primary = Color(0xFFB8A5FF), onPrimary = Color(0xFF25145C),
            secondary = Color(0xFF80D8FF), tertiary = Color(0xFFFFA8D5),
            background = if (amoled) Color.Black else Color(0xFF111126),
            surface = if (amoled) Color(0xFF080812) else Color(0xFF20203D),
            surfaceVariant = Color(0xFF343454), onSurface = Color(0xFFF0EDFF)
        )
        UiStyle.STUDIO -> lightColorScheme(
            primary = Color(0xFF155EEF), onPrimary = Color.White,
            secondary = Color(0xFF087E8B), tertiary = Color(0xFF7657C8),
            background = Color(0xFFF5F7FB), surface = Color.White,
            surfaceVariant = Color(0xFFE8EDF5), onSurface = Color(0xFF172033)
        )
        UiStyle.TACTICAL -> darkColorScheme(
            primary = Color(0xFFFFC857), onPrimary = Color(0xFF382600),
            secondary = Color(0xFFA8C686), tertiary = Color(0xFFE58A52),
            background = if (amoled) Color.Black else Color(0xFF151812),
            surface = if (amoled) Color(0xFF070907) else Color(0xFF22271D),
            surfaceVariant = Color(0xFF343D2B), onSurface = Color(0xFFF0F2E8)
        )
    }
    MaterialTheme(
        colorScheme = colors,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content
    )
}
