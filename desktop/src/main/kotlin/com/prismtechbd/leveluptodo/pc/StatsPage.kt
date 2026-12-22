package com.prismtechbd.leveluptodo.pc

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Badges
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.TodoState
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsPage(s: TodoState) {
    val p = LocalP.current
    val today = Rules.today()
    val focus = s.records.filter { it.kind == "focus" }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 22.dp)) {
        Text("Stats", color = p.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Streak", "🔥 ${Rules.streak(s, today)}")
            Tile("Best streak", "${Rules.bestStreak(s)} days")
            Tile("Tasks done", "${s.totalDone}")
            Tile("This week", "${Rules.doneThisWeek(s, today)}")
            Tile("Perfect days", "${Rules.perfectDays(s, today)}")
            Tile("Freezes", "❄ ${s.freezes}")
            Tile("Focus today", Focus.label(focus.filter { it.day == today }.sumOf { it.minutes }))
            Tile("Focus this week", Focus.label(focus.filter { it.day >= Rules.weekStartDay(s, today) }.sumOf { it.minutes }))
            Tile("Focus all time", Focus.label(focus.sumOf { it.minutes }))
            Tile("Longest session", Focus.label(focus.maxOfOrNull { it.minutes } ?: 0))
        }
        Spacer(Modifier.height(20.dp))
        Section("Last 14 days") { Bars(s, today) }
        Section("Last 12 months") { Heatmap(s, today) }
        Section("Achievements · ${s.badges.size} of ${Badges.all.size}") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Badges.all.forEach { b ->
                    val got = b.id in s.badges
                    Column(Modifier.width(190.dp).pane(p, 14.dp).padding(12.dp).alpha(if (got) 1f else 0.55f)) {
                        Text(if (got) b.emoji else "🔒", fontSize = 24.sp)
                        Text(b.title, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(b.desc, color = p.soft, fontSize = 12.sp, maxLines = 2)
                        Spacer(Modifier.height(6.dp))
                        Bar(if (got) 1f else b.progress(s, today), p.accent, p.track, 4.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: String) {
    val p = LocalP.current
    Column(Modifier.width(170.dp).pane(p, 16.dp).padding(14.dp)) {
        Text(label, color = p.soft, fontSize = 12.sp)
        Text(value, color = p.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Bars(s: TodoState, today: Long) {
    val p = LocalP.current
    val days = (today - 13..today).toList()
    val values = days.map { s.log[it] ?: 0 }
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEachIndexed { i, d ->
            Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                Text(if (values[i] > 0) "${values[i]}" else "", color = p.soft, fontSize = 11.sp, modifier = Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Canvas(Modifier.fillMaxSize()) {
                        val h = size.height * values[i] / max
                        drawRoundRect(p.track, Offset(0f, 0f), Size(size.width, size.height), CornerRadius(8f))
                        if (h > 0) drawRoundRect(if (d == today) p.accent else p.accent.copy(alpha = 0.7f), Offset(0f, size.height - h), Size(size.width, h), CornerRadius(8f))
                    }
                }
                Text(LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = if (d == today) p.accent else p.soft, fontSize = 11.sp,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally).padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun Heatmap(s: TodoState, today: Long) {
    val p = LocalP.current
    var mode by remember { mutableIntStateOf(0) }
    val focusByDay = s.records.filter { it.kind == "focus" }.groupBy { it.day }.mapValues { e -> e.value.sumOf { it.minutes } }
    val maxFocus = maxOf(60, focusByDay.values.maxOrNull() ?: 0)
    val maxDone = maxOf(1, s.log.values.maxOrNull() ?: 0)
    fun level(day: Long): Float = when (mode) {
        2 -> (focusByDay[day] ?: 0).let { if (it == 0) 0f else 0.25f + 0.75f * it / maxFocus }
        1 -> (s.log[day] ?: 0).let { if (it == 0) 0f else 0.25f + 0.75f * it / maxDone }
        else -> {
            val plan = Rules.planFor(s, day, today)
            if (plan != null && plan.planned > 0) (plan.done.toFloat() / plan.planned).coerceIn(0f, 1f).let { if (it == 0f) 0f else 0.2f + 0.8f * it }
            else if ((s.log[day] ?: 0) > 0) 0.4f else 0f
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Completion %", mode == 0, { mode = 0 })
        Chip("Tasks done", mode == 1, { mode = 1 })
        Chip("Focus", mode == 2, { mode = 2 })
    }
    Spacer(Modifier.height(12.dp))
    val start = today - 52 * 7 - (LocalDate.ofEpochDay(today).dayOfWeek.value % 7)
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val cols = 53
        val gap = 3f
        val cell = minOf((size.width - gap * (cols - 1)) / cols, (size.height - gap * 6) / 7)
        for (c in 0 until cols) for (r in 0 until 7) {
            val day = start + c * 7 + r
            if (day > today) continue
            val v = level(day)
            val color = when {
                s.breaks.containsKey(day) || day in s.freezeDays -> p.soft.copy(alpha = 0.35f)
                v <= 0f -> p.track.copy(alpha = 0.6f)
                else -> p.accent.copy(alpha = v)
            }
            drawRoundRect(color, Offset(c * (cell + gap), r * (cell + gap)), Size(cell, cell), CornerRadius(3f))
        }
    }
    Text("Grey squares are days off and freezes.", color = p.soft, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
}
