package com.prismtechbd.leveluptodo.data

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/** Day Plan: fixed blocks, placed tasks, free time and the overbooked check. */
object Schedule {
    const val GUESS = 30
    const val DAY = 24 * 60
    val estimates = listOf(15, 30, 45, 60, 90)
    val blockNames = listOf("Class", "Teaching", "PrismTechBD", "Sleep", "Meals", "Travel")
    val blockColors = listOf(0xFF7B61C9, 0xFF3A86C8, 0xFF2E9E6A, 0xFF5E5E5E, 0xFFE0A85C, 0xFFD4537E, 0xFFE07A5F, 0xFF2A9D8F)
    val weekdays = listOf(0, 1, 2, 3, 4)

    /** 0 = Sunday ... 6 = Saturday. */
    fun dow(day: Long): Int = LocalDate.ofEpochDay(day).dayOfWeek.value % 7

    fun est(t: Task): Int = t.estimate ?: GUESS
    fun isGuess(t: Task) = t.estimate == null

    /** A fixed block's piece on one day. [start]..[end] are within 0..1440. */
    data class Fixed(val block: Block, val start: Int, val end: Int, val startDay: Long, val changed: Boolean)

    private fun occurrence(s: TodoState, b: Block, startDay: Long): Pair<Int, Int>? {
        if (dow(startDay) !in b.days) return null
        val ch = s.blockChanges.firstOrNull { it.blockId == b.id && it.day == startDay }
        if (ch?.skip == true) return null
        return (ch?.start ?: b.start) to (ch?.end ?: b.end)
    }

    fun fixedFor(s: TodoState, day: Long): List<Fixed> {
        val out = mutableListOf<Fixed>()
        s.blocks.forEach { b ->
            occurrence(s, b, day)?.let { (st, en) ->
                val changed = s.blockChanges.any { it.blockId == b.id && it.day == day }
                if (en > st) out += Fixed(b, st, en, day, changed)
                else if (en < st) out += Fixed(b, st, DAY, day, changed)
            }
            occurrence(s, b, day - 1)?.let { (st, en) ->
                val changed = s.blockChanges.any { it.blockId == b.id && it.day == day - 1 }
                if (en < st && en > 0) out += Fixed(b, 0, en, day - 1, changed)
            }
        }
        return out.sortedBy { it.start }
    }

    /** Blocks skipped on this day, so they can be restored. */
    fun skippedFor(s: TodoState, day: Long): List<Block> =
        s.blocks.filter { b -> dow(day) in b.days && s.blockChanges.any { it.blockId == b.id && it.day == day && it.skip } }

    data class Placed(val task: Task, val slot: Slot, val index: Int)

    fun placedFor(s: TodoState, day: Long): List<Placed> =
        s.tasks.flatMap { t -> t.slots.mapIndexedNotNull { i, sl -> if (sl.day == day) Placed(t, sl, i) else null } }.sortedBy { it.slot.start }

    /** Tasks due that day (today includes carried-over ones), not done, not placed yet. */
    fun trayFor(s: TodoState, day: Long, today: Long): List<Task> =
        s.tasks.filter { t -> !t.done && t.slots.none { it.day == day } && dueOn(t, day, today) }
            .sortedWith(compareBy<Task>({ it.dueMinute ?: Int.MAX_VALUE }, { -it.priority }))

    fun noDate(s: TodoState): List<Task> = s.tasks.filter { !it.done && it.dueDay == null }.sortedByDescending { it.priority }

    fun dueOn(t: Task, day: Long, today: Long): Boolean =
        t.dueDay != null && (if (day == today) t.dueDay <= today else t.dueDay == day)

    /** The part of the day that counts as awake time. */
    fun window(s: TodoState): Pair<Int, Int> =
        if (s.blocks.any { it.sleep }) 0 to DAY else s.dayStart to max(s.dayStart + 60, s.dayEnd)

    /** Minutes of the day that are free (inside the window, outside fixed blocks), from [from]. */
    fun freeMinutes(s: TodoState, day: Long, from: Int = 0): Int {
        val (ws, we) = window(s)
        val start = max(ws, from)
        if (start >= we) return 0
        val busy = BooleanArray(DAY)
        fixedFor(s, day).forEach { f -> for (m in max(f.start, start) until min(f.end, we)) busy[m] = true }
        var free = 0
        for (m in start until we) if (!busy[m]) free++
        return free
    }

    /** Work planned for that day: every unfinished task due that day, by its estimate. */
    fun plannedMinutes(s: TodoState, day: Long, today: Long): Int =
        s.tasks.filter { !it.done && (dueOn(it, day, today) || it.slots.any { sl -> sl.day == day }) }.sumOf { est(it) }

