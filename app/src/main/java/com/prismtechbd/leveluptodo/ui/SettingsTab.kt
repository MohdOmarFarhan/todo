package com.prismtechbd.leveluptodo.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Remind
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.data.Themes
import com.prismtechbd.leveluptodo.data.TodoState
import com.prismtechbd.leveluptodo.reminders.Reminders
import java.time.LocalDate

private sealed interface Ask {
    data object Theme : Ask
    data object Lists : Ask
    data object Blocks : Ask
    data object DayStart : Ask
    data object DayEnd : Ask
    data object DefaultRemind : Ask
    data object WeekStart : Ask
    data object FocusPattern : Ask
    data object WidgetStyle : Ask
    data object AutoBackup : Ask
    data object AutoList : Ask
    data object FocusGoal : Ask
    data class Confirm(val title: String, val text: String, val button: String, val danger: Boolean, val change: (TodoState) -> TodoState, val done: String, val twice: Boolean = false) : Ask
    data class Restore(val state: TodoState) : Ask
}

@Composable
fun SettingsTab(
    s: TodoState,
    onChange: ((TodoState) -> TodoState, String?) -> Unit,
    onMessage: (String) -> Unit,
    askNotifications: () -> Unit,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var ask by remember { mutableStateOf<Ask?>(null) }
    var permTick by remember { mutableStateOf(0) }

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)!!.use { it.write(Store.encode(s).toByteArray()) }
            onMessage("Backup saved")
        }.onFailure { onMessage("Couldn't save the backup") }
    }
    var pendingEvery by remember { mutableStateOf("weekly") }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) runCatching {
            com.prismtechbd.leveluptodo.data.Backups.takeFolder(context, uri)
            val next = s.copy(autoBackup = pendingEvery, backupUri = uri.toString())
            val ok = com.prismtechbd.leveluptodo.data.Backups.write(context, next)
            onChange({ it.copy(autoBackup = pendingEvery, backupUri = uri.toString(), lastBackup = if (ok) com.prismtechbd.leveluptodo.data.Rules.today() else it.lastBackup) }, null)
            onMessage(if (ok) "Auto-backup is on. First backup saved." else "Auto-backup is on, but the first backup couldn't be saved")
        }.onFailure { onMessage("Couldn't use that folder") }
    }
    var dndTick by remember { mutableStateOf(0) }
    val dndOk = remember(dndTick, permTick) { com.prismtechbd.leveluptodo.reminders.Dnd.granted(context) }
    val life = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(life) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) dndTick++ }
        life.lifecycle.addObserver(obs)
        onDispose { life.lifecycle.removeObserver(obs) }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            val state = Store.json.decodeFromString(TodoState.serializer(), text)
            ask = Ask.Restore(state)
        }.onFailure { onMessage("That file isn't a Level Up To-Do backup") }
    }

    val notifyOk = remember(permTick) { Reminders.canNotify(context) }
    val exactOk = remember(permTick) { Reminders.canExact(context) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "" }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Text("Settings", color = p.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp))

        SectionLabel("Appearance")
        Column(Modifier.fillMaxWidth().group(p)) {
            SetRow(R.drawable.ic_palette, "Theme", Themes.byId(s.theme).name) { ask = Ask.Theme }
            ToggleRow(R.drawable.ic_list, "Scroll the widget list", s.widgetScroll) { v -> onChange({ it.copy(widgetScroll = v) }, null) }
            ToggleRow(R.drawable.ic_calendar, "Next countdown on widget", s.countdownOnWidget) { v -> onChange({ it.copy(countdownOnWidget = v) }, null) }
            SetRow(R.drawable.ic_list, "Widget style", widgetStyles.firstOrNull { it.first == s.widgetStyle }?.second?.substringBefore(" ·") ?: "Ring") { ask = Ask.WidgetStyle }
        }

        SectionLabel("Tasks")
        Column(Modifier.fillMaxWidth().group(p)) {
            SetRow(R.drawable.ic_list, "Manage lists", "${s.lists.size}") { ask = Ask.Lists }
            SetRow(R.drawable.ic_bell, "Default reminder", remindLabel(s.defaultRemind)) { ask = Ask.DefaultRemind }
            SetRow(R.drawable.ic_stats, "Week starts on", weekName(s.weekStart)) { ask = Ask.WeekStart }
            ToggleRow(R.drawable.ic_tick, "Vibration", s.haptics) { v -> onChange({ it.copy(haptics = v) }, null) }
            ToggleRow(R.drawable.ic_flame, "Confetti", s.confetti) { v -> onChange({ it.copy(confetti = v) }, null) }
            ToggleRow(R.drawable.ic_bell, "Sounds", s.sounds) { v -> onChange({ it.copy(sounds = v) }, null) }
        }

        SectionLabel("Reminders")
        Column(Modifier.fillMaxWidth().group(p)) {
            ToggleRow(R.drawable.ic_clock, "Morning check-in", s.checkin) { v -> onChange({ it.copy(checkin = v) }, null) }
            if (s.checkin) SetRow(null, "Check-in time", timeLabel(s.checkinMinute), icon = Icons.Filled.Info) {
                android.app.TimePickerDialog(context, { _, h, m -> onChange({ it.copy(checkinMinute = h * 60 + m) }, null) }, s.checkinMinute / 60, s.checkinMinute % 60, false).show()
            }
            SetRow(R.drawable.ic_bell, "Notifications", if (notifyOk) "Allowed" else "Off · tap to allow", warn = !notifyOk) {
                if (!notifyOk) { askNotifications(); permTick++ } else openAppSettings(context)
            }
            SetRow(R.drawable.ic_clock, "On-time alarms", if (exactOk) "Allowed" else "Off · tap to allow", warn = !exactOk) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }
                }
                permTick++
            }
            SetRow(null, "Reminders not arriving?", "Allow background activity", icon = Icons.Filled.Info) { openAppSettings(context) }
        }

        SectionLabel("Day Plan")
        Column(Modifier.fillMaxWidth().group(p)) {
            SetRow(R.drawable.ic_calendar, "Fixed blocks", if (s.blocks.isEmpty()) "None yet" else "${s.blocks.size}") { ask = Ask.Blocks }
            SetRow(R.drawable.ic_clock, "My day starts", if (s.blocks.any { it.sleep }) "Set by your sleep block" else clockLabel(s.dayStart)) { ask = Ask.DayStart }
            SetRow(R.drawable.ic_clock, "My day ends", if (s.blocks.any { it.sleep }) "Set by your sleep block" else clockLabel(s.dayEnd)) { ask = Ask.DayEnd }
        }

        SectionLabel("Focus")
        Column(Modifier.fillMaxWidth().group(p)) {
            SetRow(R.drawable.ic_clock, "Focus and break length", "${s.focusBlock} + ${s.focusBreak} min") { ask = Ask.FocusPattern }
            SetRow(R.drawable.ic_flag, "Daily focus goal", if (s.focusGoalMin == 0) "Off" else com.prismtechbd.leveluptodo.data.Focus.label(s.focusGoalMin)) { ask = Ask.FocusGoal }
            ToggleRow(R.drawable.ic_palette, "Keep screen on while focusing", s.keepScreenOn) { v -> onChange({ it.copy(keepScreenOn = v) }, null) }
            ToggleRow(R.drawable.ic_bell, "Do Not Disturb while focusing", s.dnd) { v ->
                onChange({ it.copy(dnd = v) }, null)
                if (v && !dndOk) {
                    onMessage("Allow Level Up To-Do in the list, then come back")
                    runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                }
            }
            if (s.dnd && !dndOk) SetRow(R.drawable.ic_bell, "Do Not Disturb access", "Not allowed · tap to allow", warn = true) {
                runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            }
            ToggleRow(R.drawable.ic_bell, "Quick-add notification", s.quickAdd) { v -> onChange({ it.copy(quickAdd = v) }, null); if (v && !notifyOk) askNotifications() }
        }

        SectionLabel("Your data")
        Column(Modifier.fillMaxWidth().group(p)) {
            SetRow(R.drawable.ic_download, "Back up to file", null) { backup.launch("LevelUpTodo-backup-${LocalDate.now()}.json") }
            SetRow(R.drawable.ic_upload, "Restore from file", null) { restore.launch(arrayOf("application/json", "text/plain", "*/*")) }
            SetRow(
                R.drawable.ic_download, "Auto-backup",
                when {
                    s.autoBackup == "off" || s.backupUri == null -> "Off"
                    else -> (if (s.autoBackup == "daily") "Daily" else "Weekly") + " · " + (com.prismtechbd.leveluptodo.data.Backups.folderName(s.backupUri) ?: "")
                },
            ) { ask = Ask.AutoBackup }
            if (s.backupUri != null && s.autoBackup != "off") {
                SetRow(R.drawable.ic_upload, "Restore from auto-backup", null) { ask = Ask.AutoList }
            }
            SetRow(R.drawable.ic_flame, "Reset streak", null) {
                ask = Ask.Confirm("Reset streak?", "Your streak goes back to 0. Your history and stats stay.", "Reset", false, Rules::resetStreak, "Streak reset")
            }
            SetRow(null, "Reset XP and level", null, icon = Icons.Filled.Refresh) {
                ask = Ask.Confirm("Reset XP and level?", "You go back to Level 1 with 0 XP. Tasks and streak stay.", "Reset", false, Rules::resetXp, "XP reset")
            }
            SetRow(R.drawable.ic_clear_done, "Delete completed tasks", null) {
                ask = Ask.Confirm("Delete completed tasks?", "Ticked tasks are removed now. They still count in your stats.", "Delete", false, Rules::deleteCompleted, "Completed tasks deleted")
            }
            SetRow(null, "Erase everything", null, icon = Icons.Filled.Delete, danger = true) {
                ask = Ask.Confirm("Erase everything?", "All tasks, lists, XP, streak and history will be deleted. Make a backup first if you might want them back.", "Continue", true, Rules::eraseAll, "Everything erased", twice = true)
            }
        }

        SectionLabel("About")
        Column(Modifier.fillMaxWidth().group(p)) {
            SetRow(null, "Level Up To-Do", "Version $version", icon = Icons.Filled.Info) {}
        }
    }

    when (val a = ask) {
        Ask.Theme -> ThemeDialog(s.theme, onPick = { id -> ask = null; onChange({ it.copy(theme = id) }, null) }, onDismiss = { ask = null })
        Ask.DefaultRemind -> PickDialog(
            "Default reminder", Remind.options.map { remindLabel(it) to (it == s.defaultRemind) },
            onPick = { i -> ask = null; onChange({ it.copy(defaultRemind = Remind.options[i]) }, null) }, onDismiss = { ask = null },
        )
        Ask.WeekStart -> {
            val days = listOf(6, 7, 1)
            PickDialog("Week starts on", days.map { weekName(it) to (it == s.weekStart) },
                onPick = { i -> ask = null; onChange({ it.copy(weekStart = days[i]) }, null) }, onDismiss = { ask = null })
        }
        Ask.Lists -> ListsDialog(s, onChange, onDismiss = { ask = null })
        Ask.Blocks -> SettingsBlocks(s, onChange, onDismiss = { ask = null })
        Ask.DayStart -> {
            val opts = listOf(5, 6, 7, 8, 9).map { it * 60 }
            PickDialog("My day starts", opts.map { clockLabel(it) to (it == s.dayStart) }, onPick = { i -> ask = null; onChange({ it.copy(dayStart = opts[i]) }, null) }, onDismiss = { ask = null })
        }
        Ask.DayEnd -> {
            val opts = listOf(21, 22, 23, 24).map { it * 60 }
            PickDialog("My day ends", opts.map { (if (it == 1440) "Midnight" else clockLabel(it)) to (it == s.dayEnd) }, onPick = { i -> ask = null; onChange({ it.copy(dayEnd = opts[i]) }, null) }, onDismiss = { ask = null })
        }
        Ask.AutoBackup -> {
            val opts = listOf("off" to "Off", "weekly" to "Weekly, keep last 5", "daily" to "Daily, keep last 5", "folder" to "Change folder")
            PickDialog("Auto-backup", opts.filter { it.first != "folder" || s.backupUri != null }.map { it.second to (it.first == s.autoBackup) },
                onPick = { i ->
                    ask = null
                    val choice = opts.filter { it.first != "folder" || s.backupUri != null }[i].first
                    when {
                        choice == "off" -> onChange({ it.copy(autoBackup = "off") }, null)
                        choice == "folder" -> { pendingEvery = if (s.autoBackup == "off") "weekly" else s.autoBackup; onMessage("Pick a folder, like Documents"); pickFolder.launch(null) }
                        s.backupUri == null -> { pendingEvery = choice; onMessage("Pick a folder, like Documents"); pickFolder.launch(null) }
                        else -> onChange({ it.copy(autoBackup = choice) }, null)
                    }
                }, onDismiss = { ask = null })
        }
        Ask.AutoList -> AutoBackupList(s.backupUri ?: "", onPick = { st -> ask = Ask.Restore(st) }, onFail = { ask = null; onMessage("Couldn't read that backup") }, onDismiss = { ask = null })
        Ask.WidgetStyle -> PickDialog(
            "Widget style", widgetStyles.map { it.second to (it.first == s.widgetStyle) },
            onPick = { i -> ask = null; onChange({ it.copy(widgetStyle = widgetStyles[i].first) }, null) },
            onDismiss = { ask = null },
        )
        Ask.FocusPattern -> {
            val opts = listOf(25 to 5, 45 to 15, 50 to 10, 90 to 20)
            PickDialog("Focus and break length", opts.map { (f, b) -> "$f min focus + $b min break" to (s.focusBlock == f && s.focusBreak == b) },
                onPick = { i -> ask = null; onChange({ it.copy(focusBlock = opts[i].first, focusBreak = opts[i].second) }, null) }, onDismiss = { ask = null })
        }
        Ask.FocusGoal -> {
            val opts = listOf(0, 30, 60, 120, 180, 240)
            PickDialog("Daily focus goal", opts.map { (if (it == 0) "Off" else com.prismtechbd.leveluptodo.data.Focus.label(it)) to (it == s.focusGoalMin) },
                onPick = { i -> ask = null; onChange({ it.copy(focusGoalMin = opts[i]) }, null) }, onDismiss = { ask = null })
        }
        is Ask.Confirm -> ConfirmDialog(a.title, a.text, a.button, danger = a.danger,
            onConfirm = {
                if (a.twice) ask = Ask.Confirm("Are you sure?", "This can't be undone.", "Erase", true, a.change, a.done)
                else { ask = null; onChange(a.change, a.done) }
            },
            onDismiss = { ask = null })
        is Ask.Restore -> ConfirmDialog(
            "Restore this backup?",
            "It has ${a.state.tasks.size} tasks and ${a.state.xp} XP. It replaces everything in the app now.",
            "Restore", danger = true,
            onConfirm = { ask = null; onChange({ a.state }, "Backup restored") },
            onDismiss = { ask = null },
        )
        null -> Unit
    }
}

