package com.prismtechbd.leveluptodo.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun PlanBar(segs: List<Int>, progressMin: Float = -1f, height: Int = 10) {
    val p = LocalP.current
    val total = segs.sumOf { abs(it) }.coerceAtLeast(1)
    var acc = 0f
    Row(Modifier.fillMaxWidth().height(height.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        segs.forEach { m ->
            val len = abs(m).toFloat()
            val frac = if (progressMin < 0) 1f else ((progressMin - acc) / len).coerceIn(0f, 1f)
            acc += len
            val fill = if (m > 0) p.accent else Good
            Box(Modifier.weight(len / total).fillMaxHeight().clip(RoundedCornerShape(height.dp)).background(p.track)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(if (progressMin < 0 && m < 0) fill.copy(alpha = 0.45f) else fill))
            }
        }
    }
}

@Composable
fun FocusSetup(s: TodoState, task: Task?, onStart: (Int, Boolean) -> Unit, onDismiss: () -> Unit) {
    val p = LocalP.current
    var total by remember { mutableIntStateOf(60) }
    var breaks by remember { mutableStateOf(true) }
    var custom by remember { mutableStateOf(false) }
    var slider by remember { mutableFloatStateOf(60f) }
    val segs = Focus.plan(total, breaks, s.focusBlock, s.focusBreak)
    val n = segs.count { it < 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Focus on", color = p.soft, fontSize = 13.sp)
                Text(task?.text ?: "Anything (no task)", fontWeight = FontWeight.Bold, maxLines = 2)
            }
        },
        text = {
            Column(Modifier.widthIn(min = 420.dp)) {
                Text("How long?", color = p.soft, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 90).forEach { m -> Chip(Focus.label(m), !custom && total == m, { custom = false; total = m }) }
                    Chip(if (custom) Focus.label(total) else "Custom", custom, { custom = true; slider = total.toFloat() })
                }
                if (custom) Slider(
                    value = slider, onValueChange = { slider = it; total = (it / 5).toInt() * 5 }, valueRange = 5f..240f, steps = 46,
                    colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.track),
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Include breaks", color = p.ink)
                        Text(if (!breaks || n == 0) "No breaks" else "$n break${if (n > 1) "s" else ""} of ${s.focusBreak} min, every ${s.focusBlock} min", color = p.soft, fontSize = 13.sp)
                    }
                    Switch(breaks, { breaks = it }, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent))
                }
                Spacer(Modifier.height(12.dp))
                PlanBar(segs)
            }
        },
        confirmButton = { TextButton(onClick = { onStart(total, breaks) }) { Text("▶ Start · up to +${total + Focus.XP_FULL} XP", color = p.accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = p.ink) } },
    )
}

@Composable
fun FocusScreen(s: TodoState, onMinimize: () -> Unit) {
    val p = LocalP.current
    val se = s.session ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmStop by remember { mutableStateOf(false) }
    LaunchedEffect(se) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    val pos = Focus.position(se, now)
    val paused = se.pausedAt != null
    val segLen = if (pos.finished) 1L else abs(se.segs[pos.index]) * 60_000L
    val frac = if (pos.finished) 0f else pos.leftMs.toFloat() / segLen
    val secs = (pos.leftMs / 1000).toInt()
    val color = if (pos.isBreak) Good else p.accent

    Box(Modifier.fillMaxSize().background(p.ground).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 560.dp).padding(24.dp)) {
            Text(when { paused -> "Paused"; pos.isBreak -> "Break"; else -> "Focus ${pos.focusBlockNo} of ${pos.focusBlocks}" }, color = p.soft, fontSize = 16.sp)
            Text(se.title, color = p.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
            Spacer(Modifier.height(26.dp))
            Ring(frac, 300.dp, 16.dp, color, p.track) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%d:%02d".format(secs / 60, secs % 60), color = p.ink, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                    Text(if (pos.isBreak) "until focus" else if (pos.index < se.segs.size - 1) "until break" else "left", color = p.soft, fontSize = 16.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
            PlanBar(se.segs, Focus.elapsedMs(se, now) / 60_000f, 8)
            Spacer(Modifier.height(30.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Button2("Stop", onClick = { confirmStop = true })
                Button2(if (paused) "▶ Resume" else "❚❚ Pause", filled = true, modifier = Modifier.width(150.dp)) {
                    PcStore.update { if (paused) Focus.resume(it) else Focus.pause(it) }
                }
                Button2("+5 min", onClick = { PcStore.update { Focus.addFive(it) } })
                Button2("Minimise", onClick = onMinimize)
            }
            Spacer(Modifier.height(16.dp))
            Text("+1 XP for every focused minute · +${Focus.XP_FULL} for finishing", color = p.soft, fontSize = 13.sp)
        }
    }
    if (confirmStop) {
        val m = Focus.focusedMinutes(se, now)
        Confirm(
            "Stop focusing?",
            if (m >= 5) "You'll get $m XP for the ${Focus.label(m)} you focused. The full-session bonus is only for finishing." else "Under 5 minutes focused, so this session won't earn XP.",
            "Stop", danger = true,
            onOk = { confirmStop = false; PcStore.update { Focus.finish(it, full = false) } },
            onDismiss = { confirmStop = false },
        )
    }
}

@Composable
fun FocusDone(s: TodoState, onMarkDone: (Long) -> Unit, onClose: () -> Unit) {
    val p = LocalP.current
    val r = s.lastFocus ?: return
    val task = s.tasks.firstOrNull { it.id == r.taskId }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(Modifier.width(420.dp).clip(RoundedCornerShape(28.dp)).background(p.ground).padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (r.full) "🎉" else "⏹", fontSize = 46.sp)
            Text(if (r.full) "Focus session complete" else "Focus stopped", color = p.soft, fontSize = 14.sp)
            Text(Focus.label(r.minutes) + " focused", color = p.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(if (r.xp > 0) "+${r.xp} XP" else "Under 5 minutes, so no XP", color = p.accent, fontSize = 15.sp)
            if (task != null) {
                Spacer(Modifier.height(14.dp))
                Column(Modifier.fillMaxWidth().pane(p, 14.dp).padding(12.dp)) {
                    Text(task.text, color = p.ink, fontSize = 15.sp, maxLines = 2)
                    Text("Total focus on this task: ${Focus.label(task.focusMin)}", color = p.soft, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            if (task != null && !task.done) {
                Button2("Mark task as done", filled = true, modifier = Modifier.fillMaxWidth()) { onMarkDone(task.id) }
                Spacer(Modifier.height(8.dp))
                Button2("Not done yet, keep it", modifier = Modifier.fillMaxWidth(), onClick = onClose)
            } else Button2("Nice", filled = true, modifier = Modifier.fillMaxWidth(), onClick = onClose)
        }
    }
}
