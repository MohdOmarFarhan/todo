package com.prismtechbd.leveluptodo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Priority
import com.prismtechbd.leveluptodo.data.Remind
import com.prismtechbd.leveluptodo.data.Repeat
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.Countdown
import com.prismtechbd.leveluptodo.data.Countdowns
import com.prismtechbd.leveluptodo.data.TaskList
import com.prismtechbd.leveluptodo.data.TodoState

private sealed interface Filter {
    data object All : Filter
    data object Today : Filter
    data object Upcoming : Filter
    data class InList(val id: Long) : Filter
}

@Composable
fun TasksTab(
    s: TodoState,
    onToggle: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onEdit: (Task) -> Unit,
    onClear: () -> Unit,
    onAdd: () -> Unit,
    onBreak: (String) -> Unit,
    onEndBreak: () -> Unit,
    onDismissNotice: () -> Unit,
    onFocus: (Task?) -> Unit,
    onCountdown: ((TodoState) -> TodoState) -> Unit = {},
) {
    val p = LocalPalette.current
    val today = Rules.today()
    var filter by remember { mutableStateOf<Filter>(Filter.All) }
    var askBreak by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var editCd by remember { mutableStateOf<Countdown?>(null) }
    var newCd by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val lists = s.lists.associateBy { it.id }

    fun matches(t: Task): Boolean {
        val q = query.trim()
        if (!searching || q.isEmpty()) return true
        return t.text.contains(q, true) || t.notes.contains(q, true) || t.steps.any { it.text.contains(q, true) }
    }
    fun inFilter(t: Task) = matches(t) && ((filter as? Filter.InList)?.let { t.listId == it.id } ?: true)
    val todayOpen = s.tasks.filter { !it.done && it.dueDay != null && it.dueDay <= today && inFilter(it) }
        .sortedWith(compareBy<Task> { it.dueMinute ?: Int.MAX_VALUE }.thenByDescending { it.priority }.thenBy { it.id })
    val todayDone = s.tasks.filter { it.done && it.doneDay == today && inFilter(it) }
    val upcoming = s.tasks.filter { !it.done && it.dueDay != null && it.dueDay > today && inFilter(it) }
        .sortedWith(compareBy<Task> { it.dueDay }.thenBy { it.dueMinute ?: Int.MAX_VALUE }.thenByDescending { it.priority })
    val noDate = s.tasks.filter { !it.done && it.dueDay == null && inFilter(it) }.sortedByDescending { it.priority }

    val showToday = filter != Filter.Upcoming
    val showUpcoming = filter != Filter.Today
    val showNoDate = filter == Filter.All || filter is Filter.InList
    val onBreakToday = Rules.onBreak(s, today)
    val planned = Rules.plannedToday(s, today)

    Column(Modifier.fillMaxSize()) {
        Header(s, today, onClear, onTakeBreak = { askBreak = true }, onEndBreak = onEndBreak, onFocus = { onFocus(null) }, onSearch = { searching = !searching; query = "" }, onAddCountdown = { newCd = true })
        CountdownStrip(s) { c -> if (c == null) newCd = true else editCd = c }

        // Banners: a day off, a freeze that saved the streak, or an empty day.
        when {
            onBreakToday -> Banner(
                "Taking today off" + (s.breaks[today]?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""),
                "Your streak is paused, not broken. Today's tasks moved to tomorrow.",
                Color(0xFF2E7D4F), "Undo", onEndBreak,
            )
            s.freezeNotice == today -> Banner(
                "A streak freeze saved your streak",
                "You missed a day, so a freeze covered it. ${s.freezes} left.",
                Color(0xFF3D7DD8), "OK", onDismissNotice,
            )
            planned == 0 && filter != Filter.Upcoming -> Banner(
                "No tasks today?",
                "Plan your day, or take today off to keep your streak safe.",
                p.accent, "Take today off", { askBreak = true }, secondLabel = "Add a task", onSecond = onAdd,
            )
        }

        if (searching) {
            androidx.compose.material3.OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search tasks, notes and steps", color = p.soft) },
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedBorderColor = p.accent, unfocusedBorderColor = p.track, focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.accent),
                trailingIcon = { androidx.compose.material3.IconButton(onClick = { searching = false; query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Close search", tint = p.soft) } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelChip("All", filter == Filter.All, { filter = Filter.All })
            SelChip("Today", filter == Filter.Today, { filter = Filter.Today })
            SelChip("Upcoming", filter == Filter.Upcoming, { filter = Filter.Upcoming })
            s.lists.forEach { l -> SelChip(l.name, filter == Filter.InList(l.id), { filter = Filter.InList(l.id) }, dot = Color(l.color)) }
        }

        val empty = (!showToday || (todayOpen.isEmpty() && todayDone.isEmpty())) && (!showUpcoming || upcoming.isEmpty()) && (!showNoDate || noDate.isEmpty())
        if (empty) {
            Box(Modifier.weight(1f).fillMaxWidth().group(p).padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Nothing here yet", color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text("Tap + to add a task", color = p.soft, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth().pane(p)) {
                fun LazyListScope.rows(tasks: List<Task>, showDay: Boolean) {
                    items(tasks, key = { it.id }) { t ->
                        TaskRow(t, lists[t.listId], today, showDay, onToggle, onDelete, onEdit, onFocus, Modifier.animateItem())
                    }
                }
                if (showToday && (todayOpen.isNotEmpty() || todayDone.isNotEmpty())) {
                    item(key = "h-today") { SectionLabel("Today") }
                    rows(todayOpen, false)
                    rows(todayDone, false)
                }
                if (showUpcoming && upcoming.isNotEmpty()) {
                    upcoming.groupBy { it.dueDay!! }.forEach { (day, group) ->
                        item(key = "h-$day") { SectionLabel(dayLabel(day, today)) }
                        rows(group, false)
                    }
                }
                if (showNoDate && noDate.isNotEmpty()) {
                    item(key = "h-none") { SectionLabel("No date") }
                    rows(noDate, false)
                }
                item(key = "end") { Spacer(Modifier.height(88.dp)) }
            }
        }
    }

    if (newCd || editCd != null) {
        CountdownDialog(
            editCd,
            onSave = { c -> newCd = false; editCd = null; onCountdown { Countdowns.save(it, c) } },
            onDelete = { id -> newCd = false; editCd = null; onCountdown { Countdowns.delete(it, id) } },
            onDismiss = { newCd = false; editCd = null },
        )
    }
    if (askBreak) {
        val reasons = listOf("No reason", "Sick", "Travel", "Family", "Rest", "Exam break")
        PickDialog(
            title = "Take today off?",
            options = reasons.map { it to false },
            onPick = { i -> askBreak = false; onBreak(if (i == 0) "" else reasons[i]) },
            onDismiss = { askBreak = false },
        )
    }
}

@Composable
private fun Banner(title: String, text: String, color: Color, action: String, onAction: () -> Unit, secondLabel: String? = null, onSecond: () -> Unit = {}) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = if (p.glass) 0.35f else 0.16f))
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 4.dp),
    ) {
        Text(title, color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(text, color = p.soft, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (secondLabel != null) androidx.compose.material3.TextButton(onClick = onSecond) { Text(secondLabel, color = p.ink, fontWeight = FontWeight.Bold) }
            androidx.compose.material3.TextButton(onClick = onAction) { Text(action, color = p.ink, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun GoalRing(done: Int, planned: Int, size: Int = 76) {
    val p = LocalPalette.current
    val frac by animateFloatAsState(if (planned == 0) 0f else (done.toFloat() / planned).coerceIn(0f, 1f), tween(600), label = "ring")
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(size.dp)) {
            val stroke = 8.dp.toPx()
            val inset = stroke / 2
            val arc = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            val tl = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(p.track, 0f, 360f, false, tl, arc, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
            if (frac > 0f) drawArc(p.accent, -90f, 360f * frac, false, tl, arc, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        if (planned == 0) Text("–", color = p.soft, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        else Text("$done/$planned", color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Header(s: TodoState, today: Long, onClear: () -> Unit, onTakeBreak: () -> Unit, onEndBreak: () -> Unit, onFocus: () -> Unit, onSearch: () -> Unit, onAddCountdown: () -> Unit) {
    val p = LocalPalette.current
    val planned = Rules.plannedToday(s, today)
    val doneDue = Rules.doneDueToday(s, today)
    val extra = Rules.extraToday(s, today)
    val left = planned - doneDue
    val goal = Rules.goalMet(s, today)
    val doneAny = s.tasks.count { it.done }
    val party = Rules.partyActive(s)
    val lvl = Rules.level(s.xp)
    val onBreak = Rules.onBreak(s, today)
    var menu by remember { mutableStateOf(false) }
    val hero = when {
        onBreak -> "Day off"
        goal -> "Goal met"
        planned == 0 -> "No goal today"
        else -> "$left to go"
    }
    val sub = when {
        onBreak -> "Enjoy it. Back tomorrow."
        goal -> "+${Rules.XP_GOAL} XP goal bonus" + if (extra > 0) " · +$extra extra" else ""
        planned == 0 -> if (extra > 0) "$extra done anyway" else "Add a task for today"
        left == 1 -> "1 more to meet today's goal"
        else -> "$left more to meet today's goal" + if (extra > 0) " · +$extra extra" else ""
    }
    val progress by animateFloatAsState(
        targetValue = if (party) 1f else Rules.into(s.xp) / Rules.need(lvl).toFloat(),
        animationSpec = tween(700), label = "xp",
    )
    Column(Modifier.fillMaxWidth().pane(p).padding(start = if (p.glass) 16.dp else 20.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_flame), contentDescription = null, tint = p.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("${Rules.streak(s, today)}-day streak", color = p.soft, fontSize = 15.sp)
            repeat(s.freezes) { Text(" ❄", color = Color(0xFF3D7DD8), fontSize = 14.sp) }
            Spacer(Modifier.weight(1f))
            Text(
                "Lv $lvl · ${Rules.title(lvl)}",
                color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (p.glass) Color.White.copy(alpha = 0.18f) else p.box).padding(horizontal = 10.dp, vertical = 4.dp),
            )
            androidx.compose.material3.IconButton(onClick = onSearch) {
                Icon(painterResource(R.drawable.ic_search), contentDescription = "Search", tint = p.ink, modifier = Modifier.size(22.dp))
            }
            Box {
                androidx.compose.material3.IconButton(onClick = { menu = true }) {
                    Icon(painterResource(R.drawable.ic_more), contentDescription = "More", tint = p.ink)
                }
                androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Start a focus session") },
                        onClick = { menu = false; onFocus() },
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Add a countdown") },
                        onClick = { menu = false; onAddCountdown() },
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(if (onBreak) "End day off" else "Take today off") },
                        onClick = { menu = false; if (onBreak) onEndBreak() else onTakeBreak() },
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Clear finished tasks") }, enabled = doneAny > 0,
                        onClick = { menu = false; onClear() },
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            GoalRing(doneDue, planned)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = hero,
                    transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
                    label = "hero",
                ) { text -> Text(text, color = p.ink, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                Text(sub, color = if (goal) p.accent else p.soft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().padding(end = 16.dp).height(8.dp).clip(CircleShape).background(p.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceAtLeast(0.03f)).clip(CircleShape).background(p.accent))
        }
        Row(Modifier.padding(top = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (party) "Level ${s.partyLevel} reached" else "${Rules.into(s.xp)}/${Rules.need(lvl)} XP to level ${lvl + 1}",
                color = if (party) p.accent else p.soft, fontSize = 12.sp, modifier = Modifier.weight(1f),
            )
            val fm = com.prismtechbd.leveluptodo.data.Focus.focusToday(s, today)
            Text(
                "⏱ " + com.prismtechbd.leveluptodo.data.Focus.label(fm) + if (s.focusGoalMin > 0) " / " + com.prismtechbd.leveluptodo.data.Focus.label(s.focusGoalMin) else " focused",
                color = if (s.focusGoalMin > 0 && fm >= s.focusGoalMin) p.accent else p.soft, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onFocus).padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskRow(
    t: Task, list: TaskList?, today: Long, showDay: Boolean,
    onToggle: (Long) -> Unit, onDelete: (Long) -> Unit, onEdit: (Task) -> Unit, onFocus: (Task?) -> Unit, modifier: Modifier,
) {
    val p = LocalPalette.current
    val swipe = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        when (v) {
            SwipeToDismissBoxValue.StartToEnd -> onToggle(t.id)
            SwipeToDismissBoxValue.EndToStart -> onDelete(t.id)
            else -> Unit
        }
        false
    })
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        backgroundContent = {
            val toEnd = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val toStart = swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Row(
                Modifier.fillMaxSize().background(
                    when { toEnd -> Color(0xFF2E7D4F); toStart -> HighColor; else -> Color.Transparent }
                ).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (toStart) Arrangement.End else Arrangement.Start,
            ) {
                if (toEnd) { Icon(Icons.Filled.Check, null, tint = Color.White); Spacer(Modifier.width(6.dp)); Text(if (t.done) "Not done" else "Done", color = Color.White) }
                if (toStart) { Text("Delete", color = Color.White); Spacer(Modifier.width(6.dp)); Icon(Icons.Filled.Delete, null, tint = Color.White) }
            }
        },
    ) {
        TaskRowContent(t, list, today, showDay, onToggle, onEdit, onFocus, p)
    }
}

@Composable
private fun TaskRowContent(t: Task, list: TaskList?, today: Long, showDay: Boolean, onToggle: (Long) -> Unit, onEdit: (Task) -> Unit, onFocus: (Task?) -> Unit, p: Palette) {
    val checkScale by animateFloatAsState(
        targetValue = if (t.done) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium), label = "check",
    )
    val ring = when (t.priority) { Priority.HIGH -> HighColor; Priority.LOW -> p.soft.copy(alpha = 0.55f); else -> p.soft }
    Row(
        Modifier.fillMaxWidth()
            .background(if (p.glass) Color.Transparent else p.ground)
            .clickable { onEdit(t) }
            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).clickable { onToggle(t.id) }, contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(24.dp).clip(CircleShape)
                    .then(if (t.done) Modifier.background(p.accent) else Modifier.border(2.dp, ring, CircleShape)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = if (t.done) "Done" else "Not done", tint = p.onAccent, modifier = Modifier.size(16.dp).scale(checkScale))
            }
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(
                t.text,
                color = if (t.done) p.soft else p.ink, fontSize = 16.sp,
                textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val carried = Rules.carriedDays(t)
            val bits = buildList {
                if (t.dueMinute != null) add(R.drawable.ic_clock to timeLabel(t.dueMinute))
                if (showDay && t.dueDay != null) add(R.drawable.ic_clock to dayLabel(t.dueDay, today))
                if (t.remind != Remind.OFF && !t.done) add(R.drawable.ic_bell to "")
                if (t.repeat != Repeat.NONE) add(R.drawable.ic_repeat to repeatLabel(t.repeat))
                if (t.priority == Priority.HIGH) add(R.drawable.ic_flag to "High")
                if (t.steps.isNotEmpty()) add(R.drawable.ic_list to "${t.steps.count { it.done }}/${t.steps.size}")
                if (t.focusMin > 0) add(R.drawable.ic_clock to com.prismtechbd.leveluptodo.data.Focus.label(t.focusMin))
            }
            if (bits.isNotEmpty() || list != null || carried > 0) {
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    bits.forEach { (icon, label) ->
                        val tint = if (icon == R.drawable.ic_flag) HighColor else p.soft
                        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(13.dp))
                        if (label.isNotEmpty()) Text(" $label", color = tint, fontSize = 12.sp, maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                    }
                    if (list != null) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(list.color)))
                        Text(" ${list.name}", color = p.soft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (carried > 0 && !t.done) {
                    Text("Carried over ${carried} day${if (carried > 1) "s" else ""}", color = HighColor.copy(alpha = 0.9f), fontSize = 12.sp)
                }
            }
        }
        if (!t.done) {
            androidx.compose.material3.IconButton(onClick = { onFocus(t) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Focus on this task", tint = p.accent, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            if (t.done) "+${t.xpGiven}" else "+${Rules.xpFor(t.priority)}",
            color = if (t.done) p.accent else p.soft, fontSize = 13.sp, fontWeight = if (t.done) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
