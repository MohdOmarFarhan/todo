package com.prismtechbd.leveluptodo.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Countdown
import com.prismtechbd.leveluptodo.data.Countdowns
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Priority
import com.prismtechbd.leveluptodo.data.Remind
import com.prismtechbd.leveluptodo.data.Repeat
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TaskList
import com.prismtechbd.leveluptodo.data.TodoState

@Composable
fun TasksPage(s: TodoState, a: Actions) {
    val p = LocalP.current
    val today = Rules.today()
    var quick by remember { mutableStateOf("") }
    var listFilter by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    var askBreak by remember { mutableStateOf(false) }
    var cd by remember { mutableStateOf<Countdown?>(null) }
    var cdNew by remember { mutableStateOf(false) }
    val lists = s.lists.associateBy { it.id }

    fun addQuick() {
        val text = quick.trim()
        if (text.isEmpty()) return
        val listName = listFilter?.let { lists[it]?.name } ?: ""
        a.change(null) { Rules.save(it, Task(id = -1, text = text, dueDay = today, remind = Remind.OFF), listName) }
        quick = ""
    }

    fun matches(t: Task): Boolean {
        val q = query.trim()
        val inList = listFilter?.let { t.listId == it } ?: true
        return inList && (q.isEmpty() || t.text.contains(q, true) || t.notes.contains(q, true) || t.steps.any { it.text.contains(q, true) })
    }

    // Sections: Today (with carried-over), later dates, no date.
    val visible = s.tasks.filter(::matches)
    val todayTasks = visible.filter { Rules.isToday(it, today) }
        .sortedWith(compareBy<Task>({ it.done }, { it.dueMinute ?: Int.MAX_VALUE }, { -it.priority }))
    val later = visible.filter { !it.done && it.dueDay != null && it.dueDay > today }.sortedWith(compareBy({ it.dueDay }, { it.dueMinute ?: Int.MAX_VALUE }))
    val noDate = visible.filter { !it.done && it.dueDay == null }.sortedByDescending { it.priority }

    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 22.dp)) {
        Header(s, today, a, onBreak = { askBreak = true }, onCountdown = { cdNew = true })
        CountdownRow(s, today, onEdit = { cd = it }, onAdd = { cdNew = true })
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = quick, onValueChange = { quick = it }, singleLine = true,
                placeholder = { Text("Add a task for today, press Enter", color = p.soft) },
                shape = RoundedCornerShape(14.dp), colors = fieldColors(p),
                modifier = Modifier.weight(1f).onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) { addQuick(); true } else false
                },
            )
            Spacer(Modifier.width(10.dp))
            Button2("More options", onClick = { a.edit(null) })
            Spacer(Modifier.width(10.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search", color = p.soft) }, shape = RoundedCornerShape(14.dp), colors = fieldColors(p),
                modifier = Modifier.width(200.dp),
            )
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("All lists", listFilter == null, { listFilter = null })
            s.lists.forEach { l -> Chip(l.name, listFilter == l.id, { listFilter = l.id }, dot = Color(l.color)) }
        }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            fun section(title: String, list: List<Task>, showDay: Boolean) {
                if (list.isEmpty()) return
                item(key = "h$title") { Text(title, color = p.soft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) }
                items(list, key = { it.id }) { t -> TaskRow(t, lists[t.listId], today, showDay, a) }
            }
            section("Today", todayTasks, false)
            if (todayTasks.isEmpty() && query.isBlank()) item(key = "empty") {
                Text(
                    if (Rules.onBreak(s, today)) "Day off. Your streak is safe." else "Nothing due today. Add a task above, or take today off.",
                    color = p.soft, fontSize = 14.sp, modifier = Modifier.padding(vertical = 18.dp),
                )
            }
            section("Coming up", later, true)
            section("No date", noDate, false)
            item(key = "pad") { Spacer(Modifier.height(80.dp)) }
        }
    }

    if (askBreak) BreakDialog(onPick = { reason -> askBreak = false; a.change("Taking today off") { Rules.takeBreak(it, reason) } }, onDismiss = { askBreak = false })
    if (cdNew || cd != null) CountdownDialog(
        cd,
        onSave = { c -> cdNew = false; cd = null; a.change(null) { Countdowns.save(it, c) } },
        onDelete = { id -> cdNew = false; cd = null; a.change("Countdown deleted") { Countdowns.delete(it, id) } },
        onDismiss = { cdNew = false; cd = null },
    )
}

@Composable
fun fieldColors(p: P) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = p.accent, unfocusedBorderColor = p.track, focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.accent,
)

