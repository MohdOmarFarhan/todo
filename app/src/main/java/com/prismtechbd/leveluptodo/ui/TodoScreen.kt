package com.prismtechbd.leveluptodo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Celebration
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import com.prismtechbd.leveluptodo.data.ToggleResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle as DayStyle
import java.util.Locale

@Composable
fun TodoScreen(focusAdd: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val p = LocalPalette.current
    val state by Store.flow(context).collectAsState(initial = null)

    var confetti by remember { mutableIntStateOf(0) }
    var levelShown by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusAdd) {
        if (focusAdd) {
            delay(250)
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    LaunchedEffect(levelShown) {
        if (levelShown > 0) { delay(2800); levelShown = 0 }
    }

    fun toggle(id: Long) {
        scope.launch {
            var result: ToggleResult? = null
            Store.update(context) { cur -> Rules.toggle(cur, id).also { result = it }.state }
            when (result?.celebration) {
                Celebration.TASK -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                Celebration.ALL_DONE -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); confetti++ }
                Celebration.LEVEL_UP -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); confetti++; levelShown = result!!.level }
                else -> Unit
            }
        }
    }
    fun add() {
        val text = draft
        if (text.isBlank()) return
        draft = ""
        scope.launch { Store.update(context) { Rules.add(it, text) } }
    }

    Box(Modifier.fillMaxSize().background(p.ground)) {
        val s = state
        if (s != null) {
            Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                Header(s, onClear = { scope.launch { Store.update(context) { Rules.clearDone(it) } } })
                TaskList(s, onToggle = ::toggle, onDelete = { id -> scope.launch { Store.update(context) { Rules.delete(it, id) } } }, modifier = Modifier.weight(1f))
                AddBar(draft, onDraft = { draft = it }, onAdd = ::add, focus = focus)
            }
        }
        Confetti(trigger = confetti)
        AnimatedVisibility(
            visible = levelShown > 0,
            enter = scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.5f)) + fadeIn(),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                Modifier.clip(RoundedCornerShape(28.dp)).background(p.accent).padding(horizontal = 36.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Level up", color = p.onAccent.copy(alpha = 0.8f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("Level $levelShown", color = p.onAccent, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Header(s: TodoState, onClear: () -> Unit) {
    val p = LocalPalette.current
    val left = s.tasks.count { !it.done }
    val done = s.tasks.size - left
    val allDone = s.tasks.isNotEmpty() && left == 0
    val party = Rules.partyActive(s)
    val streak = Rules.streak(s.log)
    val hero = when {
        allDone -> "All done"
        s.tasks.isEmpty() -> "0 tasks"
        else -> "$left to go"
    }
    val progress by animateFloatAsState(
        targetValue = if (allDone || party) 1f else Rules.into(s.xp) / Rules.PER_LEVEL.toFloat(),
        animationSpec = tween(700),
        label = "xp",
    )

    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_flame), contentDescription = null, tint = p.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("$streak-day streak", color = p.soft, fontSize = 15.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onClear, enabled = done > 0) {
                Icon(Icons.Filled.Done, contentDescription = "Clear finished", tint = if (done > 0) p.ink else p.track)
            }
        }
        AnimatedContent(
            targetState = hero,
            transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
            label = "hero",
        ) { text ->
            Text(text, color = p.ink, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            if (party) "Level ${s.partyLevel} reached" else "Level ${Rules.level(s.xp)} · ${Rules.into(s.xp)}/${Rules.PER_LEVEL} XP",
            color = if (party) p.accent else p.soft,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceAtLeast(0.03f)).clip(CircleShape).background(p.accent))
        }
        Spacer(Modifier.height(16.dp))
        WeekStrip(s)
    }
}

@Composable
private fun WeekStrip(s: TodoState) {
    val p = LocalPalette.current
    val today = Rules.today()
    val days = (6 downTo 0).map { today - it }
    val most = maxOf(3, days.maxOf { s.log[it] ?: 0 })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        days.forEach { day ->
            val n = s.log[day] ?: 0
            val isToday = day == today
            val h by animateFloatAsState(targetValue = maxOf(8f, n / most.toFloat() * 36f), animationSpec = tween(500), label = "day")
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(8.dp).height(h.dp).clip(CircleShape).background(if (n > 0 || isToday) p.accent else p.track))
                Spacer(Modifier.height(6.dp))
                Text(
                    LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(DayStyle.NARROW, Locale.getDefault()),
                    color = if (isToday) p.ink else p.soft,
                    fontSize = 13.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun TaskList(s: TodoState, onToggle: (Long) -> Unit, onDelete: (Long) -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    if (s.tasks.isEmpty()) {
        Box(modifier.fillMaxWidth().padding(24.dp).clip(RoundedCornerShape(20.dp)).background(p.box), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No tasks yet", color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text("+${Rules.XP_TASK} XP each · +${Rules.XP_CLEAR} XP for clearing the list", color = p.soft, fontSize = 13.sp)
            }
        }
        return
    }
    LazyColumn(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        items(s.tasks, key = { it.id }) { task ->
            TaskRow(task, onToggle, onDelete, Modifier.animateItem())
        }
    }
}

@Composable
private fun TaskRow(task: Task, onToggle: (Long) -> Unit, onDelete: (Long) -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val checkScale by animateFloatAsState(
        targetValue = if (task.done) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
        label = "check",
    )
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onToggle(task.id) }.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape)
                .then(if (task.done) Modifier.background(p.accent) else Modifier.border(2.dp, p.soft, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, contentDescription = if (task.done) "Done" else "Not done", tint = p.onAccent, modifier = Modifier.size(18.dp).scale(checkScale))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            task.text,
            color = if (task.done) p.soft else p.ink,
            fontSize = 16.sp,
            textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!task.done) Text("+${Rules.XP_TASK}", color = p.soft, fontSize = 13.sp)
        IconButton(onClick = { onDelete(task.id) }) {
            Icon(Icons.Filled.Close, contentDescription = "Delete", tint = p.soft, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AddBar(draft: String, onDraft: (String) -> Unit, onAdd: () -> Unit, focus: FocusRequester) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraft,
            placeholder = { Text("Add a task", color = p.soft) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAdd() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = p.accent,
                unfocusedBorderColor = p.track,
                focusedTextColor = p.ink,
                unfocusedTextColor = p.ink,
                cursorColor = p.accent,
            ),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        Spacer(Modifier.width(10.dp))
        FilledIconButton(
            onClick = onAdd,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = p.accent, contentColor = p.onAccent),
            modifier = Modifier.size(56.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add task")
        }
    }
}
