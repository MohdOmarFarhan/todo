package com.prismtechbd.leveluptodo.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Countdown
import com.prismtechbd.leveluptodo.data.Countdowns
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.TodoState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The strip of countdown cards at the top of Tasks. Shows only when there are countdowns. */
@Composable
fun CountdownStrip(s: TodoState, onEdit: (Countdown?) -> Unit) {
    val p = LocalPalette.current
    val today = Rules.today()
    val list = Countdowns.upcoming(s, today)
    if (list.isEmpty()) return
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        items(list, key = { it.id }) { c ->
            val tint = Color(c.color)
            val n = c.day - today
            Row(
                Modifier.clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = if (p.glass) 0.35f else 0.18f))
                    .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .clickable { onEdit(c) }.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(c.emoji, fontSize = 22.sp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(c.name, color = p.ink, fontSize = 13.sp, maxLines = 1)
                    Text(
                        when (n) { 0L -> "Today"; 1L -> "Tomorrow"; else -> "$n days" },
                        color = if (n <= 3) HighColor else p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    )
                }
            }
        }
        item(key = "add") {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, p.track, RoundedCornerShape(16.dp)).clickable { onEdit(null) },
                contentAlignment = Alignment.Center,
            ) { Text("+", color = p.soft, fontSize = 24.sp) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CountdownDialog(c: Countdown?, onSave: (Countdown) -> Unit, onDelete: (Long) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val today = Rules.today()
    var name by remember { mutableStateOf(c?.name ?: "") }
    var day by remember { mutableLongStateOf(c?.day ?: (today + 7)) }
    var emoji by remember { mutableStateOf(c?.emoji ?: Countdowns.emojis.first()) }
    var color by remember { mutableLongStateOf(c?.color ?: Countdowns.colors.first()) }
    var error by remember { mutableStateOf(false) }
    val fmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, titleContentColor = p.ink, textContentColor = p.ink,
        title = { Text(if (c == null) "New countdown" else "Edit countdown") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; error = false }, singleLine = true,
                    placeholder = { Text("e.g. Electronics final", color = p.soft) }, isError = error,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.accent, unfocusedBorderColor = p.track, focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, p.track, RoundedCornerShape(14.dp)).clickable {
                        val d = LocalDate.ofEpochDay(day)
                        DatePickerDialog(context, { _, y, m, dd -> day = LocalDate.of(y, m + 1, dd).toEpochDay() }, d.year, d.monthValue - 1, d.dayOfMonth)
                            .apply { datePicker.minDate = System.currentTimeMillis() - 1000 }.show()
                    }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(LocalDate.ofEpochDay(day).format(fmt), color = p.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(Countdowns.left(day, today), color = p.soft, fontSize = 13.sp)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Countdowns.emojis.forEach { e ->
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (e == emoji) p.accent.copy(alpha = 0.25f) else Color.Transparent)
                                .border(1.dp, if (e == emoji) p.accent else p.track, RoundedCornerShape(10.dp))
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 18.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Countdowns.colors.forEach { col ->
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(Color(col))
                                .border(if (col == color) 3.dp else 0.dp, p.ink, CircleShape).clickable { color = col },
                        )
                    }
                }
                if (c != null) {
                    Spacer(Modifier.height(2.dp))
                    Text("Delete countdown", color = HighColor, fontSize = 14.sp, modifier = Modifier.clickable { onDelete(c.id) })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) error = true
                else onSave(Countdown(id = c?.id ?: 0, name = name.trim(), day = day, emoji = emoji, color = color))
            }) { Text("Save", color = p.accent, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = p.ink) } },
    )
}
