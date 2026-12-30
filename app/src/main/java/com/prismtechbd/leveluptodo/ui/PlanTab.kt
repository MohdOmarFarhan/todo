package com.prismtechbd.leveluptodo.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismtechbd.leveluptodo.data.Block
import com.prismtechbd.leveluptodo.data.Priority
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Schedule
import com.prismtechbd.leveluptodo.data.Task
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val MIN_DP = 1.2.dp
private val GUTTER = 46.dp

/** One thing drawn on the timeline: a fixed block or a placed task piece. */
private sealed class Item(val start: Int, val end: Int) {
    class Fixed(val f: Schedule.Fixed) : Item(f.start, f.end)
    class Placed(val p: Schedule.Placed) : Item(p.slot.start, p.slot.start + p.slot.dur)
    var lane = 0
    var lanes = 1
}

/** Classic calendar layout: overlapping items share the width side by side. */
private fun layout(items: List<Item>) {
    val sorted = items.sortedWith(compareBy({ it.start }, { -it.end }))
    var cluster = mutableListOf<Item>()
    var clusterEnd = -1
    fun close() {
        val laneEnds = mutableListOf<Int>()
        cluster.forEach { it2 ->
            val free = laneEnds.indexOfFirst { e -> e <= it2.start }
            if (free >= 0) { it2.lane = free; laneEnds[free] = it2.end } else { it2.lane = laneEnds.size; laneEnds += it2.end }
        }
        cluster.forEach { it.lanes = max(1, laneEnds.size) }
    }
    sorted.forEach { i ->
        if (i.start >= clusterEnd && cluster.isNotEmpty()) { close(); cluster = mutableListOf() }
        cluster += i
        clusterEnd = max(clusterEnd, i.end)
    }
    if (cluster.isNotEmpty()) close()
}