@Composable
private fun Header(s: TodoState, today: Long, a: Actions, onBreak: () -> Unit, onCountdown: () -> Unit) {
    val p = LocalP.current
    val planned = Rules.plannedToday(s, today)
    val done = Rules.doneDueToday(s, today)
    val extra = Rules.extraToday(s, today)
    val off = Rules.onBreak(s, today)
    val met = Rules.goalMet(s, today)
    val streak = Rules.streak(s, today)
    Row(Modifier.fillMaxWidth().pane(p, 22.dp).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Ring(if (planned > 0) done / planned.toFloat() else 0f, 86.dp, 10.dp, p.accent, p.track) {
            Text(if (planned > 0) "$done/$planned" else "–", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when { off -> "Day off"; met -> "Goal met 🎉"; planned == 0 -> "No goal today"; else -> "${planned - done} to go" },
                color = p.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold,
            )
            Text(
                "🔥 $streak-day streak" + (if (s.freezes > 0) "  ·  ❄ ${s.freezes}" else "") + (if (extra > 0) "  ·  +$extra extra" else "") +
                    "  ·  ⏱ ${Focus.label(Focus.focusToday(s, today))}" + (if (s.focusGoalMin > 0) " / ${Focus.label(s.focusGoalMin)}" else " focused"),
                color = p.soft, fontSize = 14.sp,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button2("⏱ Focus", filled = true, onClick = { a.focus(null) })
                Button2("+ Countdown", onClick = onCountdown)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (off) Button2("End day off", onClick = { a.change(null) { Rules.endBreak(it) } })
                else Button2("Take today off", onClick = onBreak)
                if (s.tasks.any { it.done }) Button2("Clear finished", onClick = { a.change("Finished tasks cleared") { Rules.clearDone(it) } })
            }
        }
    }
}

@Composable
private fun CountdownRow(s: TodoState, today: Long, onEdit: (Countdown) -> Unit, onAdd: () -> Unit) {
    val p = LocalP.current
    val list = Countdowns.upcoming(s, today)
    if (list.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        list.forEach { c ->
            val tint = Color(c.color)
            val n = c.day - today
            Row(
                Modifier.clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = if (p.glass) 0.35f else 0.18f))
                    .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(16.dp)).clickable { onEdit(c) }.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(c.emoji, fontSize = 22.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(c.name, color = p.ink, fontSize = 13.sp, maxLines = 1)
                    Text(when (n) { 0L -> "Today"; 1L -> "Tomorrow"; else -> "$n days" }, color = if (n <= 3) High else p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, p.track, RoundedCornerShape(16.dp)).clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
            Text("+", color = p.soft, fontSize = 24.sp)
        }
    }
}

@Composable
private fun TaskRow(t: Task, list: TaskList?, today: Long, showDay: Boolean, a: Actions) {
    val p = LocalP.current
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (hovered) (if (p.glass) Color.White.copy(alpha = 0.08f) else p.box.copy(alpha = 0.6f)) else Color.Transparent)
            .hoverable(hover).clickable { a.edit(t) }.padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape)
                .background(if (t.done) p.accent else Color.Transparent)
                .border(2.dp, if (t.done) p.accent else if (t.priority == Priority.HIGH) High else p.soft, CircleShape)
                .clickable { a.toggle(t.id) },
            contentAlignment = Alignment.Center,
        ) { if (t.done) Text("✓", color = p.onAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.text, color = if (t.done) p.soft else p.ink, fontSize = 15.sp, maxLines = 2,
                textDecoration = if (t.done) TextDecoration.LineThrough else null,
            )
            val bits = buildList {
                if (showDay && t.dueDay != null) add(dayText(t.dueDay, today))
                t.dueMinute?.let { add(timeText(it)) }
                val carried = Rules.carriedDays(t)
                if (!t.done && carried > 0) add("Carried over $carried day" + if (carried > 1) "s" else "")
                if (t.repeat != Repeat.NONE) add("↻ " + repeatText(t.repeat))
                if (t.steps.isNotEmpty()) add("☰ ${t.steps.count { it.done }}/${t.steps.size}")
                if (t.focusMin > 0) add("⏱ " + Focus.label(t.focusMin))
                if (t.priority == Priority.HIGH) add("High")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (list != null && list.id != 1L) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(list.color)))
                    Spacer(Modifier.width(5.dp))
                    Text(list.name + if (bits.isNotEmpty()) "  ·  " else "", color = p.soft, fontSize = 12.sp)
                }
                if (bits.isNotEmpty()) Text(bits.joinToString("  ·  "), color = if (!t.done && Rules.carriedDays(t) > 0) High.copy(alpha = 0.85f) else p.soft, fontSize = 12.sp)
            }
        }
        Row(Modifier.alpha(if (hovered && !t.done) 1f else 0f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("▶ Focus", color = p.accent, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = hovered && !t.done) { a.focus(t) }.padding(horizontal = 8.dp, vertical = 6.dp))
            Text("Delete", color = High, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = hovered && !t.done) { a.change("Task deleted") { Rules.delete(it, t.id) } }.padding(horizontal = 8.dp, vertical = 6.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(if (t.done) "+${t.xpGiven}" else "+${Rules.xpFor(t.priority)}", color = if (t.done) p.accent else p.soft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BreakDialog(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalP.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Take today off?") },
        text = {
            Column {
                Text("Today's tasks move to tomorrow, reminders stay quiet, and your streak is safe.", color = p.soft)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Rest", "Travel", "Sick", "Family").forEach { r -> Chip(r, false, { onPick(r) }) }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onPick("Day off") }) { Text("Take today off", color = p.accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", color = p.ink) } },
    )
}
