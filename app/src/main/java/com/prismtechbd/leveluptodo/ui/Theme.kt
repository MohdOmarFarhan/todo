package com.prismtechbd.leveluptodo.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.prismtechbd.leveluptodo.data.Pal
import com.prismtechbd.leveluptodo.data.Themes

data class Palette(
    val ground: Color,
    val ink: Color,
    val soft: Color,
    val accent: Color,
    val onAccent: Color,
    val track: Color,
    val box: Color,
    val glass: Boolean = false,
)

fun Pal.toPalette(glass: Boolean) = Palette(
    Color(ground), Color(ink), Color(soft), Color(accent), Color(onAccent), Color(track), Color(box), glass,
)

val LocalPalette = staticCompositionLocalOf { Themes.all.first().light.toPalette(false) }

val ConfettiColors = listOf(
    Color(0xFFFF7A59), Color(0xFFFFC94D), Color(0xFF6BCB77), Color(0xFF4D96FF), Color(0xFFB980F0), Color(0xFFFF6FA5),
)

@Composable
private fun fade(target: Color, label: String): Color {
    val c by animateColorAsState(target, animationSpec = tween(450), label = label)
    return c
}

@Composable
fun LevelUpTheme(themeId: String?, content: @Composable () -> Unit) {
    val def = Themes.byId(themeId)
    val target = (if (isSystemInDarkTheme()) def.dark else def.light).toPalette(def.glass)
    val p = Palette(
        ground = fade(target.ground, "ground"),
        ink = fade(target.ink, "ink"),
        soft = fade(target.soft, "soft"),
        accent = fade(target.accent, "accent"),
        onAccent = fade(target.onAccent, "onAccent"),
        track = fade(target.track, "track"),
        box = fade(target.box, "box"),
        glass = target.glass,
    )
    val scheme = if (target.ground.luminance() < 0.4f) {
        darkColorScheme(primary = p.accent, onPrimary = p.onAccent, background = p.ground, surface = p.ground, onSurface = p.ink, onBackground = p.ink)
    } else {
        lightColorScheme(primary = p.accent, onPrimary = p.onAccent, background = p.ground, surface = p.ground, onSurface = p.ink, onBackground = p.ink)
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