private fun weekName(d: Int) = when (d) { 6 -> "Saturday"; 7 -> "Sunday"; else -> "Monday" }

private fun openAppSettings(context: android.content.Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun SetRow(res: Int?, title: String, value: String?, icon: ImageVector? = null, warn: Boolean = false, danger: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        val tint = if (danger) HighColor else p.accent
        when {
            res != null -> Icon(painterResource(res), null, tint = tint, modifier = Modifier.size(20.dp))
            icon != null -> Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(title, color = if (danger) HighColor else p.ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (warn) { Icon(Icons.Filled.Warning, null, tint = HighColor, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)) }
        if (value != null) Text(value, color = if (warn) HighColor else p.soft, fontSize = 14.sp)
        else Icon(Icons.Filled.KeyboardArrowRight, null, tint = p.soft)
    }
}

@Composable
private fun ToggleRow(res: Int, title: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(res), null, tint = p.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, color = p.ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = value, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = p.onAccent, checkedTrackColor = p.accent, uncheckedThumbColor = p.soft, uncheckedTrackColor = p.track, uncheckedBorderColor = p.soft),
        )
    }
}

@Composable
private fun ListsDialog(s: TodoState, onChange: ((TodoState) -> TodoState, String?) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var editing by remember { mutableStateOf<Long?>(null) }
    var name by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<Long?>(null) }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(28.dp)).background(if (p.glass) Color(0xFF2B2350) else p.ground).verticalScroll(rememberScrollState()).padding(vertical = 18.dp)) {
            Text("Lists", color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            Text("Tap a colour to change it. New lists are made by typing a name when you add a task.", color = p.soft, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(8.dp))
            s.lists.forEach { l ->
                val count = s.tasks.count { it.listId == l.id && !it.done }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).clickable { onChange({ Rules.recolorList(it, l.id) }, null) }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(20.dp).clip(CircleShape).background(Color(l.color)))
                    }
                    if (editing == l.id) {
                        OutlinedTextField(
                            value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.accent, unfocusedBorderColor = p.track, focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.accent),
                        )
                        Text("Save", color = p.accent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                            onChange({ Rules.renameList(it, l.id, name) }, null); editing = null
                        }.padding(12.dp))
                    } else {
                        Column(Modifier.weight(1f).clickable { editing = l.id; name = l.name }.padding(vertical = 8.dp)) {
                            Text(l.name, color = p.ink, fontSize = 16.sp)
                            Text("$count open · tap to rename", color = p.soft, fontSize = 12.sp)
                        }
                        if (l.id != 1L) IconButton(onClick = { deleting = l.id }) { Icon(Icons.Filled.Delete, contentDescription = "Delete list", tint = p.soft) }
                    }
                }
            }
        }
    }
    deleting?.let { id ->
        val l = s.lists.first { it.id == id }
        ConfirmDialog("Delete \"${l.name}\"?", "Its tasks move to Personal.", "Delete", danger = true,
            onConfirm = { deleting = null; onChange({ Rules.deleteList(it, id) }, "List deleted") }, onDismiss = { deleting = null })
    }
}