fun clockLabel(min: Int): String {
    val m = ((min % 1440) + 1440) % 1440
    val h = m / 60
    return "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, m % 60, if (h < 12) "AM" else "PM")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanTab(
    s: TodoState,
    onToggle: (Long) -> Unit,
    onEdit: (Task) -> Unit,
    change: (String?, (TodoState) -> TodoState) -> Unit,
) {
    val p = LocalPalette.current
    val today = Rules.today()
    var day by remember { mutableLongStateOf(today) }
    var selected by remember { mutableStateOf<Long?>(null) }
    var showNoDate by remember { mutableStateOf(false) }
    var openSlot by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var openFixed by remember { mutableStateOf<Schedule.Fixed?>(null) }
    var blocksOpen by remember { mutableStateOf(false) }
    var editBlock by remember { mutableStateOf<Block?>(null) }
    var newBlock by remember { mutableStateOf(false) }
    var showSuggest by remember { mutableStateOf(true) }
    var now by remember { mutableIntStateOf(Rules.nowMinute()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = Rules.nowMinute() } }

    val tray = Schedule.trayFor(s, day, today)
    val noDate = Schedule.noDate(s)
    val selTask = s.tasks.firstOrNull { it.id == selected }
    val sum = Schedule.summary(s, day, today)

    Column(Modifier.fillMaxSize()) {
        // Day switcher
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = p.ink, fontSize = 28.sp, modifier = Modifier.clip(CircleShape).clickable { day--; selected = null }.padding(horizontal = 14.dp, vertical = 2.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(dayLabel(day, today), color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(java.time.LocalDate.ofEpochDay(day).format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMM")), color = p.soft, fontSize = 12.sp)
            }
            Text("›", color = p.ink, fontSize = 28.sp, modifier = Modifier.clip(CircleShape).clickable { day++; selected = null }.padding(horizontal = 14.dp, vertical = 2.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (day != today) SelChip("Back to today", false, { day = today; selected = null })
            SelChip("Fixed blocks" + if (s.blocks.isNotEmpty()) " · ${s.blocks.size}" else "", false, { blocksOpen = true })
        }

        // Free vs planned
        val over = sum.over
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).pane(p, 18).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Free ${Schedule.label(sum.free)}" + (if (day == today) " left" else "") + " · Planned ${Schedule.label(sum.planned)}",
                        color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        when {
                            sum.planned == 0 -> "Nothing planned yet"
                            over > 0 -> "Over by ${Schedule.label(over)}"
                            over == 0 -> "Fits exactly"
                            else -> "${Schedule.label(-over)} spare"
                        },
                        color = if (over > 0) HighColor else if (sum.planned == 0) p.soft else Color(0xFF2E9E6A), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    )
                }
                if (over > 0) Text(if (showSuggest) "Hide" else "Fix it", color = p.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { showSuggest = !showSuggest }.padding(8.dp))
            }
            if (over > 0 && showSuggest) {
                val sug = Schedule.suggestions(s, day, today)
                if (sug.isEmpty()) Text("Only high-priority tasks left. Free up time or trim estimates.", color = p.soft, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                else {
                    Text("Move to tomorrow?", color = p.soft, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                    sug.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(t.text, color = p.ink, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
                            Text((if (Schedule.isGuess(t)) "~" else "") + Schedule.label(Schedule.est(t)) + if (t.priority == Priority.LOW) " · low" else "", color = p.soft, fontSize = 12.sp)
                            Spacer(Modifier.width(8.dp))
                            Text("Move", color = p.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { change("Moved to tomorrow") { Schedule.moveToTomorrow(it, t.id, day) } }.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
            }
        }

        // Unscheduled tray
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Unscheduled · ${tray.size}", color = p.soft, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (noDate.isNotEmpty()) Text(if (showNoDate) "Hide no-date" else "No date · ${noDate.size}", color = p.accent, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showNoDate = !showNoDate }.padding(6.dp))
        }
        val trayItems = tray + if (showNoDate) noDate else emptyList()
        if (trayItems.isEmpty()) Text(
            if (tray.isEmpty() && s.tasks.any { it.slots.any { sl -> sl.day == day } }) "Everything due is on the timeline" else "No tasks due this day",
            color = p.soft, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
        )
        else LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(trayItems, key = { it.id }) { t ->
                val sel = t.id == selected
                Column(
                    Modifier.width(150.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) p.accent else if (p.glass) Color.White.copy(alpha = 0.12f) else p.box)
                        .border(if (t.dueDay == null) 1.dp else 0.dp, p.track, RoundedCornerShape(14.dp))
                        .clickable { selected = if (sel) null else t.id }.padding(10.dp),
                ) {
                    Text(t.text, color = if (sel) p.onAccent else p.ink, fontSize = 13.sp, maxLines = 2, fontWeight = FontWeight.Medium)
                    Text(
                        (if (Schedule.isGuess(t)) "~" else "") + Schedule.label(Schedule.est(t)) +
                            (t.dueMinute?.let { " · due ${timeLabel(it)}" } ?: "") + (if (t.dueDay == null) " · no date" else "") + (if (t.priority == Priority.HIGH) " · high" else ""),
                        color = if (sel) p.onAccent.copy(alpha = 0.85f) else if (t.priority == Priority.HIGH) HighColor else p.soft, fontSize = 11.sp, maxLines = 1,
                    )
                }
            }
        }

        // Timeline
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Timeline(
                s, day, today, now, selTask,
                onPlace = { minute -> val id = selected ?: return@Timeline; selected = null; change(null) { Schedule.place(it, id, day, minute) } },
                onTask = { pl -> openSlot = pl.task.id to pl.index },
                onFixed = { f -> openFixed = f },
                onToggle = onToggle,
            )
            if (selTask != null) Row(
                Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(RoundedCornerShape(16.dp)).background(p.accent).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tap a free spot to place “${selTask.text}”", color = p.onAccent, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(10.dp))
                Text("Cancel", color = p.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { selected = null })
            }
        }
    }

    openSlot?.let { (id, idx) ->
        val t = s.tasks.firstOrNull { it.id == id }
        val sl = t?.slots?.getOrNull(idx)
        if (t == null || sl == null) openSlot = null
        else SlotSheet(t, sl, onDismiss = { openSlot = null },
            onSlot = { f -> change(null) { Schedule.editSlot(it, id, idx, f) } },
            onUnplace = { openSlot = null; change("Back in the tray") { Schedule.unplace(it, id, sl.day) } },
            onToggle = { onToggle(id) },
            onEdit = { openSlot = null; onEdit(t) })
    }
    openFixed?.let { f ->
        FixedSheet(f, onDismiss = { openFixed = null },
            onSkip = { openFixed = null; change("Skipped for this day") { Schedule.changeBlock(it, f.block.id, f.startDay, skip = true) } },
            onRestore = { openFixed = null; change(null) { Schedule.restoreBlock(it, f.block.id, f.startDay) } },
            onMove = { st, en -> openFixed = null; change("Changed for this day only") { Schedule.changeBlock(it, f.block.id, f.startDay, skip = false, start = st, end = en) } },
            onEditBlock = { openFixed = null; editBlock = f.block })
    }
    if (blocksOpen) BlocksDialog(s, day,
        onEdit = { b -> editBlock = b }, onNew = { newBlock = true },
        onRestore = { b -> change(null) { Schedule.restoreBlock(it, b.id, day) } },
        onDismiss = { blocksOpen = false })
    if (newBlock || editBlock != null) BlockDialog(editBlock,
        onSave = { b -> newBlock = false; editBlock = null; change(null) { Schedule.saveBlock(it, b) } },
        onDelete = { id -> newBlock = false; editBlock = null; change("Block deleted") { Schedule.deleteBlock(it, id) } },
        onDismiss = { newBlock = false; editBlock = null })
}

