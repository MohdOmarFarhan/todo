package com.prismtechbd.leveluptodo.pc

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.prismtechbd.leveluptodo.data.Step
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The task panel on the right: add or edit. */
@Composable
fun Editor(s: TodoState, task: Task?, onSave: (Task, String) -> Unit, onDelete: (Long) -> Unit, onClose: () -> Unit, onFocus: (Task) -> Unit) {
    key(task?.id ?: -1L) { EditorBody(s, task, onSave, onDelete, onClose, onFocus) }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun EditorBody(s: TodoState, task: Task?, onSave: (Task, String) -> Unit, onDelete: (Long) -> Unit, onClose: () -> Unit, onFocus: (Task) -> Unit) {
    val p = LocalP.current
    val today = Rules.today()
    val base = task ?: Task(id = -1, text = "", dueDay = today, remind = s.defaultRemind)
    val isNew = task == null
    var text by remember { mutableStateOf(base.text) }
    var notes by remember { mutableStateOf(base.notes) }
    var day by remember { mutableStateOf(base.dueDay) }
    var minute by remember { mutableStateOf(base.dueMinute) }
    var remind by remember { mutableStateOf(base.remind) }
    var priority by remember { mutableStateOf(base.priority) }
    var repeat by remember { mutableStateOf(base.repeat) }
    var listName by remember { mutableStateOf(if (isNew) "" else s.lists.firstOrNull { it.id == base.listId }?.name ?: "") }
    val steps = remember { mutableStateListOf<Step>().apply { addAll(base.steps) } }
    var newStep by remember { mutableStateOf("") }
    var tempId by remember { mutableLongStateOf(-1L) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    fun addStep() { if (newStep.isNotBlank()) { steps.add(Step(tempId, newStep.trim())); tempId--; newStep = "" } }
    fun save() {
        if (text.isBlank()) { error = true; return }
        addStep()
        onSave(base.copy(text = text, notes = notes, dueDay = day, dueMinute = if (day == null) null else minute, remind = if (day == null) Remind.OFF else remind, priority = priority, repeat = repeat, steps = steps.toList()), listName)
    }

    Column(
        Modifier.width(400.dp).fillMaxHeight().background(if (p.glass) Color.White.copy(alpha = 0.07f) else p.box.copy(alpha = 0.45f))
            .verticalScroll(rememberScrollState()).padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (isNew) "New task" else "Edit task", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("✕", color = p.soft, fontSize = 18.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text, onValueChange = { text = it; error = false }, placeholder = { Text("What needs doing?", color = p.soft) },
            isError = error, shape = RoundedCornerShape(14.dp), colors = fieldColors(p), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = notes, onValueChange = { notes = it }, placeholder = { Text("Notes", color = p.soft) }, minLines = 2,
            shape = RoundedCornerShape(14.dp), colors = fieldColors(p), modifier = Modifier.fillMaxWidth(),
        )

        Label(if (steps.isEmpty()) "Steps · +${Rules.XP_STEP} XP each" else "Steps · ${steps.count { it.done }} of ${steps.size}")
        steps.forEachIndexed { i, st ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(st.done, { steps[i] = st.copy(done = it) }, colors = CheckboxDefaults.colors(checkedColor = p.accent, uncheckedColor = p.soft, checkmarkColor = p.onAccent))
                Text(st.text, color = if (st.done) p.soft else p.ink, fontSize = 14.sp, textDecoration = if (st.done) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
                Text("✕", color = p.soft, modifier = Modifier.clip(CircleShape).clickable { steps.removeAt(i) }.padding(6.dp))
            }
        }
        OutlinedTextField(
            value = newStep, onValueChange = { newStep = it }, singleLine = true, placeholder = { Text("Add a step, press Enter", color = p.soft) },
            shape = RoundedCornerShape(14.dp), colors = fieldColors(p),
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Enter) { addStep(); true } else false },
        )

        Label("Due date")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Today", day == today, { day = today })
            Chip("Tomorrow", day == today + 1, { day = today + 1 })
            Chip("Next week", day == today + 7, { day = today + 7 })
            Chip("No date", day == null, { day = null })
            val custom = day != null && day != today && day != today + 1 && day != today + 7
            Chip(if (custom) dayText(day!!, today) else "Pick a date…", custom, { pickDate = true })
        }
        if (day != null) {
            Label("Time")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Any time", minute == null, { minute = null })
                Chip(minute?.let { timeText(it) } ?: "Set a time…", minute != null, { pickTime = true })
            }
            Label("Reminder")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Remind.options.forEach { r ->
                    Chip(remindText(r), remind == r, { remind = r; if (r >= 0 && minute == null) pickTime = true })
                }
            }
            if (remind >= 0 && minute == null) Text("Pick a time so the reminder knows when to ring.", color = High, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }

        Label("Priority")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Low · +5", priority == Priority.LOW, { priority = Priority.LOW })
            Chip("Normal · +10", priority == Priority.NORMAL, { priority = Priority.NORMAL })
            Chip("High · +20", priority == Priority.HIGH, { priority = Priority.HIGH }, dot = High)
        }

        Label("List")
        OutlinedTextField(
            value = listName, onValueChange = { listName = it }, singleLine = true, placeholder = { Text("Empty = Personal", color = p.soft) },
            shape = RoundedCornerShape(14.dp), colors = fieldColors(p), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            s.lists.forEach { l -> Chip(l.name, listName.equals(l.name, true), { listName = l.name }, dot = Color(l.color)) }
        }

        Label("Repeat")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Repeat.all.forEach { r -> Chip(repeatText(r), repeat == r, { repeat = r; if (r != Repeat.NONE && day == null) day = today }) }
        }

        Spacer(Modifier.height(22.dp))
        if (!isNew && !base.done) {
            Button2("▶ Start focus on this task" + if (base.focusMin > 0) " · ${Focus.label(base.focusMin)} so far" else "", modifier = Modifier.fillMaxWidth(), onClick = { onFocus(base) })
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isNew) Button2("Delete", color = High, onClick = { onDelete(base.id) })
            Button2(if (isNew) "Add task" else "Save", filled = true, modifier = Modifier.weight(1f), onClick = ::save)
        }
    }

    if (pickDate) {
        val st = rememberDatePickerState(initialSelectedDateMillis = (day ?: today) * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = { st.selectedDateMillis?.let { day = it / 86_400_000L }; pickDate = false }) { Text("OK", color = p.accent) } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel", color = p.ink) } },
        ) { DatePicker(st) }
    }
    if (pickTime) {
        val st = rememberTimePickerState(initialHour = (minute ?: 17 * 60) / 60, initialMinute = (minute ?: 0) % 60, is24Hour = false)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text("Set a time") },
            text = { TimePicker(st) },
            confirmButton = { TextButton(onClick = { minute = st.hour * 60 + st.minute; pickTime = false }) { Text("OK", color = p.accent) } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel", color = p.ink) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CountdownDialog(c: Countdown?, onSave: (Countdown) -> Unit, onDelete: (Long) -> Unit, onDismiss: () -> Unit) {
    val p = LocalP.current
    val today = Rules.today()
    var name by remember { mutableStateOf(c?.name ?: "") }
    var day by remember { mutableLongStateOf(c?.day ?: (today + 7)) }
    var emoji by remember { mutableStateOf(c?.emoji ?: Countdowns.emojis.first()) }
    var color by remember { mutableLongStateOf(c?.color ?: Countdowns.colors.first()) }
    var pick by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (c == null) "New countdown" else "Edit countdown") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; error = false }, singleLine = true, isError = error,
                    placeholder = { Text("e.g. Electronics final", color = p.soft) }, shape = RoundedCornerShape(14.dp), colors = fieldColors(p),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, p.track, RoundedCornerShape(14.dp)).clickable { pick = true }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")), color = p.ink, modifier = Modifier.weight(1f))
                    Text(Countdowns.left(day, today), color = p.soft, fontSize = 13.sp)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Countdowns.emojis.forEach { e ->
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(if (e == emoji) p.accent.copy(alpha = 0.25f) else Color.Transparent)
                                .border(1.dp, if (e == emoji) p.accent else p.track, RoundedCornerShape(10.dp)).clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 18.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Countdowns.colors.forEach { col ->
                        Box(Modifier.size(28.dp).clip(CircleShape).background(Color(col)).border(if (col == color) 3.dp else 0.dp, p.ink, CircleShape).clickable { color = col })
                    }
                }
                if (c != null) Text("Delete countdown", color = High, fontSize = 14.sp, modifier = Modifier.clickable { onDelete(c.id) })
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isBlank()) error = true else onSave(Countdown(id = c?.id ?: 0, name = name.trim(), day = day, emoji = emoji, color = color)) }) {
                Text("Save", color = p.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = p.ink) } },
    )
    if (pick) {
        val st = rememberDatePickerState(initialSelectedDateMillis = day * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pick = false },
            confirmButton = { TextButton(onClick = { st.selectedDateMillis?.let { day = maxOf(today, it / 86_400_000L) }; pick = false }) { Text("OK", color = p.accent) } },
            dismissButton = { TextButton(onClick = { pick = false }) { Text("Cancel", color = p.ink) } },
        ) { DatePicker(st) }
    }
}
