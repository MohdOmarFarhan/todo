package com.prismtechbd.leveluptodo.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.WindowScope
import androidx.compose.foundation.window.WindowDraggableArea
import com.prismtechbd.leveluptodo.data.Countdowns
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Priority
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.delay
import kotlin.math.abs

/** The small always-on-top panel: today's goal and tasks, or the running focus timer. Drag it by its top. */
@Composable
fun WindowScope.Mini(s: TodoState, onClose: () -> Unit, onOpen: () -> Unit, onAdd: () -> Unit, onFocus: () -> Unit) {
    val p = LocalP.current
    val today = Rules.today()
    val planned = Rules.plannedToday(s, today)
    val done = Rules.doneDueToday(s, today)
    val shown = s.tasks.filter { Rules.isToday(it, today) }.sortedWith(compareBy({ it.done }, { it.dueMinute ?: Int.MAX_VALUE }, { -it.priority }))
    Column(
        Modifier.fillMaxSize().padding(6.dp).clip(RoundedCornerShape(22.dp)).background(p.ground)
            .border(1.dp, p.track.copy(alpha = 0.6f), RoundedCornerShape(22.dp)),
    ) {
        WindowDraggableArea {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Ring(if (planned > 0) done / planned.toFloat() else 0f, 44.dp, 6.dp, p.accent, p.track) {
                    Text(if (planned > 0) "$done/$planned" else "–", color = p.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when { Rules.onBreak(s, today) -> "Day off"; Rules.goalMet(s, today) -> "Goal met"; planned == 0 -> "Free day"; else -> "${planned - done} to go" },
                        color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    )
                    Text(Countdowns.widgetLine(s, today) ?: "🔥 ${Rules.streak(s, today)}-day streak", color = p.soft, fontSize = 11.sp, maxLines = 1)
                }
                Text("✕", color = p.soft, fontSize = 14.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
            }
        }
        val se = s.session
        if (se != null) MiniFocus(s, onOpen)
        else LazyColumn(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            if (shown.isEmpty()) item { Text("Nothing due today", color = p.soft, fontSize = 13.sp, modifier = Modifier.padding(8.dp)) }
            items(shown, key = { it.id }) { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                        PcStore.update { Rules.toggle(it, t.id).state }
                    }.padding(horizontal = 6.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(20.dp).clip(CircleShape).background(if (t.done) p.accent else Color.Transparent)
                            .border(2.dp, if (t.done) p.accent else if (t.priority == Priority.HIGH) High else p.soft, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (t.done) Text("✓", color = p.onAccent, fontSize = 11.sp) }
                    Spacer(Modifier.width(10.dp))
                    Text(t.text, color = if (t.done) p.soft else p.ink, fontSize = 13.sp, maxLines = 2, textDecoration = if (t.done) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
                    t.dueMinute?.takeIf { !t.done }?.let { Text(timeText(it), color = p.soft, fontSize = 11.sp) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button2("+ Task", filled = true, modifier = Modifier.weight(1f), onClick = onAdd)
            Button2(if (se != null) "Timer" else "⏱ Focus", modifier = Modifier.weight(1f), onClick = onFocus)
        }
    }
}

@Composable
private fun MiniFocus(s: TodoState, onOpen: () -> Unit) {
    val p = LocalP.current
    val se = s.session ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(se) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val pos = Focus.position(se, now)
    val secs = (pos.leftMs / 1000).toInt()
    val segLen = if (pos.finished) 1L else abs(se.segs[pos.index]) * 60_000L
    Column(Modifier.fillMaxWidth().height(250.dp).clickable(onClick = onOpen), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(if (se.pausedAt != null) "Paused" else if (pos.isBreak) "Break" else "Focus", color = p.soft, fontSize = 13.sp)
        Text(se.title, color = p.ink, fontSize = 14.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(10.dp))
        Ring(if (pos.finished) 0f else pos.leftMs.toFloat() / segLen, 150.dp, 10.dp, if (pos.isBreak) Good else p.accent, p.track) {
            Text("%d:%02d".format(secs / 60, secs % 60), color = p.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text(if (se.pausedAt != null) "▶ Resume" else "❚❚ Pause", color = p.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { PcStore.update { if (se.pausedAt != null) Focus.resume(it) else Focus.pause(it) } }.padding(8.dp))
    }
}
