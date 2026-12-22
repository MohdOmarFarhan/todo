package com.prismtechbd.leveluptodo.pc

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Pal
import com.prismtechbd.leveluptodo.data.Themes

data class P(
    val ground: Color, val ink: Color, val soft: Color, val accent: Color,
    val onAccent: Color, val track: Color, val box: Color, val glass: Boolean, val dark: Boolean,
)

val LocalP = staticCompositionLocalOf { P(Color.White, Color.Black, Color.Gray, Color.Black, Color.White, Color.LightGray, Color.LightGray, false, false) }
val High = Color(0xFFD9483B)
val Mid = Color(0xFFE0A85C)
val Good = Color(0xFF2E9E6A)
val ConfettiColors = listOf(Color(0xFFFF7A59), Color(0xFFFFC94D), Color(0xFF6BCB77), Color(0xFF4D96FF), Color(0xFFB980F0), Color(0xFFFF6FA5))

private fun Pal.p(glass: Boolean, dark: Boolean) = P(Color(ground), Color(ink), Color(soft), Color(accent), Color(onAccent), Color(track), Color(box), glass, dark)

@Composable
private fun fade(c: Color): Color { val v by animateColorAsState(c, tween(400)); return v }

@Composable
fun PcTheme(themeId: String?, content: @Composable () -> Unit) {
    val def = Themes.byId(themeId)
    val dark = isSystemInDarkTheme()
    val raw = (if (def.glass || !dark) def.light else def.dark).p(def.glass, def.glass || dark)
    val p = raw.copy(ground = fade(raw.ground), ink = fade(raw.ink), soft = fade(raw.soft), accent = fade(raw.accent), box = fade(raw.box))
    val scheme = (if (p.dark) darkColorScheme() else lightColorScheme()).copy(
        primary = p.accent, onPrimary = p.onAccent, surface = p.ground, onSurface = p.ink, background = p.ground, onBackground = p.ink,
        surfaceVariant = p.box, onSurfaceVariant = p.soft, outline = p.track, secondaryContainer = p.box, onSecondaryContainer = p.ink,
        surfaceContainerHigh = if (p.glass) Color(0xFF3A2F66) else p.ground, surfaceContainerHighest = if (p.glass) Color(0xFF3A2F66) else p.box,
    )
    CompositionLocalProvider(LocalP provides p) { MaterialTheme(colorScheme = scheme, content = content) }
}

/** A soft panel. */
fun Modifier.pane(p: P, radius: Dp = 18.dp) = this.clip(RoundedCornerShape(radius)).background(if (p.glass) Color.White.copy(alpha = 0.09f) else p.box.copy(alpha = 0.55f))

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, dot: Color? = null) {
    val p = LocalP.current
    Row(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) p.accent else Color.Transparent)
            .border(1.dp, if (selected) p.accent else p.track, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) { Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(dot)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = if (selected) p.onAccent else p.ink, fontSize = 13.sp)
    }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text, color = LocalP.current.soft, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = modifier.padding(top = 14.dp, bottom = 6.dp))
}

@Composable
fun Ring(frac: Float, size: Dp, stroke: Dp, color: Color, track: Color, content: @Composable () -> Unit = {}) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val tl = Offset(w / 2, w / 2)
            val sz = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(w))
            if (frac > 0f) drawArc(color, -90f, 360f * frac.coerceIn(0f, 1f), false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun Button2(text: String, filled: Boolean = false, color: Color? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalP.current
    val c = color ?: p.accent
    Text(
        text, color = if (filled) p.onAccent else c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(if (filled) c else Color.Transparent)
            .border(1.dp, if (filled) c else p.track, RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

@Composable
fun Confirm(title: String, text: String, ok: String, danger: Boolean = false, onOk: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalP.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(text, color = p.soft) },
        confirmButton = { TextButton(onClick = onOk) { Text(ok, color = if (danger) High else p.accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = p.ink) } },
    )
}

@Composable
fun Bar(frac: Float, color: Color, track: Color, height: Dp = 6.dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height)).background(track)) {
        Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).height(height).clip(RoundedCornerShape(height)).background(color))
    }
}

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    val p = LocalP.current
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(title, color = p.soft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().pane(p).padding(16.dp)) { content() }
    }
}
