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
    TACTICAL("Tactical HUD", "Olive • amber instrumentation"),
    AMOLED("Pure AMOLED", "Pitch black • electric blue"),
    OCEAN("Deep Ocean", "Navy • aqua highlights"),
    SUNSET("Solar Flare", "Warm amber • coral accents"),
    MATRIX("Matrix Green", "Terminal green • dark graphite"),
    CRIMSON("Crimson Core", "Red • charcoal gaming"),
    ARCTIC("Arctic Frost", "Ice blue • clean light surfaces"),
    MONO("Monochrome", "Neutral grayscale • focused"),
    AURORA("Aurora", "Teal • violet tones"),
    STEALTH("Stealth", "Graphite • lime highlights"),
    RETRO("Retro Arcade", "Purple • arcade pink"),
    VIOLET("Violet Pulse", "Deep purple • lavender");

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
            surfaceVariant = Color(0xFF19313B), onSurface = Color(0xFFE7FAFF),
            onSurfaceVariant = Color(0xFFB8D0D8)
        )
        UiStyle.PRO -> darkColorScheme(
            primary = Color(0xFFB6F36B), onPrimary = Color(0xFF1B2A08),
            secondary = Color(0xFF80CBC4), tertiary = Color(0xFFFFC56D),
            background = if (amoled) Color.Black else Color(0xFF111412),
            surface = if (amoled) Color(0xFF050605) else Color(0xFF1B211D),
            surfaceVariant = Color(0xFF29332C), onSurface = Color(0xFFE8F0E9),
            onSurfaceVariant = Color(0xFFC2D0C4)
        )
        UiStyle.GLASS, UiStyle.AURORA, UiStyle.VIOLET -> darkColorScheme(
            primary = when (style) {
                UiStyle.AURORA -> Color(0xFF63E6C5)
                UiStyle.VIOLET -> Color(0xFFC4A1FF)
                else -> Color(0xFFB8A5FF)
            },
            onPrimary = Color(0xFF25145C), secondary = Color(0xFF80D8FF),
            tertiary = Color(0xFFFFA8D5),
            background = if (amoled) Color.Black else Color(0xFF111126),
            surface = if (amoled) Color(0xFF080812) else Color(0xFF20203D),
            surfaceVariant = Color(0xFF343454), onSurface = Color(0xFFF0EDFF),
            onSurfaceVariant = Color(0xFFD0CBE8)
        )
        UiStyle.STUDIO, UiStyle.ARCTIC -> lightColorScheme(
            primary = if (style == UiStyle.ARCTIC) Color(0xFF087EAA) else Color(0xFF155EEF),
            onPrimary = Color.White, secondary = Color(0xFF087E8B),
            tertiary = Color(0xFF7657C8),
            background = if (style == UiStyle.ARCTIC) Color(0xFFF0F8FC) else Color(0xFFF5F7FB),
            surface = Color.White,
            surfaceVariant = if (style == UiStyle.ARCTIC) Color(0xFFDDEEF5) else Color(0xFFE8EDF5),
            onSurface = Color(0xFF172033), onSurfaceVariant = Color(0xFF46556B)
        )
        UiStyle.TACTICAL, UiStyle.STEALTH -> darkColorScheme(
            primary = if (style == UiStyle.STEALTH) Color(0xFFB5E86B) else Color(0xFFFFC857),
            onPrimary = Color(0xFF382600), secondary = Color(0xFFA8C686),
            tertiary = Color(0xFFE58A52),
            background = if (amoled) Color.Black else Color(0xFF151812),
            surface = if (amoled) Color(0xFF070907) else Color(0xFF22271D),
            surfaceVariant = Color(0xFF343D2B), onSurface = Color(0xFFF0F2E8),
            onSurfaceVariant = Color(0xFFD0D8C5)
        )
        UiStyle.AMOLED -> darkColorScheme(
            primary = Color(0xFF58A6FF), onPrimary = Color(0xFF001B36),
            secondary = Color(0xFF70E1D1), tertiary = Color(0xFFFFC857),
            background = Color.Black, surface = Color(0xFF080B10),
            surfaceVariant = Color(0xFF171E28), onSurface = Color(0xFFF2F6FC),
            onSurfaceVariant = Color(0xFFC1CAD8)
        )
        UiStyle.OCEAN -> darkColorScheme(
            primary = Color(0xFF42D7E8), onPrimary = Color(0xFF002B32),
            secondary = Color(0xFF6CB8FF), tertiary = Color(0xFF8DE0C2),
            background = if (amoled) Color.Black else Color(0xFF061923),
            surface = if (amoled) Color(0xFF030B10) else Color(0xFF0E2938),
            surfaceVariant = Color(0xFF194154), onSurface = Color(0xFFE5F8FF),
            onSurfaceVariant = Color(0xFFB9D8E4)
        )
        UiStyle.SUNSET, UiStyle.CRIMSON, UiStyle.RETRO -> darkColorScheme(
            primary = when (style) {
                UiStyle.CRIMSON -> Color(0xFFFF647C)
                UiStyle.RETRO -> Color(0xFFFF79C6)
                else -> Color(0xFFFFB45C)
            },
            onPrimary = Color(0xFF351018), secondary = Color(0xFFFF8A70),
            tertiary = Color(0xFFC7A5FF),
            background = if (amoled) Color.Black else Color(0xFF1B1018),
            surface = if (amoled) Color(0xFF090609) else Color(0xFF2B1924),
            surfaceVariant = Color(0xFF482B3B), onSurface = Color(0xFFFFF0F4),
            onSurfaceVariant = Color(0xFFE6C8D3)
        )
        UiStyle.MATRIX -> darkColorScheme(
            primary = Color(0xFF63FF8F), onPrimary = Color(0xFF002B0C),
            secondary = Color(0xFFB3FF6B), tertiary = Color(0xFF50D7C7),
            background = if (amoled) Color.Black else Color(0xFF050D08),
            surface = if (amoled) Color(0xFF020502) else Color(0xFF0D1A11),
            surfaceVariant = Color(0xFF1B3322), onSurface = Color(0xFFE4FFE9),
            onSurfaceVariant = Color(0xFFB5D9BE)
        )
        UiStyle.MONO -> darkColorScheme(
            primary = Color(0xFFE4E7EB), onPrimary = Color(0xFF16181B),
            secondary = Color(0xFFB8C0CC), tertiary = Color(0xFF8E9AA9),
            background = if (amoled) Color.Black else Color(0xFF101214),
            surface = if (amoled) Color(0xFF050607) else Color(0xFF1B1F23),
            surfaceVariant = Color(0xFF30363D), onSurface = Color(0xFFF1F3F5),
            onSurfaceVariant = Color(0xFFC4CBD3)
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
