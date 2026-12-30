package com.prismtechbd.leveluptodo.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Celebration
import com.prismtechbd.leveluptodo.data.Remind
import com.prismtechbd.leveluptodo.data.Repeat
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import com.prismtechbd.leveluptodo.data.ToggleResult
import com.prismtechbd.leveluptodo.reminders.Reminders
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface Sheet {
    data object New : Sheet
    data class Edit(val task: Task) : Sheet
}

@Composable
fun AppScreen(addRequest: Int, focusRequest: Int, openTask: Long?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val p = LocalPalette.current
    val state by remember { Store.flow(context) }.collectAsState(initial = null)
    val snack = remember { SnackbarHostState() }

    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { 4 })
    val tab = pager.currentPage
    fun goTab(i: Int) { scope.launch { pager.animateScrollToPage(i) } }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var confetti by remember { mutableIntStateOf(0) }
    var levelShown by remember { mutableIntStateOf(0) }
    var focusFor by remember { mutableStateOf<Task?>(null) }
    var focusPick by remember { mutableStateOf(false) }
    var showFocus by remember { mutableStateOf(false) }

    val notifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    LaunchedEffect(Unit) {
        Sounds.init(context); Store.refresh(context)
        runCatching { com.prismtechbd.leveluptodo.data.Backups.maybeRun(context) }
    }

    // Achievements unlocked anywhere (here, on the widget or from a notification) are shown one by one.
    val unseen = state?.unseenBadges?.firstOrNull()
    LaunchedEffect(unseen) {
        if (unseen != null) {
            val st = state
            if (st != null && st.sounds) Sounds.fanfare()
            if (st != null && st.confetti) confetti++
        }
    }
    LaunchedEffect(addRequest) { if (addRequest > 0) { goTab(0); sheet = Sheet.New } }
    LaunchedEffect(focusRequest, state != null) {
        if (focusRequest > 0 && state != null) { if (state?.session != null) showFocus = true else { focusFor = null; focusPick = true } }
    }
    LaunchedEffect(openTask, state != null) {
        val t = state?.tasks?.firstOrNull { it.id == openTask }
        if (t != null) { goTab(0); sheet = Sheet.Edit(t) }
    }
    LaunchedEffect(levelShown) { if (levelShown > 0) { delay(2800); levelShown = 0 } }
    BackHandler(enabled = tab != 0) { goTab(0) }

    /** Applies a change; if [undoLabel] is set, offers Undo, which puts back the state from before. */
    fun change(undoLabel: String?, block: (TodoState) -> TodoState) {
        scope.launch {
            val before = Store.current(context)
            Store.update(context, wait = false, change = block)
            if (undoLabel != null) {
                snack.currentSnackbarData?.dismiss()
                val r = snack.showSnackbar(undoLabel, actionLabel = "Undo", duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) Store.update(context, wait = false) { before }
            }
        }
    }

    fun message(text: String) { scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(text) } }

    fun toggle(id: Long) {
        scope.launch {
            val before = Store.current(context)
            var result: ToggleResult? = null
            val after = Store.update(context, wait = false) { cur -> Rules.toggle(cur, id).also { result = it }.state }
            val r = result ?: return@launch
            if (after.haptics) when (r.celebration) {
                Celebration.TASK -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                Celebration.GOAL, Celebration.LEVEL_UP -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                else -> Unit
            }
            if (after.sounds) when (r.celebration) {
                Celebration.TASK -> Sounds.tick()
                Celebration.GOAL -> Sounds.chime()
                Celebration.LEVEL_UP -> Sounds.fanfare()
                else -> Unit
            }
            if (after.confetti && (r.celebration == Celebration.GOAL || r.celebration == Celebration.LEVEL_UP)) confetti++
            if (r.celebration == Celebration.LEVEL_UP) levelShown = r.level
            val t = after.tasks.firstOrNull { it.id == id } ?: return@launch
            val label = when {
                t.done && t.repeat != Repeat.NONE -> "Done · back ${dayLabel(Rules.nextDate(Rules.today(), t.repeat), Rules.today()).lowercase()}"
                t.done -> "Done · +${t.xpGiven} XP"
                else -> "Marked not done"
            }
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar(label, actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                Store.update(context, wait = false) { before }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(p.ground)) {
        if (p.glass) GlassBackdrop()
        val s = state
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(snack) { data ->
                    Snackbar(data, containerColor = p.ink, contentColor = p.ground, actionColor = if (p.glass) Color(0xFFFFC25C) else p.box, shape = RoundedCornerShape(14.dp))
                }
            },
            floatingActionButton = {
                if (tab == 0) FloatingActionButton(onClick = { sheet = Sheet.New }, containerColor = p.accent, contentColor = p.onAccent, shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = "Add task")
                }
            },
            bottomBar = {
                Column {
                if (s != null && s.session != null && !showFocus) FocusMiniBar(s) { showFocus = true }
                NavigationBar(containerColor = if (p.glass) Color.White.copy(alpha = 0.12f) else p.ground, tonalElevation = 0.dp) {
                    val colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = p.onAccent, selectedTextColor = p.ink, indicatorColor = p.accent,
                        unselectedIconColor = p.soft, unselectedTextColor = p.soft,
                    )
                    NavigationBarItem(tab == 0, { goTab(0) }, icon = { Icon(Icons.Filled.List, null) }, label = { Text("Tasks") }, colors = colors)
                    NavigationBarItem(tab == 1, { goTab(1) }, icon = { Icon(painterResource(R.drawable.ic_calendar), null) }, label = { Text("Plan") }, colors = colors)
                    NavigationBarItem(tab == 2, { goTab(2) }, icon = { Icon(painterResource(R.drawable.ic_stats), null) }, label = { Text("Stats") }, colors = colors)
                    NavigationBarItem(tab == 3, { goTab(3) }, icon = { Icon(Icons.Filled.Settings, null) }, label = { Text("Settings") }, colors = colors)
                }
                }
            },
        ) { pad ->
            androidx.compose.foundation.pager.HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().padding(pad), key = { it }) { page ->
              Box(Modifier.fillMaxSize()) {
                if (s != null) when (page) {
                    0 -> TasksTab(
                        s,
                        onToggle = ::toggle,
                        onDelete = { id -> change("Task deleted") { Rules.delete(it, id) } },
                        onEdit = { sheet = Sheet.Edit(it) },
                        onClear = { change("Finished tasks cleared") { Rules.clearDone(it) } },
                        onAdd = { sheet = Sheet.New },
                        onBreak = { reason -> change("Taking today off") { Rules.takeBreak(it, reason) } },
                        onEndBreak = { change(null) { Rules.endBreak(it) } },
                        onDismissNotice = { change(null) { it.copy(freezeNotice = -1) } },
                        onFocus = { t -> if (s.session != null) showFocus = true else { focusFor = t; focusPick = true } },
                        onCountdown = { block -> change(null, block) },
                    )
                    1 -> PlanTab(s, onToggle = ::toggle, onEdit = { sheet = Sheet.Edit(it) }, change = { msg, block -> change(msg, block) })
                    2 -> StatsTab(s)
                    else -> SettingsTab(
                        s,
                        onChange = { block, msg -> scope.launch { Store.update(context, wait = false, change = block); if (msg != null) message(msg) } },
                        onMessage = ::message,
                        askNotifications = ::askNotifications,
                    )
                }
              }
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

        if (unseen != null) {
            val b = com.prismtechbd.leveluptodo.data.Badges.byId(unseen)
            AnimatedVisibility(
                visible = true,
                enter = scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.5f)) + fadeIn(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Column(
                    Modifier.padding(32.dp).clip(RoundedCornerShape(28.dp)).background(p.accent)
                        .clickable { change(null) { it.copy(unseenBadges = it.unseenBadges.drop(1)) } }
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(b?.emoji ?: "🏆", fontSize = 48.sp)
                    Text("Achievement unlocked", color = p.onAccent.copy(alpha = 0.8f), fontSize = 14.sp)
                    Text(b?.title ?: "", color = p.onAccent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text((b?.desc ?: "") + " · +${Rules.XP_BADGE} XP", color = p.onAccent.copy(alpha = 0.85f), fontSize = 13.sp)
                    Text("Tap to continue", color = p.onAccent.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }

        val sh = sheet
        if (sh != null && s != null) {
            TaskSheet(
                s,
                task = (sh as? Sheet.Edit)?.task?.let { e -> s.tasks.firstOrNull { it.id == e.id } ?: e },
                onSave = { draft, listName ->
                    sheet = null
                    if (draft.remind != Remind.OFF) {
                        if (!Reminders.canNotify(context)) askNotifications()
                        else if (!Reminders.canExact(context)) message("Reminders may be a few minutes late. Turn on On-time alarms in Settings.")
                    }
                    change(null) { Rules.save(it, draft, listName) }
                },
                onDelete = { id -> sheet = null; change("Task deleted") { Rules.delete(it, id) } },
                onDismiss = { sheet = null },
                onFocus = { t -> sheet = null; if (s.session != null) showFocus = true else { focusFor = t; focusPick = true } },
            )
        }

        if (focusPick && s != null) {
            FocusSheet(
                s, focusFor,
                onStart = { total, breaks ->
                    focusPick = false
                    if (!Reminders.canNotify(context)) askNotifications()
                    scope.launch { Store.update(context, wait = false) { com.prismtechbd.leveluptodo.data.Focus.start(it, focusFor?.id, total, breaks) }; showFocus = true }
                },
                onDismiss = { focusPick = false },
            )
        }
        if (showFocus && s != null && s.session != null) {
            FocusScreen(
                s,
                onPause = { change(null) { com.prismtechbd.leveluptodo.data.Focus.pause(it) } },
                onResume = { change(null) { com.prismtechbd.leveluptodo.data.Focus.resume(it) } },
                onStop = { showFocus = false; change(null) { com.prismtechbd.leveluptodo.data.Focus.finish(it, full = false) } },
                onAddFive = { change(null) { com.prismtechbd.leveluptodo.data.Focus.addFive(it) } },
                onMinimize = { showFocus = false },
            )
        }
        val lf = s?.lastFocus
        if (s != null && lf != null && lf.day == Rules.today()) {
            LaunchedEffect(lf) {
                showFocus = false
                if (s.sounds && lf.full) Sounds.fanfare()
                if (s.confetti && lf.full) confetti++
            }
            FocusDoneCard(
                s,
                onMarkDone = { id -> change(null) { it.copy(lastFocus = null) }; toggle(id) },
                onClose = { change(null) { it.copy(lastFocus = null) } },
            )
        }
    }
}
