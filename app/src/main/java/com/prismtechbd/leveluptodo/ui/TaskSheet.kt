@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.prismtechbd.leveluptodo.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Priority
import com.prismtechbd.leveluptodo.data.Remind
import com.prismtechbd.leveluptodo.data.Repeat
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.delay
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskSheet(
    s: TodoState,
    task: Task?,
    onSave: (Task, String) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
    onFocus: (Task) -> Unit = {},
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val today = Rules.today()
    val isNew = task == null
    val base = task ?: Task(id = -1, text = "", dueDay = today, remind = s.defaultRemind)

    var text by remember { mutableStateOf(base.text) }
    var notes by remember { mutableStateOf(base.notes) }
    var dueDay by remember { mutableStateOf(base.dueDay) }
    var dueMinute by remember { mutableStateOf(base.dueMinute) }
    var remind by remember { mutableIntStateOf(base.remind) }
    var priority by remember { mutableIntStateOf(base.priority) }
    var repeat by remember { mutableStateOf(base.repeat) }
    var listName by remember { mutableStateOf(if (isNew) "" else s.lists.firstOrNull { it.id == base.listId }?.name ?: "") }
    var error by remember { mutableStateOf(false) }
    val steps = remember { androidx.compose.runtime.mutableStateListOf<com.prismtechbd.leveluptodo.data.Step>().apply { addAll(base.steps) } }
    var newStep by remember { mutableStateOf("") }
    var tempId by remember { mutableStateOf(-1L) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { if (isNew) { delay(300); runCatching { focus.requestFocus() } } }

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = p.accent, unfocusedBorderColor = p.track,
        focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.accent,
        focusedLabelColor = p.accent, unfocusedLabelColor = p.soft,
    )

    var estimate by remember { mutableStateOf(base.estimate) }
    var customEst by remember { mutableStateOf(false) }

    fun save() {
        if (text.isBlank()) { error = true; return }
        val day = if (repeat != Repeat.NONE && dueDay == null) today else dueDay
        onSave(
            base.copy(
                text = text, notes = notes, dueDay = day, dueMinute = if (day == null) null else dueMinute,
                remind = if (day == null) Remind.OFF else remind, priority = priority, repeat = repeat, estimate = estimate,
                steps = (steps + if (newStep.isNotBlank()) listOf(com.prismtechbd.leveluptodo.data.Step(tempId, newStep.trim())) else emptyList()).toList(),
            ),
            listName,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground,
        contentColor = p.ink,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(bottom = 16.dp),
        ) {
            Text(if (isNew) "New task" else "Edit task", color = p.soft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = text, onValueChange = { text = it; error = false },
                placeholder = { Text("What do you need to do?", color = p.soft) },
                isError = error,
                supportingText = if (error) ({ Text("Type a task first", color = HighColor) }) else null,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp), colors = fieldColors,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = notes, onValueChange = { notes = it },
                placeholder = { Text("Notes", color = p.soft) }, minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )

            // Steps: a checklist inside the task, +2 XP for each step ticked.
            Label(R.drawable.ic_list, if (steps.isEmpty()) "Steps" else "Steps · ${steps.count { it.done }} of ${steps.size}")
            steps.forEachIndexed { i, st ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(
                        checked = st.done, onCheckedChange = { steps[i] = st.copy(done = it) },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = p.accent, uncheckedColor = p.soft, checkmarkColor = p.onAccent),
                    )
                    Text(
                        st.text, color = if (st.done) p.soft else p.ink, fontSize = 15.sp, modifier = Modifier.weight(1f),
                        textDecoration = if (st.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                    )
                    IconButton(onClick = { steps.removeAt(i) }) { Icon(Icons.Filled.Close, contentDescription = "Remove step", tint = p.soft, modifier = Modifier.size(18.dp)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newStep, onValueChange = { newStep = it }, singleLine = true,
                    placeholder = { Text("Add a step", color = p.soft) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                        if (newStep.isNotBlank()) { steps.add(com.prismtechbd.leveluptodo.data.Step(tempId, newStep.trim())); tempId--; newStep = "" }
                    }),
                    shape = RoundedCornerShape(14.dp), colors = fieldColors, modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { if (newStep.isNotBlank()) { steps.add(com.prismtechbd.leveluptodo.data.Step(tempId, newStep.trim())); tempId--; newStep = "" } }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add step", tint = p.accent)
                }
            }

            Label(R.drawable.ic_calendar, "Due date")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SelChip("Today", dueDay == today, { dueDay = today })
                SelChip("Tomorrow", dueDay == today + 1, { dueDay = today + 1 })
                SelChip("Next week", dueDay == today + 7, { dueDay = today + 7 })
                val custom = dueDay != null && dueDay !in listOf(today, today + 1, today + 7)
                SelChip(if (custom) dayLabel(dueDay!!, today) else "Pick date", custom, {
                    val d = LocalDate.ofEpochDay(dueDay ?: today)
                    DatePickerDialog(context, { _, y, m, day -> dueDay = LocalDate.of(y, m + 1, day).toEpochDay() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                })
                SelChip("No date", dueDay == null, { dueDay = null; dueMinute = null; remind = Remind.OFF; repeat = Repeat.NONE })
            }

            fun pickTime(after: () -> Unit = {}) {
                val m = dueMinute ?: (18 * 60)
                TimePickerDialog(context, { _, h, min -> dueMinute = h * 60 + min; after() }, m / 60, m % 60, false).show()
            }

            Label(R.drawable.ic_clock, "Time")
            val timeOn = dueDay != null
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(if (dueMinute != null) p.accent else if (p.glass) Color.White.copy(alpha = 0.1f) else p.box)
                    .border(1.5.dp, if (dueMinute != null) p.accent else p.track, RoundedCornerShape(16.dp))
                    .clickable(enabled = timeOn) { pickTime() }
                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ink = if (dueMinute != null) p.onAccent else p.ink
                val sub = if (dueMinute != null) p.onAccent.copy(alpha = 0.8f) else p.soft
                Icon(painterResource(R.drawable.ic_clock), null, tint = if (dueMinute != null) p.onAccent else p.accent, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    when {
                        !timeOn -> {
                            Text("Set a time", color = p.soft, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text("Pick a due date first", color = p.soft, fontSize = 12.sp)
                        }
                        dueMinute == null -> {
                            Text("Set a time", color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("When should this be done? Needed for an exact reminder.", color = sub, fontSize = 12.sp)
                        }
                        else -> {
                            Text("Due by " + timeLabel(dueMinute), color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Tap to change", color = sub, fontSize = 12.sp)
                        }
                    }
                }
                if (dueMinute != null) {
                    IconButton(onClick = { dueMinute = null }) { Icon(Icons.Filled.Close, contentDescription = "Clear time", tint = p.onAccent) }
                } else {
                    Icon(Icons.Filled.Add, null, tint = if (timeOn) p.accent else p.soft, modifier = Modifier.padding(end = 10.dp))
                }
            }

            Label(R.drawable.ic_bell, "Reminder")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Remind.options.forEach { r ->
                    SelChip(remindLabel(r), remind == r, {
                        remind = r
                        // A reminder tied to the due time needs a time: ask for one straight away.
                        if (r >= 0 && dueMinute == null) pickTime()
                    }, enabled = dueDay != null)
                }
            }
            val hint = when {
                dueDay == null -> "Pick a due date to get a reminder."
                remind == Remind.OFF -> null
                remind == Remind.MORNING -> "You'll be reminded at 9:00 AM, ${dayLabel(dueDay!!, today).lowercase()}."
                dueMinute == null -> "No time set, so you'll be reminded around 9:00 AM. Set a time above for an exact reminder."
                else -> {
                    val at = dueMinute!! - remind
                    val day = if (at < 0) dueDay!! - 1 else dueDay!!
                    "You'll be reminded at ${timeLabel((at + 1440) % 1440)}, ${dayLabel(day, today).lowercase()}."
                }
            }
            if (hint != null) {
                Text(hint, color = if (remind != Remind.OFF && dueMinute == null && remind >= 0) HighColor else p.soft, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }

            Label(R.drawable.ic_clock, "Estimated time" + if (estimate == null) " · guessing 30 min" else "")
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SelChip("Not sure", estimate == null, { estimate = null })
                com.prismtechbd.leveluptodo.data.Schedule.estimates.forEach { m -> SelChip(com.prismtechbd.leveluptodo.data.Schedule.label(m), estimate == m, { estimate = m }) }
                val custom = estimate != null && estimate !in com.prismtechbd.leveluptodo.data.Schedule.estimates
                SelChip(if (custom) com.prismtechbd.leveluptodo.data.Schedule.label(estimate!!) else "Custom…", custom, { customEst = true })
            }
            if (customEst) {
                var v by remember { mutableStateOf((estimate ?: 120).toFloat()) }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { customEst = false },
                    containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, titleContentColor = p.ink, textContentColor = p.ink,
                    title = { Text("Estimated time: " + com.prismtechbd.leveluptodo.data.Schedule.label(((v / 5).toInt() * 5).coerceAtLeast(5))) },
                    text = {
                        androidx.compose.material3.Slider(
                            value = v, onValueChange = { v = it }, valueRange = 5f..480f,
                            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.track),
                        )
                    },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { estimate = ((v / 5).toInt() * 5).coerceAtLeast(5); customEst = false }) { Text("OK", color = p.accent) } },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { customEst = false }) { Text("Cancel", color = p.ink) } },
                )
            }

            Label(R.drawable.ic_flag, "Priority")
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (p.glass) Color.White.copy(alpha = 0.1f) else p.box)) {
                listOf(Priority.LOW to "Low", Priority.NORMAL to "Normal", Priority.HIGH to "High").forEach { (v, name) ->
                    val on = priority == v
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(if (on) (if (v == Priority.HIGH) HighColor else p.accent) else Color.Transparent)
                            .clickable { priority = v }.padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(name, color = if (on) (if (v == Priority.HIGH) Color.White else p.onAccent) else p.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("+${Rules.xpFor(v)} XP", color = if (on) (if (v == Priority.HIGH) Color.White else p.onAccent) else p.soft, fontSize = 12.sp)
                    }
                }
            }

            Label(R.drawable.ic_list, "List")
            OutlinedTextField(
                value = listName, onValueChange = { listName = it },
                singleLine = true, placeholder = { Text("Type a list or pick one below", color = p.soft) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(14.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth(),
            )
            val typed = listName.trim()
            val matches = s.lists.filter { typed.isEmpty() || it.name.contains(typed, ignoreCase = true) }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                matches.forEach { l -> SelChip(l.name, l.name.equals(typed, true), { listName = l.name }, dot = Color(l.color)) }
                if (typed.isEmpty()) {
                    Text("Empty = Personal", color = p.soft, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterVertically))
                } else if (s.lists.none { it.name.equals(typed, true) }) {
                    Text("New list: $typed", color = p.soft, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterVertically))
                }
            }

            Label(R.drawable.ic_repeat, "Repeat")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Repeat.all.forEach { r -> SelChip(repeatLabel(r), repeat == r, { repeat = r; if (r != Repeat.NONE && dueDay == null) dueDay = today }) }
            }

            Spacer(Modifier.height(20.dp))
            if (!isNew && !base.done) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp))
                        .border(1.5.dp, p.accent, RoundedCornerShape(16.dp)).clickable { onFocus(base) }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(androidx.compose.material.icons.Icons.Filled.PlayArrow, null, tint = p.accent)
                    Spacer(Modifier.width(6.dp))
                    Text("Start focus on this task" + if (base.focusMin > 0) " · ${com.prismtechbd.leveluptodo.data.Focus.label(base.focusMin)} so far" else "", color = p.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isNew) {
                    IconButton(onClick = { onDelete(base.id) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete task", tint = HighColor) }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    "Save",
                    color = p.onAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(p.accent).clickable { save() }.padding(vertical = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun Label(icon: Int, text: String) {
    val p = LocalPalette.current
    Row(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = p.soft, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = p.soft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
