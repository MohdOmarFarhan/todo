package com.prismtechbd.leveluptodo.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.prismtechbd.leveluptodo.data.Themes
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val HighColor = Color(0xFFD9483B)

fun Modifier.pane(p: Palette, radius: Int = 24): Modifier =
    if (!p.glass) this
    else this.padding(horizontal = 12.dp, vertical = 6.dp)
        .clip(RoundedCornerShape(radius.dp))
        .background(Color.White.copy(alpha = 0.14f))
        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(radius.dp))

/** A rounded group of rows: tinted box normally, frosted panel in the glass theme. */
fun Modifier.group(p: Palette): Modifier =
    this.padding(horizontal = 12.dp, vertical = 4.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(if (p.glass) Color.White.copy(alpha = 0.14f) else p.box)
        .then(if (p.glass) Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp)) else Modifier)

@Composable
fun SelChip(text: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true, dot: Color? = null) {
    val p = LocalPalette.current
    Row(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (selected) p.accent else Color.Transparent)
            .border(1.dp, if (selected) p.accent else p.track, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            color = when { selected -> p.onAccent; enabled -> p.ink; else -> p.soft.copy(alpha = 0.5f) },
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun SectionLabel(text: String, color: Color? = null) {
    val p = LocalPalette.current
    Text(text, color = color ?: p.soft, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp))
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = false) {
    val p = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground,
        titleContentColor = p.ink,
        textContentColor = p.soft,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = if (danger) HighColor else p.accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = p.ink) } },
    )
}

fun timeLabel(minute: Int?): String {
    if (minute == null) return "Any time"
    val h = minute / 60
    val m = minute % 60
    val ampm = if (h < 12) "AM" else "PM"
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "%d:%02d %s".format(h12, m, ampm)
}

fun dayLabel(day: Long, today: Long): String = when (day) {
    today -> "Today"
    today + 1 -> "Tomorrow"
    today - 1 -> "Yesterday"
    else -> {
        val d = LocalDate.ofEpochDay(day)
        val pattern = if (d.year == LocalDate.ofEpochDay(today).year) "EEE, d MMM" else "d MMM yyyy"
        d.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }
}

fun remindLabel(r: Int): String = when (r) {
    -1 -> "Off"
    -2 -> "9 AM that day"
    0 -> "At due time"
    60 -> "1 hour before"
    else -> "$r min before"
}

fun repeatLabel(r: String): String = when (r) {
    "daily" -> "Daily"
    "weekdays" -> "Sun–Thu"
    "weekly" -> "Weekly"
    "monthly" -> "Monthly"
    else -> "Never"
}

/** Slowly drifting, blurred colour blobs behind the frosted panels of the glass theme. */
@Composable
fun GlassBackdrop() {
    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000), RepeatMode.Reverse), label = "t",
    )
    Canvas(Modifier.fillMaxSize().blur(70.dp)) {
        val w = size.width
        val h = size.height
        drawCircle(Color(0xFFFF6FAE), radius = w * 0.55f, center = Offset(w * (0.1f + 0.2f * t), h * (0.12f + 0.08f * t)))
        drawCircle(Color(0xFF6C7BFF), radius = w * 0.5f, center = Offset(w * (0.95f - 0.15f * t), h * (0.42f + 0.1f * t)))
        drawCircle(Color(0xFF3CCFC0), radius = w * 0.48f, center = Offset(w * (0.2f + 0.25f * t), h * (0.88f - 0.08f * t)))
        drawCircle(Color(0xFFFFC25C), radius = w * 0.3f, center = Offset(w * (0.8f - 0.2f * t), h * (0.78f - 0.1f * t)))
    }
}

@Composable
fun PickDialog(title: String, options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit, onDismiss: () -> Unit, swatch: (Int) -> Pair<Color, Color>? = { null }) {
    val p = LocalPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(28.dp))
                .background(if (p.glass) Color(0xFF2B2350) else p.ground)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 18.dp),
        ) {
            Text(title, color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            options.forEachIndexed { i, (name, selected) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(i) }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    swatch(i)?.let { (outer, inner) ->
                        Box(Modifier.size(30.dp).clip(CircleShape).background(outer).border(1.dp, p.track, CircleShape), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(inner))
                        }
                        Spacer(Modifier.width(14.dp))
                    }
                    Text(name, color = p.ink, fontSize = 16.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                    if (selected) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = p.ink)
                }
            }
        }
    }
}

@Composable
fun ThemeDialog(current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val dark = isSystemInDarkTheme()
    PickDialog(
        title = "Theme",
        options = Themes.all.map { it.name to (it.id == current) },
        onPick = { onPick(Themes.all[it].id) },
        onDismiss = onDismiss,
        swatch = { i ->
            val def = Themes.all[i]
            val pal = if (dark) def.dark else def.light
            if (def.glass) Color(0xFF6C7BFF) to Color(0xFFFF6FAE) else Color(pal.ground) to Color(pal.accent)
        },
    )
}
