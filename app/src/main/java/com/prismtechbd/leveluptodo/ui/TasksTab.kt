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
import androidx.compose.material.icons.filled.Delete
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
import com.prismtechbd.leveluptodo.data.TaskList
import com.prismtechbd.leveluptodo.data.TodoState

private sealed interface Filter {
    data object All : Filter
    data object Today : Filter
    data object Upcoming : Filter
    data class InList(val id: Long) : Filter
}

@Composable
fun TasksTab(s: TodoState, onToggle: (Long) -> Unit, onDelete: (Long) -> Unit, onEdit: (Task) -> Unit, onClear: () -> Unit) {
    val p = LocalPalette.current
    val today = Rules.today()
    var filter by remember { mutableStateOf<Filter>(Filter.All) }
    val lists = s.lists.associateBy { it.id }

    fun inFilter(t: Task) = (filter as? Filter.InList)?.let { t.listId == it.id } ?: true
    val todayOpen = s.tasks.filter { !it.done && it.dueDay != null && it.dueDay <= today && inFilter(it) }
        .sortedWith(compareBy<Task> { it.dueMinute ?: Int.MAX_VALUE }.thenByDescending { it.priority }.thenBy { it.id })
    val todayDone = s.tasks.filter { it.done && it.doneDay == today && inFilter(it) }
    val upcoming = s.tasks.filter { !it.done && it.dueDay != null && it.dueDay > today && inFilter(it) }
        .sortedWith(compareBy<Task> { it.dueDay }.thenBy { it.dueMinute ?: Int.MAX_VALUE }.thenByDescending { it.priority })
    val noDate = s.tasks.filter { !it.done && it.dueDay == null && inFilter(it) }.sortedByDescending { it.priority }

    val showToday = filter != Filter.Upcoming
    val showUpcoming = filter != Filter.Today
    val showNoDate = filter == Filter.All || filter is Filter.InList

    Column(Modifier.fillMaxSize()) {
        Header(s, today, onClear)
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
                        TaskRow(t, lists[t.listId], today, showDay, onToggle, onDelete, onEdit, Modifier.animateItem())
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
}

@Composable
private fun Header(s: TodoState, today: Long, onClear: () -> Unit) {
    val p = LocalPalette.current
    val todays = s.tasks.filter { Rules.isToday(it, today) }
    val left = todays.count { !it.done }
    val doneToday = s.tasks.count { it.done }
    val allDone = todays.isNotEmpty() && left == 0
    val party = Rules.partyActive(s)
    val hero = when {
        allDone -> "All done"
        left == 0 -> "Nothing due"
        else -> "$left to go"
    }
    val progress by animateFloatAsState(
        targetValue = if (allDone || party) 1f else Rules.into(s.xp) / Rules.PER_LEVEL.toFloat(),
        animationSpec = tween(700), label = "xp",
    )
    Column(Modifier.fillMaxWidth().pane(p).padding(start = if (p.glass) 16.dp else 20.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_flame), contentDescription = null, tint = p.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("${Rules.streak(s, today)}-day streak", color = p.soft, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(
                "Level ${Rules.level(s.xp)}",
                color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (p.glass) Color.White.copy(alpha = 0.18f) else p.box).padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Spacer(Modifier.width(4.dp))
            androidx.compose.material3.IconButton(onClick = onClear, enabled = doneToday > 0) {
                Icon(painterResource(R.drawable.ic_clear_done), contentDescription = "Clear finished", tint = if (doneToday > 0) p.ink else p.track, modifier = Modifier.size(22.dp))
            }
        }
        AnimatedContent(
            targetState = hero,
            transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
            label = "hero",
        ) { text -> Text(text, color = p.ink, fontSize = 36.sp, fontWeight = FontWeight.Bold) }
        Text(
            if (party) "Level ${s.partyLevel} reached" else "${Rules.into(s.xp)}/${Rules.PER_LEVEL} XP to level ${Rules.level(s.xp) + 1}",
            color = if (party) p.accent else p.soft, fontSize = 14.sp, fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().padding(end = 8.dp).height(8.dp).clip(CircleShape).background(p.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceAtLeast(0.03f)).clip(CircleShape).background(p.accent))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskRow(
    t: Task, list: TaskList?, today: Long, showDay: Boolean,
    onToggle: (Long) -> Unit, onDelete: (Long) -> Unit, onEdit: (Task) -> Unit, modifier: Modifier,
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
        TaskRowContent(t, list, today, showDay, onToggle, onEdit, p)
    }
}

@Composable
private fun TaskRowContent(t: Task, list: TaskList?, today: Long, showDay: Boolean, onToggle: (Long) -> Unit, onEdit: (Task) -> Unit, p: Palette) {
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
        Text(
            if (t.done) "+${t.xpGiven}" else "+${Rules.xpFor(t.priority)}",
            color = if (t.done) p.accent else p.soft, fontSize = 13.sp, fontWeight = if (t.done) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