    data class Summary(val free: Int, val planned: Int) {
        val over get() = planned - free
    }

    fun summary(s: TodoState, day: Long, today: Long): Summary {
        val from = if (day == today) Rules.nowMinute() else 0
        return Summary(freeMinutes(s, day, from), plannedMinutes(s, day, today))
    }

    /** Low-priority tasks to move to tomorrow until the day fits. Never acted on without approval. */
    fun suggestions(s: TodoState, day: Long, today: Long): List<Task> {
        var over = summary(s, day, today).over
        if (over <= 0) return emptyList()
        val out = mutableListOf<Task>()
        s.tasks.filter { !it.done && dueOn(it, day, today) && it.priority != Priority.HIGH }
            .sortedWith(compareBy<Task>({ it.priority }, { it.slots.isNotEmpty() }, { -(it.dueMinute ?: 0) }))
            .forEach { t -> if (over > 0) { out += t; over -= est(t) } }
        return out
    }

    fun moveToTomorrow(s: TodoState, id: Long, day: Long): TodoState =
        s.copy(tasks = s.tasks.map { if (it.id == id) it.copy(dueDay = day + 1, origDue = if (it.origDue == it.dueDay) day + 1 else it.origDue, slots = emptyList()) else it })

    // ---- Placing ----

    fun place(s: TodoState, id: Long, day: Long, start: Int): TodoState = s.copy(tasks = s.tasks.map { t ->
        if (t.id != id) t else {
            val dur = est(t)
            val st = start.coerceIn(0, DAY - 15)
            t.copy(
                dueDay = t.dueDay ?: day,
                origDue = t.origDue ?: day,
                slots = t.slots.filter { it.day == day } + Slot(day, st, min(dur, DAY - st), manual = true),
            )
        }
    })

    fun editSlot(s: TodoState, id: Long, index: Int, change: (Slot) -> Slot?): TodoState = s.copy(tasks = s.tasks.map { t ->
        if (t.id != id || index !in t.slots.indices) t
        else t.copy(slots = t.slots.mapIndexedNotNull { i, sl -> if (i == index) change(sl)?.let { n -> n.copy(start = n.start.coerceIn(0, DAY - 15), dur = n.dur.coerceIn(15, DAY - n.start.coerceIn(0, DAY - 15))) } else sl })
    })

    fun unplace(s: TodoState, id: Long, day: Long): TodoState =
        s.copy(tasks = s.tasks.map { if (it.id == id) it.copy(slots = it.slots.filter { sl -> sl.day != day }) else it })

    // ---- Blocks ----

    fun saveBlock(s: TodoState, b: Block): TodoState =
        if (b.id <= 0) s.copy(blocks = s.blocks + b.copy(id = s.nextBlockId), nextBlockId = s.nextBlockId + 1)
        else s.copy(blocks = s.blocks.map { if (it.id == b.id) b else it })

    fun deleteBlock(s: TodoState, id: Long): TodoState =
        s.copy(blocks = s.blocks.filter { it.id != id }, blockChanges = s.blockChanges.filter { it.blockId != id })

    fun changeBlock(s: TodoState, blockId: Long, startDay: Long, skip: Boolean, start: Int? = null, end: Int? = null): TodoState =
        s.copy(blockChanges = s.blockChanges.filterNot { it.blockId == blockId && it.day == startDay } + BlockChange(blockId, startDay, skip, start, end))

    fun restoreBlock(s: TodoState, blockId: Long, startDay: Long): TodoState =
        s.copy(blockChanges = s.blockChanges.filterNot { it.blockId == blockId && it.day == startDay })

    /**
     * Keeps placements tidy: a slot only lives on its task's due day and never in the past, so a
     * carried-over or repeated task arrives in the tray without its old time. Old one-day block changes go.
     */
    fun clean(s: TodoState, today: Long = Rules.today()): TodoState {
        var changed = false
        val tasks = s.tasks.map { t ->
            if (t.slots.isEmpty()) t else {
                val keep = t.slots.filter { it.day >= today && it.day == t.dueDay }
                if (keep.size != t.slots.size) { changed = true; t.copy(slots = keep) } else t
            }
        }
        val changes = s.blockChanges.filter { it.day >= today - 1 }
        if (changes.size != s.blockChanges.size) changed = true
        return if (changed) s.copy(tasks = tasks, blockChanges = changes) else s
    }

    fun label(min: Int): String = when {
        min <= 0 -> "0m"
        min < 60 -> "${min}m"
        min % 60 == 0 -> "${min / 60}h"
        else -> "${min / 60}h ${min % 60}m"
    }
}