@Composable
private fun Timeline(
    s: TodoState, day: Long, today: Long, now: Int, selTask: Task?,
    onPlace: (Int) -> Unit, onTask: (Schedule.Placed) -> Unit, onFixed: (Schedule.Fixed) -> Unit, onToggle: (Long) -> Unit,
) {
    val p = LocalPalette.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val minPx = with(density) { MIN_DP.toPx() }
    LaunchedEffect(day) {
        val target = if (day == today) max(0, now - 60) else Schedule.window(s).first.coerceAtMost(20 * 60)
        scroll.scrollTo((target * minPx).roundToInt())
    }
    val items: List<Item> = Schedule.fixedFor(s, day).map { Item.Fixed(it) } + Schedule.placedFor(s, day).map { Item.Placed(it) }
    layout(items)
    val (ws, we) = Schedule.window(s)

    Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(MIN_DP * Schedule.DAY + 16.dp).padding(top = 8.dp, bottom = 8.dp)) {
            val contentW = maxWidth - GUTTER - 12.dp
            // Hour grid, with the hours outside your day shaded.
            Box(
                Modifier.fillMaxSize().drawBehind {
                    for (h in 0..24) {
                        val y = h * 60 * minPx
                        drawLine(p.track.copy(alpha = 0.6f), Offset(GUTTER.toPx(), y), Offset(size.width, y), strokeWidth = 1f)
                    }
                    if (ws > 0) drawRect(p.soft.copy(alpha = 0.06f), Offset(GUTTER.toPx(), 0f), androidx.compose.ui.geometry.Size(size.width, ws * minPx))
                    if (we < Schedule.DAY) drawRect(p.soft.copy(alpha = 0.06f), Offset(GUTTER.toPx(), we * minPx), androidx.compose.ui.geometry.Size(size.width, (Schedule.DAY - we) * minPx))
                }.pointerInput(selTask?.id, day) {
                    detectTapGestures { off ->
                        if (selTask != null && off.x > GUTTER.toPx()) {
                            val m = ((off.y / minPx) / 15f).toInt() * 15
                            onPlace(m.coerceIn(0, Schedule.DAY - 15))
                        }
                    }
                },
            )
            for (h in 0 until 24) {
                Text(
                    if (h == 0) "12 AM" else if (h < 12) "$h AM" else if (h == 12) "12 PM" else "${h - 12} PM",
                    color = p.soft, fontSize = 10.sp,
                    modifier = Modifier.offset(x = 6.dp, y = MIN_DP * (h * 60) - 6.dp),
                )
            }
            items.forEach { it2 ->
                val top = MIN_DP * it2.start
                val h = MIN_DP * max(15, it2.end - it2.start)
                val w = contentW / it2.lanes
                val x = GUTTER + w * it2.lane
                when (it2) {
                    is Item.Fixed -> FixedBox(it2.f, Modifier.offset(x = x, y = top).width(w - 2.dp).height(h - 2.dp)) { onFixed(it2.f) }
                    is Item.Placed -> TaskBox(it2.p, day == today && it2.end <= now, Modifier.offset(x = x, y = top).width(w - 2.dp).height(h - 2.dp), { onTask(it2.p) }, { onToggle(it2.p.task.id) })
                }
            }
            if (day == today) {
                Box(Modifier.offset(x = GUTTER - 5.dp, y = MIN_DP * now - 5.dp).size(10.dp).clip(CircleShape).background(HighColor))
                Box(Modifier.offset(x = GUTTER, y = MIN_DP * now - 1.dp).width(contentW + 12.dp).height(2.dp).background(HighColor))
            }
        }
    }
}

