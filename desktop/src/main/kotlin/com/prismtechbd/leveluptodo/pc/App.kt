package com.prismtechbd.leveluptodo.pc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Badges
import com.prismtechbd.leveluptodo.data.Celebration
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Repeat
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import com.prismtechbd.leveluptodo.data.ToggleResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the pages can ask the shell to do. */
class Actions(
    val change: (undo: String?, block: (TodoState) -> TodoState) -> Unit,
    val toggle: (Long) -> Unit,
    val message: (String) -> Unit,
    val focus: (Task?) -> Unit,
    val edit: (Task?) -> Unit,
)

@Composable
fun App(s: TodoState, addRequest: Int, focusRequest: Int, miniOn: Boolean, onToggleMini: () -> Unit) {
    val p = LocalP.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var page by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var focusFor by remember { mutableStateOf<Task?>(null) }
    var focusPick by remember { mutableStateOf(false) }
    var showFocus by remember { mutableStateOf(false) }
    var confetti by remember { mutableIntStateOf(0) }
    var levelShown by remember { mutableIntStateOf(0) }

    fun change(undo: String?, block: (TodoState) -> TodoState) {
        val before = PcStore.state.value
        PcStore.update(block)
        if (undo != null) scope.launch {
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar(undo, actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) PcStore.update { before }
        }
    }
    fun message(text: String) { scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(text) } }
    fun toggle(id: Long) {
        val before = PcStore.state.value
        var r: ToggleResult? = null
        val after = PcStore.update { cur -> Rules.toggle(cur, id).also { r = it }.state }
        val res = r ?: return
        if (after.confetti && (res.celebration == Celebration.GOAL || res.celebration == Celebration.LEVEL_UP)) confetti++
        if (res.celebration == Celebration.LEVEL_UP) levelShown = res.level
        val t = after.tasks.firstOrNull { it.id == id } ?: return
        val label = when {
            t.done && t.repeat != Repeat.NONE -> "Done · back ${dayText(Rules.nextDate(Rules.today(), t.repeat), Rules.today()).lowercase()}"
            t.done -> if (res.celebration == Celebration.GOAL) "Daily goal met · +${Rules.XP_GOAL} bonus XP" else "Done · +${t.xpGiven} XP"
            else -> "Marked not done"
        }
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar(label, actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) PcStore.update { before }
        }
    }
    fun openFocus(t: Task?) { if (s.session != null) showFocus = true else { focusFor = t; focusPick = true } }
    val actions = Actions(::change, ::toggle, ::message, ::openFocus) { t -> editing = t; editorOpen = true; page = 0 }

    LaunchedEffect(addRequest) { if (addRequest > 0) { page = 0; editing = null; editorOpen = true } }
    LaunchedEffect(focusRequest) { if (focusRequest > 0) openFocus(null) }
    LaunchedEffect(levelShown) { if (levelShown > 0) { delay(2800); levelShown = 0 } }

    Box(Modifier.fillMaxSize().background(p.ground)) {
        Row(Modifier.fillMaxSize()) {
            Sidebar(s, page, onPage = { page = it }, miniOn = miniOn, onToggleMini = onToggleMini, onFocus = { openFocus(null) })
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when (page) {
                    0 -> TasksPage(s, actions)
                    1 -> StatsPage(s)
                    else -> SettingsPage(s, actions)
                }
            }
            if (editorOpen && page == 0) {
                Editor(
                    s, editing?.let { e -> s.tasks.firstOrNull { it.id == e.id } ?: e },
                    onSave = { draft, list -> editorOpen = false; editing = null; change(null) { Rules.save(it, draft, list) } },
                    onDelete = { id -> editorOpen = false; editing = null; change("Task deleted") { Rules.delete(it, id) } },
                    onClose = { editorOpen = false; editing = null },
                    onFocus = { t -> editorOpen = false; editing = null; openFocus(t) },
                )
            }
        }

        if (focusPick) FocusSetup(s, focusFor, onStart = { total, breaks -> focusPick = false; PcStore.update { Focus.start(it, focusFor?.id, total, breaks) }; showFocus = true }, onDismiss = { focusPick = false })
        if (showFocus && s.session != null) FocusScreen(s, onMinimize = { showFocus = false })
        val lf = s.lastFocus
        if (lf != null && lf.day == Rules.today()) {
            LaunchedEffect(lf) { showFocus = false; if (s.confetti && lf.full) confetti++ }
            FocusDone(s, onMarkDone = { id -> PcStore.update { it.copy(lastFocus = null) }; toggle(id) }, onClose = { PcStore.update { it.copy(lastFocus = null) } })
        }

        Confetti(trigger = confetti)
        AnimatedVisibility(levelShown > 0, enter = scaleIn(initialScale = 0.6f) + fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
            Column(Modifier.clip(RoundedCornerShape(28.dp)).background(p.accent).padding(horizontal = 40.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Level up", color = p.onAccent.copy(alpha = 0.8f), fontSize = 16.sp)
                Text("Level $levelShown", color = p.onAccent, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Text(Rules.title(levelShown), color = p.onAccent.copy(alpha = 0.85f), fontSize = 15.sp)
            }
        }
        val unseen = s.unseenBadges.firstOrNull()
        if (unseen != null && !showFocus) {
            val b = Badges.byId(unseen)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable { PcStore.update { it.copy(unseenBadges = it.unseenBadges.drop(1)) } }, contentAlignment = Alignment.Center) {
                Column(Modifier.clip(RoundedCornerShape(28.dp)).background(p.accent).padding(horizontal = 36.dp, vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(b?.emoji ?: "🏆", fontSize = 52.sp)
                    Text("Achievement unlocked", color = p.onAccent.copy(alpha = 0.8f), fontSize = 14.sp)
                    Text(b?.title ?: "", color = p.onAccent, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text((b?.desc ?: "") + " · +${Rules.XP_BADGE} XP", color = p.onAccent.copy(alpha = 0.85f), fontSize = 14.sp)
                    Text("Click to continue", color = p.onAccent.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp))
    }
}

@Composable
private fun Sidebar(s: TodoState, page: Int, onPage: (Int) -> Unit, miniOn: Boolean, onToggleMini: () -> Unit, onFocus: () -> Unit) {
    val p = LocalP.current
    val lvl = Rules.level(s.xp)
    Column(Modifier.width(230.dp).fillMaxHeight().background(if (p.glass) Color.White.copy(alpha = 0.06f) else p.box.copy(alpha = 0.35f)).padding(16.dp)) {
        Text("Level Up", color = p.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("To-Do", color = p.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().pane(p).padding(14.dp)) {
            Text("Lv $lvl · ${Rules.title(lvl)}", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Bar(Rules.into(s.xp) / Rules.need(lvl).toFloat(), p.accent, p.track)
            Text("${Rules.into(s.xp)}/${Rules.need(lvl)} XP", color = p.soft, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(18.dp))
        listOf("✓  Tasks", "▦  Stats", "⚙  Settings").forEachIndexed { i, label ->
            Text(
                label, color = if (page == i) p.onAccent else p.ink, fontSize = 15.sp, fontWeight = if (page == i) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (page == i) p.accent else Color.Transparent).clickable { onPage(i) }.padding(horizontal = 14.dp, vertical = 11.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        val se = s.session
        Button2(if (se != null) "⏱  Focus running" else "⏱  Start focus", filled = se != null, modifier = Modifier.fillMaxWidth(), onClick = onFocus)
        Spacer(Modifier.height(8.dp))
        Button2(if (miniOn) "Hide mini window" else "Mini window", modifier = Modifier.fillMaxWidth(), onClick = onToggleMini)
    }
}
