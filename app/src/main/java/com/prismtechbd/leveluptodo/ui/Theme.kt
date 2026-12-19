package com.prismtechbd.leveluptodo.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

data class Palette(
    val ground: Color,
    val ink: Color,
    val soft: Color,
    val accent: Color,
    val onAccent: Color,
    val track: Color,
    val box: Color,
)

val Light = Palette(
    ground = Color(0xFFFFC79B), ink = Color(0xFF321800), soft = Color(0xFF653E1C),
    accent = Color(0xFF6B3900), onAccent = Color.White, track = Color(0xFFD4A27A), box = Color(0xFFFFB78A),
)
val Dark = Palette(
    ground = Color(0xFF3C1E01), ink = Color(0xFFFEEFE3), soft = Color(0xFFCEB8A4),
    accent = Color(0xFFFFB578), onAccent = Color(0xFF3C1E01), track = Color(0xFF6B5037), box = Color(0xFF4A2606),
)

val LocalPalette = staticCompositionLocalOf { Light }

val ConfettiColors = listOf(
    Color(0xFFFF7A59), Color(0xFFFFC94D), Color(0xFF6BCB77), Color(0xFF4D96FF), Color(0xFFB980F0), Color(0xFFFF6FA5),
)

@Composable
fun LevelUpTheme(content: @Composable () -> Unit) {
    val p = if (isSystemInDarkTheme()) Dark else Light
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = p.accent, onPrimary = p.onAccent, background = p.ground, surface = p.ground, onSurface = p.ink, onBackground = p.ink)
    } else {
        lightColorScheme(primary = p.accent, onPrimary = p.onAccent, background = p.ground, surface = p.ground, onSurface = p.ink, onBackground = p.ink)
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