@Composable
private fun FixedBox(f: Schedule.Fixed, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val c = Color(f.block.color)
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(c.copy(alpha = if (p.glass) 0.22f else 0.12f))
            .drawBehind {
                // Diagonal stripes mark time that's already taken.
                val step = 14.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(c.copy(alpha = 0.18f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 2f)
                    x += step
                }
                drawRect(c, Offset.Zero, androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
            }
            .clickable(onClick = onClick).padding(start = 9.dp, end = 6.dp, top = 3.dp),
    ) {
        Column {
            Text(f.block.name + if (f.changed) " · today only" else "", color = if (p.glass) Color.White else c, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic, maxLines = 1)
            Text("${clockLabel(f.start)} – ${clockLabel(f.end)}", color = p.soft, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun TaskBox(pl: Schedule.Placed, past: Boolean, modifier: Modifier, onClick: () -> Unit, onTick: () -> Unit) {
    val p = LocalPalette.current
    val t = pl.task
    val bg = if (t.done) p.accent.copy(alpha = 0.45f) else p.accent
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(bg)
            .border(if (past && !t.done) 2.dp else 0.dp, HighColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.padding(top = 2.dp).size(18.dp).clip(CircleShape).background(if (t.done) p.onAccent else Color.Transparent)
                .border(2.dp, p.onAccent, CircleShape).clickable(onClick = onTick),
            contentAlignment = Alignment.Center,
        ) { if (t.done) Text("✓", color = p.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(7.dp))
        Column {
            Text(t.text, color = p.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = if (pl.slot.dur >= 45) 2 else 1,
                textDecoration = if (t.done) TextDecoration.LineThrough else null)
            if (pl.slot.dur >= 30) Text(
                "${clockLabel(pl.slot.start)} – ${clockLabel(pl.slot.start + pl.slot.dur)}" + if (past && !t.done) " · time passed" else "",
                color = p.onAccent.copy(alpha = 0.85f), fontSize = 10.sp, maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlotSheet(t: Task, sl: com.prismtechbd.leveluptodo.data.Slot, onDismiss: () -> Unit, onSlot: ((com.prismtechbd.leveluptodo.data.Slot) -> com.prismtechbd.leveluptodo.data.Slot?) -> Unit, onUnplace: () -> Unit, onToggle: () -> Unit, onEdit: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, contentColor = p.ink) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text(t.text, color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2)
            Text("${clockLabel(sl.start)} – ${clockLabel(sl.start + sl.dur)} · ${Schedule.label(sl.dur)}", color = p.soft, fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Text("Move", color = p.soft, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                SelChip("−15 min", false, { onSlot { it.copy(start = it.start - 15) } })
                SelChip("+15 min", false, { onSlot { it.copy(start = it.start + 15) } })
                SelChip("Set start…", false, {
                    TimePickerDialog(context, { _, h, m -> onSlot { it.copy(start = h * 60 + m) } }, sl.start / 60, sl.start % 60, false).show()
                })
            }
            Text("Length", color = p.soft, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                SelChip("Shorter", false, { onSlot { it.copy(dur = it.dur - 15) } })
                SelChip("Longer", false, { onSlot { it.copy(dur = it.dur + 15) } })
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (t.done) "Mark not done" else "Mark done", color = p.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(p.accent).clickable { onToggle(); onDismiss() }.padding(horizontal = 16.dp, vertical = 11.dp))
                Text("Back to tray", color = p.ink, fontSize = 15.sp,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).border(1.5.dp, p.track, RoundedCornerShape(14.dp)).clickable(onClick = onUnplace).padding(horizontal = 14.dp, vertical = 10.dp))
                Text("Edit task", color = p.ink, fontSize = 15.sp,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).border(1.5.dp, p.track, RoundedCornerShape(14.dp)).clickable(onClick = onEdit).padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FixedSheet(f: Schedule.Fixed, onDismiss: () -> Unit, onSkip: () -> Unit, onRestore: () -> Unit, onMove: (Int, Int) -> Unit, onEditBlock: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, contentColor = p.ink) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text(f.block.name, color = p.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("${clockLabel(f.start)} – ${clockLabel(f.end)}" + if (f.changed) " · changed for this day" else "", color = p.soft, fontSize = 14.sp)
            Text("Changes here only affect this day. Other days stay the same.", color = p.soft, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelChip("Skip this day", false, onSkip)
                SelChip("Change time…", false, {
                    val st0 = f.block.start
                    TimePickerDialog(context, { _, h1, m1 ->
                        TimePickerDialog(context, { _, h2, m2 -> onMove(h1 * 60 + m1, h2 * 60 + m2) }, f.block.end / 60, f.block.end % 60, false)
                            .apply { setTitle("Ends at") }.show()
                    }, st0 / 60, st0 % 60, false).apply { setTitle("Starts at") }.show()
                })
                if (f.changed) SelChip("Undo change", false, onRestore)
            }
            Spacer(Modifier.height(10.dp))
            SelChip("Edit block for every day", false, onEditBlock)
        }
    }
}

@Composable
private fun BlocksDialog(s: TodoState, day: Long, onEdit: (Block) -> Unit, onNew: () -> Unit, onRestore: (Block) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val skipped = Schedule.skippedFor(s, day)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, titleContentColor = p.ink, textContentColor = p.ink,
        title = { Text("Fixed blocks") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Time that's already taken. Tasks are planned around these.", color = p.soft, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                if (s.blocks.isEmpty()) Text("No blocks yet. Add your classes, teaching, work, meals and sleep.", color = p.soft, fontSize = 14.sp)
                s.blocks.sortedBy { it.start }.forEach { b ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onEdit(b) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(b.color)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.name, color = p.ink, fontSize = 15.sp)
                            Text("${clockLabel(b.start)} – ${clockLabel(b.end)} · ${daysLabel(b.days)}", color = p.soft, fontSize = 12.sp)
                        }
                    }
                }
                if (skipped.isNotEmpty()) {
                    Text("Skipped on ${dayLabel(day, Rules.today()).lowercase()}", color = p.soft, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                    skipped.forEach { b ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(b.name, color = p.ink, modifier = Modifier.weight(1f))
                            Text("Restore", color = p.accent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onRestore(b) }.padding(6.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onNew) { Text("+ Add block", color = p.accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done", color = p.ink) } },
    )
}

fun daysLabel(d: List<Int>): String {
    val set = d.toSet()
    return when {
        set.size == 7 -> "Every day"
        set == Schedule.weekdays.toSet() -> "Sun–Thu"
        set == setOf(5, 6) -> "Fri–Sat"
        set.isEmpty() -> "No days"
        else -> d.sorted().joinToString(" ") { listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")[it] }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockDialog(b: Block?, onSave: (Block) -> Unit, onDelete: (Long) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var name by remember { mutableStateOf(b?.name ?: "") }
    var color by remember { mutableLongStateOf(b?.color ?: Schedule.blockColors.first()) }
    var start by remember { mutableIntStateOf(b?.start ?: 9 * 60) }
    var end by remember { mutableIntStateOf(b?.end ?: 10 * 60) }
    val days = remember { mutableStateListOf<Int>().apply { addAll(b?.days ?: Schedule.weekdays) } }
    var sleep by remember { mutableStateOf(b?.sleep ?: false) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (p.glass) Color(0xFF2B2350) else p.ground, titleContentColor = p.ink, textContentColor = p.ink,
        title = { Text(if (b == null) "New block" else "Edit block") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; error = false }, singleLine = true, isError = error,
                    placeholder = { Text("e.g. Class", color = p.soft) }, shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = p.accent, unfocusedBorderColor = p.track, focusedTextColor = p.ink, unfocusedTextColor = p.ink, cursorColor = p.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Schedule.blockNames.forEach { n -> SelChip(n, name == n, { name = n; error = false; if (n == "Sleep") { sleep = true; if (b == null) { start = 30; end = 7 * 60; days.clear(); days.addAll(0..6) } } }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SelChip("Starts ${clockLabel(start)}", false, { TimePickerDialog(context, { _, h, m -> start = h * 60 + m }, start / 60, start % 60, false).show() })
                    SelChip("Ends ${clockLabel(end)}", false, { TimePickerDialog(context, { _, h, m -> end = h * 60 + m }, end / 60, end % 60, false).show() })
                }
                if (end < start) Text("Runs past midnight, ending the next day.", color = p.soft, fontSize = 12.sp)
                if (end == start) Text("Start and end can't be the same.", color = HighColor, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEachIndexed { i, l ->
                        val on = i in days
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(if (on) p.accent else Color.Transparent).border(1.dp, if (on) p.accent else p.track, CircleShape)
                                .clickable { if (on) days.remove(i) else days.add(i) },
                            contentAlignment = Alignment.Center,
                        ) { Text(l, color = if (on) p.onAccent else p.ink, fontSize = 13.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SelChip("Every day", days.size == 7, { days.clear(); days.addAll(0..6) })
                    SelChip("Sun–Thu", days.toSet() == Schedule.weekdays.toSet(), { days.clear(); days.addAll(Schedule.weekdays) })
                    SelChip("Fri–Sat", days.toSet() == setOf(5, 6), { days.clear(); days.addAll(listOf(5, 6)) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Schedule.blockColors.forEach { c ->
                        Box(Modifier.size(26.dp).clip(CircleShape).background(Color(c)).border(if (c == color) 3.dp else 0.dp, p.ink, CircleShape).clickable { color = c })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("This is my sleep", color = p.ink, fontSize = 15.sp)
                        Text("Free time is then counted around the clock", color = p.soft, fontSize = 12.sp)
                    }
                    Switch(sleep, { sleep = it }, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent))
                }
                if (b != null) Text("Delete block", color = HighColor, fontSize = 14.sp, modifier = Modifier.clickable { onDelete(b.id) })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank() || start == end || days.isEmpty()) error = true
                else onSave(Block(id = b?.id ?: 0, name = name.trim(), color = color, start = start, end = end, days = days.sorted(), sleep = sleep, notify = b?.notify ?: false))
            }) { Text("Save", color = p.accent, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = p.ink) } },
    )
}
