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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Themes
import com.prismtechbd.leveluptodo.data.TodoState
import java.awt.FileDialog
import java.io.File
import java.time.LocalDate

private class Ask(val title: String, val text: String, val ok: String, val danger: Boolean, val run: () -> Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPage(s: TodoState, a: Actions) {
    val p = LocalP.current
    var ask by remember { mutableStateOf<Ask?>(null) }
    var auto by remember { mutableStateOf(Autostart.isOn()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 22.dp).widthIn(max = 820.dp)) {
        Text("Settings", color = p.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        Section("Theme") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Themes.all.forEach { t ->
                    val sel = (s.theme == t.id)
                    Row(
                        Modifier.clip(RoundedCornerShape(14.dp)).border(if (sel) 2.dp else 1.dp, if (sel) p.accent else p.track, RoundedCornerShape(14.dp))
                            .clickable { a.change(null) { it.copy(theme = t.id) } }.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(Color(t.light.ground)).border(4.dp, Color(t.light.accent), CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(t.name, color = p.ink, fontSize = 14.sp)
                    }
                }
            }
        }

        Section("Windows") {
            Toggle("Start with Windows", if (Autostart.available()) "Opens quietly in the tray when you sign in" else "Available in the installed app", auto) { v ->
                if (Autostart.set(v)) { auto = Autostart.isOn(); a.message(if (v) "Level Up To-Do will start with Windows" else "Won't start with Windows") }
                else a.message("Couldn't change that setting")
            }
            Toggle("Confetti", "On goals and level-ups", s.confetti) { v -> a.change(null) { it.copy(confetti = v) } }
        }

        Section("Focus") {
            Text("Focus and break length", color = p.ink)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(25 to 5, 45 to 15, 50 to 10, 90 to 20).forEach { (f, b) ->
                    Chip("$f + $b min", s.focusBlock == f && s.focusBreak == b, { a.change(null) { it.copy(focusBlock = f, focusBreak = b) } })
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Daily focus goal", color = p.ink)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 30, 60, 120, 180, 240).forEach { m -> Chip(if (m == 0) "Off" else Focus.label(m), s.focusGoalMin == m, { a.change(null) { it.copy(focusGoalMin = m) } }) }
            }
        }

        Section("Reminders") {
            Toggle("Morning check-in", "A nudge if nothing is planned for today", s.checkin) { v -> a.change(null) { it.copy(checkin = v) } }
            if (s.checkin) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7 * 60, 8 * 60, 9 * 60, 10 * 60).forEach { m -> Chip(timeText(m), s.checkinMinute == m, { a.change(null) { it.copy(checkinMinute = m) } }) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Default reminder for new tasks", color = p.ink)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.prismtechbd.leveluptodo.data.Remind.options.forEach { r -> Chip(remindText(r), s.defaultRemind == r, { a.change(null) { it.copy(defaultRemind = r) } }) }
            }
            Text("Reminders and focus alerts show while the app is running, including from the tray.", color = p.soft, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        }

        Section("Your data") {
            Text("Backups use the same file format as the phone app, so you can move your tasks between phone and PC.", color = p.soft, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button2("Back up to file") {
                    val f = pick("Save backup", FileDialog.SAVE, "LevelUpTodo-backup-${LocalDate.now()}.json")
                    if (f != null) runCatching { f.writeText(PcStore.encode(PcStore.state.value)) }
                        .onSuccess { a.message("Backup saved") }.onFailure { a.message("Couldn't save the backup") }
                }
                Button2("Restore from file") {
                    val f = pick("Restore backup", FileDialog.LOAD, null)
                    if (f != null) {
                        val st = runCatching { PcStore.decode(f.readText()) }.getOrNull()
                        if (st == null) a.message("That file isn't a Level Up To-Do backup")
                        else ask = Ask("Restore this backup?", "Everything on this PC will be replaced with the backup: ${st.tasks.size} tasks, level ${Rules.level(st.xp)}.", "Restore", true) {
                            a.change("Backup restored") { st }
                        }
                    }
                }
                Button2("Open data folder") { runCatching { java.awt.Desktop.getDesktop().open(PcStore.dir) } }
            }
            Spacer(Modifier.height(16.dp))
            Text("Resets", color = p.ink)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button2("Reset streak", color = High) { ask = Ask("Reset your streak?", "Your streak and freezes go back to zero.", "Reset", true) { a.change("Streak reset") { Rules.resetStreak(it) } } }
                Button2("Reset XP and level", color = High) { ask = Ask("Reset XP?", "Your XP and level go back to the start.", "Reset", true) { a.change("XP reset") { Rules.resetXp(it) } } }
                Button2("Delete completed tasks", color = High) { ask = Ask("Delete completed tasks?", "Finished one-off tasks are removed. Repeating tasks stay.", "Delete", true) { a.change("Completed tasks deleted") { Rules.deleteCompleted(it) } } }
                Button2("Erase everything", color = High) { ask = Ask("Erase everything?", "All tasks, lists, XP, streak and history on this PC will be deleted. Make a backup first if you might want them back.", "Erase", true) { a.change("Everything erased") { Rules.eraseAll(it) } } }
            }
        }

        Section("About") {
            Text("Level Up To-Do for Windows 1.0", color = p.ink, fontWeight = FontWeight.SemiBold)
            Text("Made by PrismTechBD. Works offline; your data stays on this PC.", color = p.soft, fontSize = 13.sp)
            Text("Closing the window keeps it running in the tray. Right-click the tray icon to exit.", color = p.soft, fontSize = 13.sp)
        }
    }

    ask?.let { q -> Confirm(q.title, q.text, q.ok, q.danger, onOk = { ask = null; q.run() }, onDismiss = { ask = null }) }
}

@Composable
private fun Toggle(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalP.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!value) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.ink, fontSize = 15.sp)
            if (sub != null) Text(sub, color = p.soft, fontSize = 12.sp)
        }
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent))
    }
}

private fun pick(title: String, mode: Int, name: String?): File? {
    val d = FileDialog(null as java.awt.Frame?, title, mode)
    if (name != null) d.file = name
    d.isVisible = true
    val file = d.file ?: return null
    return File(d.directory, file)
}
