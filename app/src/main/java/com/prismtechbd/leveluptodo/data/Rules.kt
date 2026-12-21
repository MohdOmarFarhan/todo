package com.prismtechbd.leveluptodo.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.max

enum class Celebration { NONE, TASK, ALL_DONE, LEVEL_UP }

data class ToggleResult(
    val state: TodoState,
    val celebration: Celebration,
    val level: Int,
)

val ListColors = listOf(
    0xFFE07A5F, 0xFF3D7DD8, 0xFF2E9E6A, 0xFF8A5CD1, 0xFFD9A021, 0xFFD6487E, 0xFF2BA3A8, 0xFF7A7A7A,
)

/**
 * XP: +5 / +10 / +20 by priority, +20 for finishing everything due today, a new level every 100 XP.
 * At midnight, ticked tasks clear away (repeating ones come back on their next date)
 * and unfinished tasks move to the new day, again every day until done.
 */
object Rules {
    const val XP_BONUS = 20
    const val PER_LEVEL = 100
    private const val PARTY_MS = 45 * 60 * 1000L

    fun xpFor(priority: Int) = when (priority) { Priority.LOW -> 5; Priority.HIGH -> 20; else -> 10 }
    fun level(xp: Int) = xp / PER_LEVEL + 1
    fun into(xp: Int) = xp % PER_LEVEL
    fun today(): Long = LocalDate.now().toEpochDay()
    fun partyActive(s: TodoState, now: Long = System.currentTimeMillis()) = s.partyUntil > now

    // ---- Streaks and stats ----

    fun streak(s: TodoState, today: Long = today()): Int {
        var day = if ((s.log[today] ?: 0) > 0) today else today - 1
        var n = 0
        while (day >= s.streakFrom && (s.log[day] ?: 0) > 0 && n < 3660) { n++; day-- }
        return n
    }

    fun bestStreak(s: TodoState): Int {
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        s.log.filter { it.value > 0 && it.key >= s.streakFrom }.keys.sorted().forEach { d ->
            run = if (d == prev + 1) run + 1 else 1
            best = max(best, run)
            prev = d
        }
        return best
    }

    fun doneThisWeek(s: TodoState, today: Long = today()): Int {
        val date = LocalDate.ofEpochDay(today)
        val start = DayOfWeek.of(s.weekStart)
        var back = 0
        while (date.minusDays(back.toLong()).dayOfWeek != start) back++
        return (today - back..today).sumOf { s.log[it] ?: 0 }
    }

    // ---- Dates ----

    fun nextDate(from: Long, repeat: String): Long {
        val d = LocalDate.ofEpochDay(from)
        return when (repeat) {
            Repeat.DAILY -> d.plusDays(1)
            Repeat.WEEKDAYS -> {
                var n = d.plusDays(1)
                while (n.dayOfWeek == DayOfWeek.FRIDAY || n.dayOfWeek == DayOfWeek.SATURDAY) n = n.plusDays(1)
                n
            }
            Repeat.WEEKLY -> d.plusWeeks(1)
            Repeat.MONTHLY -> d.plusMonths(1)
            else -> d
        }.toEpochDay()
    }

    /** When the reminder for this task should fire, in epoch millis, or null. */
    fun remindAt(t: Task, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (t.done || t.remind == Remind.OFF || t.dueDay == null) return null
        val date = LocalDate.ofEpochDay(t.dueDay)
        val at: LocalDateTime = if (t.remind == Remind.MORNING) {
            date.atTime(9, 0)
        } else {
            val m = t.dueMinute ?: (9 * 60)
            date.atTime(m / 60, m % 60).minusMinutes(t.remind.toLong())
        }
        return at.atZone(zone).toInstant().toEpochMilli()
    }

    // ---- The daily roll-over ----

    /** Brings the state up to date for [today]. Safe to run any number of times. */
    fun normalize(s: TodoState, today: Long = today()): TodoState {
        var changed = false
        val tasks = s.tasks.mapNotNull { t ->
            when {
                t.done && (t.doneDay ?: Long.MIN_VALUE) < today -> {
                    changed = true
                    if (t.repeat != Repeat.NONE) {
                        var next = nextDate(t.doneDay ?: today, t.repeat)
                        while (next < today) next = nextDate(next, t.repeat)
                        t.copy(done = false, doneDay = null, xpGiven = 0, dueDay = next, origDue = next)
                    } else null
                }
                !t.done && t.dueDay != null && t.dueDay < today -> {
                    changed = true
                    t.copy(dueDay = today, origDue = t.origDue ?: t.dueDay)
                }
                else -> t
            }
        }
        return if (changed) s.copy(tasks = tasks) else s
    }

    fun carriedDays(t: Task): Long = if (t.dueDay != null && t.origDue != null) max(0L, t.dueDay - t.origDue) else 0L

    /** Tasks that count as "today": due today (or carried to today), or ticked today. */
    fun isToday(t: Task, today: Long = today()) = t.dueDay == today || (t.done && t.doneDay == today)

    // ---- Changes ----

