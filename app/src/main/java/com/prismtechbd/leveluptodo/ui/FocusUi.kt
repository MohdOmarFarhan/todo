package com.prismtechbd.leveluptodo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
private fun PlanBar(segs: List<Int>, progressMin: Float = -1f, height: Int = 10) {
    val p = LocalPalette.current
    val total = segs.sumOf { abs(it) }.coerceAtLeast(1)
    var acc = 0f
    Row(Modifier.fillMaxWidth().height(height.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        segs.forEach { m ->
            val len = abs(m).toFloat()
            val doneFrac = if (progressMin < 0) 1f else ((progressMin - acc) / len).coerceIn(0f, 1f)
            acc += len
            Box(Modifier.weight(len / total).fillMaxHeight().clip(RoundedCornerShape(height.dp)).background(p.track)) {
                val fill = if (m > 0) p.accent else Color(0xFF2E9E6A)
                Box(Modifier.fillMaxHeight().fillMaxWidth(doneFrac).background(if (progressMin < 0 && m < 0) fill.copy(alpha = 0.45f) else fill))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FocusSheet(s: TodoState, task: Task?, onStart: (Int, Boolean) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var total by remember { mutableIntStateOf(60) }
    var breaks by remember { mutableStateOf(true) }
    var custom by remember { mutableStateOf(false) }
    var slider by remember { mutableFloatStateOf(60f) }
    val segs = Focus.plan(total, breaks, s.focusBlock, s.focusBreak)
    val nBreaks = segs.count { it < 0 }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, contentColor = p.ink,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text("Focus on", color = p.soft, fontSize = 13.sp)
            Text(task?.text ?: "Anything (no task)", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2)
            if (task != null && task.focusMin > 0) Text("Already focused: ${Focus.label(task.focusMin)}", color = p.soft, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            Text("How long?", color = p.soft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60, 90).forEach { m -> SelChip(Focus.label(m), !custom && total == m, { custom = false; total = m }) }
                SelChip(if (custom) Focus.label(total) else "Custom", custom, { custom = true; slider = total.toFloat() })
            }
            if (custom) {
                Slider(
                    value = slider, onValueChange = { slider = it; total = (it / 5).toInt() * 5 },
                    valueRange = 5f..240f, steps = 46,
                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.track),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Include breaks", color = p.ink, fontSize = 16.sp)
                    Text(
                        if (!breaks || nBreaks == 0) "No breaks" else "$nBreaks break${if (nBreaks > 1) "s" else ""} of ${s.focusBreak} min, every ${s.focusBlock} min",
                        color = p.soft, fontSize = 13.sp,
                    )
                }
                Switch(
                    checked = breaks, onCheckedChange = { breaks = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = p.onAccent, checkedTrackColor = p.accent, uncheckedThumbColor = p.soft, uncheckedTrackColor = p.track, uncheckedBorderColor = p.soft),
                )
            }
            Spacer(Modifier.height(10.dp))
            PlanBar(segs)
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.accent).clickable { onStart(total, breaks) }.padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PlayArrow, null, tint = p.onAccent)
                Spacer(Modifier.width(6.dp))
                Text("Start focus · up to +${total + Focus.XP_FULL} XP", color = p.onAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun FocusScreen(s: TodoState, onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit, onAddFive: () -> Unit, onMinimize: () -> Unit) {
    val p = LocalPalette.current
    val se = s.session ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmStop by remember { mutableStateOf(false) }
    LaunchedEffect(se) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    val view = LocalView.current
    DisposableEffect(s.keepScreenOn) {
        view.keepScreenOn = s.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { onMinimize() }

    val pos = Focus.position(se, now)
    val paused = se.pausedAt != null
    val segLen = if (pos.finished) 1L else abs(se.segs[pos.index]) * 60_000L
    val frac = if (pos.finished) 1f else 1f - pos.leftMs.toFloat() / segLen
    val secs = (pos.leftMs / 1000).toInt()
    val clock = "%d:%02d".format(secs / 60, secs % 60)
    val ringColor = if (pos.isBreak) Color(0xFF2E9E6A) else p.accent

    Box(Modifier.fillMaxSize().background(p.ground)) {
        if (p.glass) GlassBackdrop()
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMinimize) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Minimise", tint = p.ink) }
                Spacer(Modifier.weight(1f))
                Text("Today: ${Focus.label(Focus.focusToday(s) + Focus.focusedMinutes(se, now))}" + if (s.focusGoalMin > 0) " / ${Focus.label(s.focusGoalMin)}" else "", color = p.soft, fontSize = 13.sp)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                when { paused -> "Paused"; pos.isBreak -> "Break"; else -> "Focus ${pos.focusBlockNo} of ${pos.focusBlocks}" },
                color = p.soft, fontSize = 15.sp,
            )
            Text(se.title, color = p.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
            Spacer(Modifier.height(28.dp))
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(260.dp)) {
                    val stroke = 14.dp.toPx()
                    val tl = Offset(stroke / 2, stroke / 2)
                    val sz = Size(size.width - stroke, size.height - stroke)
                    drawArc(p.track, 0f, 360f, false, tl, sz, style = Stroke(stroke))
                    drawArc(ringColor, -90f, 360f * (1f - frac), false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(clock, color = p.ink, fontSize = 56.sp, fontWeight = FontWeight.Bold)
                    Text(if (pos.isBreak) "until focus" else if (pos.index < se.segs.size - 1) "until break" else "left", color = p.soft, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
            val elapsedMin = Focus.elapsedMs(se, now) / 60_000f
            PlanBar(se.segs, elapsedMin, height = 8)
            Spacer(Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(false, onClick = { confirmStop = true }) { Box(Modifier.size(18.dp).background(p.ink, RoundedCornerShape(3.dp))) }
                RoundButton(true, size = 76, onClick = { if (paused) onResume() else onPause() }) {
                    if (paused) Icon(Icons.Filled.PlayArrow, contentDescription = "Resume", tint = p.onAccent, modifier = Modifier.size(34.dp))
                    else Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(7.dp, 26.dp).background(p.onAccent, RoundedCornerShape(2.dp)))
                        Box(Modifier.size(7.dp, 26.dp).background(p.onAccent, RoundedCornerShape(2.dp)))
                    }
                }
                RoundButton(false, onClick = onAddFive) { Text("+5", color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(16.dp))
            Text("+1 XP for every focused minute · +${Focus.XP_FULL} for finishing", color = p.soft, fontSize = 13.sp)
        }
    }

    if (confirmStop) {
        val m = Focus.focusedMinutes(se, now)
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, titleContentColor = p.ink, textContentColor = p.soft,
            title = { Text("Stop focusing?") },
            text = { Text(if (m >= 5) "You'll get $m XP for the ${Focus.label(m)} you focused. The full-session bonus is only for finishing." else "Under 5 minutes focused, so this session won't earn XP.") },
            confirmButton = { TextButton(onClick = { confirmStop = false; onStop() }) { Text("Stop", color = HighColor, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep going", color = p.ink) } },
        )
    }
}

@Composable
private fun RoundButton(filled: Boolean, size: Int = 60, onClick: () -> Unit, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .background(if (filled) p.accent else Color.Transparent)
            .border(1.5.dp, if (filled) p.accent else p.track, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** A slim bar above the tabs while a session runs with the full screen closed. */
@Composable
fun FocusMiniBar(s: TodoState, onOpen: () -> Unit) {
    val p = LocalPalette.current
    val se = s.session ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(se) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val pos = Focus.position(se, now)
    val secs = (pos.leftMs / 1000).toInt()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(16.dp))
            .background(if (pos.isBreak) Color(0xFF2E9E6A) else p.accent).clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_clock), null, tint = if (pos.isBreak) Color.White else p.onAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            (if (se.pausedAt != null) "Paused · " else if (pos.isBreak) "Break · " else "Focus · ") + se.title,
            color = if (pos.isBreak) Color.White else p.onAccent, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f),
        )
        Text("%d:%02d".format(secs / 60, secs % 60), color = if (pos.isBreak) Color.White else p.onAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FocusDoneCard(s: TodoState, onMarkDone: (Long) -> Unit, onClose: () -> Unit) {
    val p = LocalPalette.current
    val r = s.lastFocus ?: return
    val task = s.tasks.firstOrNull { it.id == r.taskId }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(28.dp).clip(RoundedCornerShape(28.dp)).background(if (p.glass) Color(0xFF2B2350) else p.ground).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (r.full) "🎉" else "⏹️", fontSize = 44.sp)
            Text(if (r.full) "Focus session complete" else "Focus stopped", color = p.soft, fontSize = 14.sp)
            Text(Focus.label(r.minutes) + " focused", color = p.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(if (r.xp > 0) "+${r.xp} XP" + if (r.full) " (incl. +${Focus.XP_FULL} bonus)" else "" else "Under 5 minutes, so no XP", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (task != null) {
                Spacer(Modifier.height(14.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (p.glass) Color.White.copy(alpha = 0.12f) else p.box).padding(12.dp)) {
                    Text(task.text, color = p.ink, fontSize = 15.sp, maxLines = 2)
                    Text("Total focus on this task: ${Focus.label(task.focusMin)}", color = p.soft, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            if (task != null && !task.done) {
                Text(
                    "Mark task as done", color = p.onAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.accent).clickable { onMarkDone(task.id) }.padding(vertical = 13.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Not done yet, keep it", color = p.ink, fontSize = 15.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.5.dp, p.track, RoundedCornerShape(16.dp)).clickable(onClick = onClose).padding(vertical = 12.dp),
                )
            } else {
                Text(
                    "Nice", color = p.onAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.accent).clickable(onClick = onClose).padding(vertical = 13.dp),
                )
            }
        }
    }
}