private val widgetStyles = listOf("ring" to "Ring · goal ring and priority strips", "cards" to "Cards · each task its own card", "block" to "Colour block · bold top, calm list", "classic" to "Classic · the original plain look")

@Composable
private fun AutoBackupList(uri: String, onPick: (TodoState) -> Unit, onFail: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<com.prismtechbd.leveluptodo.data.Backups.Item>?>(null) }
    androidx.compose.runtime.LaunchedEffect(uri) {
        items = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.prismtechbd.leveluptodo.data.Backups.list(context, uri) }.getOrDefault(emptyList())
        }
    }
    val fmt = java.text.SimpleDateFormat("EEE d MMM yyyy, h:mm a", java.util.Locale.getDefault())
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, titleContentColor = p.ink, textContentColor = p.ink,
        title = { Text("Restore from auto-backup") },
        text = {
            Column {
                val list = items
                when {
                    list == null -> Text("Looking…", color = p.soft)
                    list.isEmpty() -> Text("No auto-backups in that folder yet.", color = p.soft)
                    else -> list.forEach { b ->
                        Text(
                            fmt.format(java.util.Date(b.modified)), color = p.ink, fontSize = 16.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                val st = com.prismtechbd.leveluptodo.data.Backups.read(context, b.uri)
                                if (st != null) onPick(st) else onFail()
                            }.padding(vertical = 12.dp, horizontal = 4.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Close", color = p.ink) } },
    )
}

@Composable
private fun SettingsBlocks(s: TodoState, onChange: ((TodoState) -> TodoState, String?) -> Unit, onDismiss: () -> Unit) {
    var edit by remember { mutableStateOf<com.prismtechbd.leveluptodo.data.Block?>(null) }
    var add by remember { mutableStateOf(false) }
    val p = LocalPalette.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, titleContentColor = p.ink, textContentColor = p.ink,
        title = { Text("Fixed blocks") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Time that's already taken. To skip or move one for a single day, tap it on the Plan page.", color = p.soft, fontSize = 13.sp)
                if (s.blocks.isEmpty()) Text("No blocks yet.", color = p.soft, modifier = Modifier.padding(top = 10.dp))
                s.blocks.sortedBy { it.start }.forEach { b ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { edit = b }.padding(vertical = 10.dp)) {
                        Text(b.name, color = p.ink, fontSize = 15.sp)
                        Text("${clockLabel(b.start)} – ${clockLabel(b.end)} · ${daysLabel(b.days)}", color = p.soft, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { add = true }) { Text("+ Add block", color = p.accent) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Done", color = p.ink) } },
    )
    if (add || edit != null) BlockDialog(edit,
        onSave = { b -> add = false; edit = null; onChange({ com.prismtechbd.leveluptodo.data.Schedule.saveBlock(it, b) }, null) },
        onDelete = { id -> add = false; edit = null; onChange({ com.prismtechbd.leveluptodo.data.Schedule.deleteBlock(it, id) }, null) },
        onDismiss = { add = false; edit = null })
}