    fun listIdFor(s: TodoState, name: String): Pair<TodoState, Long> {
        val clean = name.trim().ifEmpty { "Personal" }
        s.lists.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.let { return s to it.id }
        val id = s.nextListId
        val color = ListColors[(s.lists.size) % ListColors.size]
        return s.copy(lists = s.lists + TaskList(id, clean, color), nextListId = id + 1) to id
    }

    fun save(s: TodoState, draft: Task, listName: String): TodoState {
        if (draft.text.isBlank()) return s
        val (withList, listId) = listIdFor(s, listName)
        val old = withList.tasks.firstOrNull { it.id == draft.id }
        val clean = draft.copy(
            text = draft.text.trim(),
            notes = draft.notes.trim(),
            listId = listId,
            origDue = if (old?.dueDay == draft.dueDay) old?.origDue ?: draft.dueDay else draft.dueDay,
            remind = if (draft.dueDay == null) Remind.OFF else draft.remind,
        )
        return if (old == null) {
            val t = clean.copy(id = withList.nextId)
            withList.copy(tasks = withList.tasks + t, nextId = withList.nextId + 1)
        } else {
            withList.copy(tasks = withList.tasks.map { if (it.id == clean.id) clean else it })
        }
    }

    fun delete(s: TodoState, id: Long): TodoState = s.copy(tasks = s.tasks.filterNot { it.id == id })

    fun clearDone(s: TodoState): TodoState {
        val today = today()
        // Ticked tasks leave now; repeating ones jump straight to their next date.
        return normalize(s.copy(tasks = s.tasks.map { if (it.done) it.copy(doneDay = today - 1) else it }), today)
    }

    fun toggle(s: TodoState, id: Long, now: Long = System.currentTimeMillis()): ToggleResult {
        val today = today()
        val task = s.tasks.find { it.id == id } ?: return ToggleResult(s, Celebration.NONE, level(s.xp))
        val nowDone = !task.done
        val gain = if (nowDone) xpFor(task.priority) else -task.xpGiven
        val updated = if (nowDone) task.copy(done = true, doneDay = today, xpGiven = gain)
        else task.copy(done = false, doneDay = null, xpGiven = 0, dueDay = task.dueDay ?: null)
        val tasks = s.tasks.map { if (it.id == id) updated else it }

        val log = s.log.toMutableMap()
        log[today] = max(0, (log[today] ?: 0) + if (nowDone) 1 else -1)
        log.keys.filter { it < today - 800 }.forEach { log.remove(it) }

        var xp = max(0, s.xp + gain)
        var bonusDay = s.bonusDay
        var celebration = if (nowDone) Celebration.TASK else Celebration.NONE
        val todays = tasks.filter { isToday(it, today) }
        val allDone = todays.isNotEmpty() && todays.all { it.done }
        if (allDone && bonusDay != today) { xp += XP_BONUS; bonusDay = today; celebration = Celebration.ALL_DONE }
        if (!allDone && bonusDay == today) { xp = max(0, xp - XP_BONUS); bonusDay = -1 }

        val before = level(s.xp)
        val after = level(xp)
        var partyLevel = s.partyLevel
        var partyUntil = s.partyUntil
        if (after > before) { celebration = Celebration.LEVEL_UP; partyLevel = after; partyUntil = now + PARTY_MS }

        val next = s.copy(
            tasks = tasks, xp = xp, log = log, bonusDay = bonusDay,
            totalDone = max(0, s.totalDone + if (nowDone) 1 else -1),
            partyLevel = partyLevel, partyUntil = partyUntil,
        )
        return ToggleResult(next, celebration, after)
    }

    // ---- Lists ----

    fun renameList(s: TodoState, id: Long, name: String): TodoState {
        val clean = name.trim()
        if (clean.isEmpty() || s.lists.any { it.id != id && it.name.equals(clean, true) }) return s
        return s.copy(lists = s.lists.map { if (it.id == id) it.copy(name = clean) else it })
    }

    fun recolorList(s: TodoState, id: Long): TodoState = s.copy(lists = s.lists.map {
        if (it.id == id) it.copy(color = ListColors[(ListColors.indexOf(it.color) + 1).mod(ListColors.size)]) else it
    })

    fun deleteList(s: TodoState, id: Long): TodoState {
        if (id == 1L) return s
        return s.copy(lists = s.lists.filterNot { it.id == id }, tasks = s.tasks.map { if (it.listId == id) it.copy(listId = 1) else it })
    }

    // ---- Resets ----

    fun resetStreak(s: TodoState) = s.copy(streakFrom = today() + if ((s.log[today()] ?: 0) > 0) 1 else 0)
    fun resetXp(s: TodoState) = s.copy(xp = 0, bonusDay = -1, partyLevel = 0, partyUntil = 0)
    fun deleteCompleted(s: TodoState) = s.copy(tasks = s.tasks.filterNot { it.done && it.repeat == Repeat.NONE })
    fun eraseAll(s: TodoState) = TodoState(theme = s.theme)
}
