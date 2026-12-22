package com.prismtechbd.leveluptodo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Badges
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.TodoState
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun StatsTab(s: TodoState) {
    var showBadges by remember { mutableStateOf(false) }
    if (showBadges) {
        BackHandler { showBadges = false }
        AchievementsScreen(s, onBack = { showBadges = false })
    } else {
        StatsMain(s, onBadges = { showBadges = true })
    }
}

@Composable
private fun StatsMain(s: TodoState, onBadges: () -> Unit) {
    val p = LocalPalette.current
    val today = Rules.today()
    val lvl = Rules.level(s.xp)
    val progress by animateFloatAsState(Rules.into(s.xp) / Rules.need(lvl).toFloat(), tween(700), label = "xp")
    val streak = Rules.streak(s, today)
    var range by remember { mutableStateOf(2) }
    val tasks = s.records.filter { it.kind == "task" }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Stats", color = p.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "🏆 ${s.badges.size}/${Badges.all.size}",
                color = p.onAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(p.accent).clickable(onClick = onBadges).padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }

        Column(Modifier.fillMaxWidth().group(p).padding(16.dp)) {
            Text("Level $lvl · ${Rules.title(lvl)}", color = p.soft, fontSize = 14.sp)
            Text("${s.xp} XP", color = p.ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.track)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceAtLeast(0.03f)).clip(CircleShape).background(p.accent))
            }
            Spacer(Modifier.height(6.dp))
            Text("${Rules.need(lvl) - Rules.into(s.xp)} XP to level ${lvl + 1}", color = p.soft, fontSize = 13.sp)
        }

        // Week / Month / Year
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(14.dp))
                .background(if (p.glass) Color.White.copy(alpha = 0.14f) else p.box).padding(3.dp),
        ) {
            listOf("Week", "Month", "Year").forEachIndexed { i, name ->
                Text(
                    name, textAlign = TextAlign.Center,
                    color = if (range == i) p.onAccent else p.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (range == i) p.accent else Color.Transparent)
                        .clickable { range = i }.padding(vertical = 8.dp),
                )
            }
        }
        when (range) {
            0 -> Bars(s, (6 downTo 0).map { today - it }, today) { LocalDate.ofEpochDay(it).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
            1 -> {
                val first = LocalDate.ofEpochDay(today).withDayOfMonth(1).toEpochDay()
                Bars(s, (first..today).toList(), today) { d -> LocalDate.ofEpochDay(d).dayOfMonth.let { if (it == 1 || it % 5 == 0) "$it" else "" } }
            }
            else -> Heatmap(s, today)
        }

        // Tiles
        val activeDays = (today - 29..today).count { (s.log[it] ?: 0) > 0 }
        val last30 = (today - 29..today).sumOf { s.log[it] ?: 0 }
        val dueDone = tasks.filter { it.wasDue }
        val onTime = if (dueDone.isEmpty()) null else dueDone.count { it.onTime } * 100 / dueDone.size
        Row(Modifier.fillMaxWidth()) {
            Tile("Current streak", "$streak day${if (streak == 1) "" else "s"}", Modifier.weight(1f))
            Tile("Best streak", "${maxOf(Rules.bestStreak(s), streak)} days", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Tile("Done this week", "${Rules.doneThisWeek(s, today)}", Modifier.weight(1f))
            Tile("Done all time", "${s.totalDone}", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Tile("Average a day", if (activeDays == 0) "–" else "%.1f".format(last30 / 30f), Modifier.weight(1f))
            Tile("Done on time", onTime?.let { "$it%" } ?: "–", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Tile("Perfect days", "${Rules.perfectDays(s, today)}", Modifier.weight(1f))
            Tile("Best day", "${s.log.values.maxOrNull() ?: 0} tasks", Modifier.weight(1f))
        }
        val focusRecs = s.records.filter { it.kind == "focus" }
        val fl = com.prismtechbd.leveluptodo.data.Focus::label
        Row(Modifier.fillMaxWidth()) {
            Tile("Focus today", fl(focusRecs.filter { it.day == today }.sumOf { it.minutes }), Modifier.weight(1f))
            Tile("Focus this week", fl(focusRecs.filter { it.day >= Rules.weekStartDay(s, today) }.sumOf { it.minutes }), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Tile("Focus all time", fl(focusRecs.sumOf { it.minutes }), Modifier.weight(1f))
            Tile("Longest session", fl(focusRecs.maxOfOrNull { it.minutes } ?: 0), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Tile("Freezes used", "${s.freezeDays.size}", Modifier.weight(1f))
            Tile("Days off", "${s.breaks.size}", Modifier.weight(1f))
        }

        // By list
        val byList = tasks.groupingBy { it.listId }.eachCount()
        if (byList.isNotEmpty()) {
            SectionLabel("By list")
            Column(Modifier.fillMaxWidth().group(p).padding(16.dp)) {
                val most = byList.values.max()
                s.lists.sortedByDescending { byList[it.id] ?: 0 }.forEach { l ->
                    val n = byList[l.id] ?: 0
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(l.name, color = p.ink, fontSize = 14.sp, maxLines = 1, modifier = Modifier.width(96.dp))
                        Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(p.track)) {
                            if (n > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(n / most.toFloat()).clip(CircleShape).background(Color(l.color)))
                        }
                        Text("$n", color = p.soft, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.width(40.dp))
                    }
                }
            }
        }

        // XP per week, last 8 weeks
        SectionLabel("XP per week")
        val thisWeek = Rules.weekStartDay(s, today)
        val weeks = (7 downTo 0).map { thisWeek - it * 7 }
        val xpByWeek = weeks.map { start -> s.records.filter { it.day in start..(start + 6) }.sumOf { it.xp } }
        val maxXp = maxOf(50, xpByWeek.maxOrNull() ?: 0)
        Row(
            Modifier.fillMaxWidth().group(p).padding(horizontal = 16.dp, vertical = 14.dp).height(140.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom,
        ) {
            weeks.forEachIndexed { i, start ->
                val v = xpByWeek[i]
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$v", color = p.soft, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.width(18.dp).height((8 + v * 84f / maxXp).dp).clip(RoundedCornerShape(6.dp)).background(if (v > 0) p.accent else p.track))
                    Spacer(Modifier.height(6.dp))
                    Text(LocalDate.ofEpochDay(start).dayOfMonth.toString(), color = if (i == 7) p.ink else p.soft, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun Bars(s: TodoState, days: List<Long>, today: Long, label: (Long) -> String) {
    val p = LocalPalette.current
    val most = maxOf(3, days.maxOf { s.log[it] ?: 0 })
    val narrow = days.size > 10
    Row(
        Modifier.fillMaxWidth().group(p).padding(horizontal = 12.dp, vertical = 14.dp).height(160.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom,
    ) {
        days.forEach { day ->
            val n = s.log[day] ?: 0
            val off = s.breaks.containsKey(day)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!narrow) { Text("$n", color = p.soft, fontSize = 12.sp); Spacer(Modifier.height(4.dp)) }
                Box(
                    Modifier.width(if (narrow) 6.dp else 16.dp).height((8 + n * 100f / most).dp).clip(CircleShape)
                        .background(if (n > 0) p.accent else if (off) Color(0xFF2E9E6A).copy(alpha = 0.5f) else p.track),
                )
                Spacer(Modifier.height(6.dp))
                Text(label(day), color = if (day == today) p.ink else p.soft, fontSize = 11.sp, fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
            }
        }
    }
}

/** A year of days, one square each: darker for a bigger share of planned tasks done (or more tasks, in count mode). */
@Composable
private fun Heatmap(s: TodoState, today: Long) {
    val p = LocalPalette.current
    var mode by remember { mutableStateOf(0) }
    val percent = mode == 0
    val focusByDay = s.records.filter { it.kind == "focus" }.groupBy { it.day }.mapValues { e -> e.value.sumOf { it.minutes } }
    val maxFocus = maxOf(60, focusByDay.values.maxOrNull() ?: 0)
    var picked by remember { mutableStateOf<Long?>(today) }
    val thisWeek = Rules.weekStartDay(s, today)
    val start = thisWeek - 52 * 7
    val weeks = 53
    val maxCount = maxOf(4, s.log.values.maxOrNull() ?: 0)

    fun level(day: Long): Float? {
        if (day > today) return null
        val n = s.log[day] ?: 0
        if (mode == 2) {
            val fm = focusByDay[day] ?: 0
            val f = fm.toFloat() / maxFocus
            return when { fm == 0 -> 0f; f > 0.75f -> 1f; f > 0.5f -> 0.75f; f > 0.25f -> 0.5f; else -> 0.25f }
        }
        if (percent) {
            val plan = Rules.planFor(s, day, today)
            if (plan == null || plan.planned == 0) return if (n > 0) 1f else 0f
            val f = plan.done.toFloat() / plan.planned
            return when { f >= 1f -> 1f; f >= 0.67f -> 0.75f; f >= 0.34f -> 0.5f; f > 0f -> 0.25f; else -> 0f }
        }
        val f = n.toFloat() / maxCount
        return when { n == 0 -> 0f; f > 0.75f -> 1f; f > 0.5f -> 0.75f; f > 0.25f -> 0.5f; else -> 0.25f }
    }

    Column(Modifier.fillMaxWidth().group(p).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Last 12 months", color = p.soft, fontSize = 13.sp, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SelChip("Completion %", mode == 0, { mode = 0 })
            SelChip("Tasks done", mode == 1, { mode = 1 })
            SelChip("Focus", mode == 2, { mode = 2 })
        }
        Spacer(Modifier.height(10.dp))
        val cell = 14.dp
        val gap = 3.dp
        val scroll = rememberScrollState(Int.MAX_VALUE)
        Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            Canvas(
                Modifier.width((cell + gap) * weeks).height((cell + gap) * 7)
                    .pointerInput(mode) {
                        detectTapGestures { pos ->
                            val step = (cell + gap).toPx()
                            val col = (pos.x / step).toInt()
                            val row = (pos.y / step).toInt()
                            val day = start + col * 7 + row
                            if (row in 0..6 && day <= today) picked = day
                        }
                    },
            ) {
                val step = (cell + gap).toPx()
                val c = cell.toPx()
                for (col in 0 until weeks) for (row in 0 until 7) {
                    val day = start + col * 7 + row
                    val lv = level(day) ?: continue
                    val tl = Offset(col * step, row * step)
                    val fill = if (lv == 0f) p.track.copy(alpha = 0.55f) else lerp(p.track, p.accent, lv)
                    drawRoundRect(fill, tl, Size(c, c), CornerRadius(3.dp.toPx()))
                    when {
                        s.breaks.containsKey(day) -> drawCircle(Color(0xFF2E9E6A), c / 5, Offset(tl.x + c / 2, tl.y + c / 2))
                        s.freezeDays.contains(day) -> drawCircle(Color(0xFF3D7DD8), c / 5, Offset(tl.x + c / 2, tl.y + c / 2))
                    }
                    if (day == picked) drawRoundRect(p.ink, tl, Size(c, c), CornerRadius(3.dp.toPx()), style = Stroke(1.5.dp.toPx()))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val d = picked
            val detail = if (d == null) "" else {
                val plan = Rules.planFor(s, d, today)
                val n = s.log[d] ?: 0
                val what = when {
                    s.breaks.containsKey(d) -> "Day off" + (s.breaks[d]?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: "")
                    s.freezeDays.contains(d) -> "Saved by a freeze"
                    plan != null && plan.planned > 0 -> "${plan.done} of ${plan.planned} done (${plan.done * 100 / plan.planned}%)" + if (n > plan.done) " · $n total" else ""
                    else -> "$n done"
                } + (focusByDay[d]?.let { " · ⏱ " + com.prismtechbd.leveluptodo.data.Focus.label(it) } ?: "")
                dayLabel(d, today) + " · " + what
            }
            Text(detail, color = p.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("Less ", color = p.soft, fontSize = 11.sp)
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { Box(Modifier.padding(1.dp).size(9.dp).clip(RoundedCornerShape(2.dp)).background(lerp(p.track, p.accent, it))) }
            Text(" More", color = p.soft, fontSize = 11.sp)
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF2E9E6A)))
            Text(" Day off   ", color = p.soft, fontSize = 11.sp)
            Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF3D7DD8)))
            Text(" Freeze", color = p.soft, fontSize = 11.sp)
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.group(p).padding(14.dp)) {
        Text(label, color = p.soft, fontSize = 13.sp)
        Text(value, color = p.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AchievementsScreen(s: TodoState, onBack: () -> Unit) {
    val p = LocalPalette.current
    val today = Rules.today()
    var picked by remember { mutableStateOf<String?>(null) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = p.ink) }
                Text("Achievements", color = p.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("${s.badges.size} of ${Badges.all.size}", color = p.soft, fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
            }
        }
        Badges.all.groupBy { it.group }.forEach { (group, list) ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(group, color = p.soft, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp, top = 10.dp))
            }
            items(list, key = { it.id }) { b ->
                val got = s.badges.containsKey(b.id)
                val prog = b.progress(s, today)
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .background(if (p.glass) Color.White.copy(alpha = 0.14f) else p.box)
                        .clickable { picked = b.id }
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(b.emoji, fontSize = 30.sp, modifier = Modifier.alpha(if (got) 1f else 0.35f))
                    Spacer(Modifier.height(4.dp))
                    Text(b.title, color = if (got) p.ink else p.soft, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
                    if (!got) {
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth(0.7f).height(4.dp).clip(CircleShape).background(p.track)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(prog.coerceAtLeast(0.02f)).clip(CircleShape).background(p.accent))
                        }
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
    }
    picked?.let { id ->
        val b = Badges.byId(id) ?: return@let
        val got = s.badges[id]
        val v = b.value(s, today).coerceAtMost(b.target)
        ConfirmDialog(
            title = "${b.emoji}  ${b.title}",
            text = b.desc + "\n\n" + if (got != null) "Unlocked ${dayLabel(got, today).lowercase()} · +${Rules.XP_BADGE} XP" else "Progress: $v / ${b.target}",
            confirm = "OK", onConfirm = { picked = null }, onDismiss = { picked = null },
        )
    }
}
