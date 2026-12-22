package com.prismtechbd.leveluptodo.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

enum class Celebration { NONE, TASK, GOAL, LEVEL_UP }

data class ToggleResult(
    val state: TodoState,
    val celebration: Celebration,
    val level: Int,
)

val ListColors = listOf(
    0xFFE07A5F, 0xFF3D7DD8, 0xFF2E9E6A, 0xFF8A5CD1, 0xFFD9A021, 0xFFD6487E, 0xFF2BA3A8, 0xFF7A7A7A,
)

/**
 * XP: +5 / +10 / +20 by priority, +20 for meeting today's goal (every task due today), +25 per achievement.
 * Levels get gradually harder: 100 XP for level 2, then 20 XP more for each level after.
 * At midnight: ticked tasks clear away (repeating ones come back on their next date), unfinished tasks
 * move to the new day, the finished day is recorded for the heatmap, and a freeze covers a missed day.
 */
object Rules {
    const val XP_GOAL = 20
    const val XP_BADGE = 25
    const val XP_STEP = 2
    private const val PARTY_MS = 45 * 60 * 1000L
    private const val KEEP_DAYS = 800

    fun xpFor(priority: Int) = when (priority) { Priority.LOW -> 5; Priority.HIGH -> 20; else -> 10 }
    fun today(): Long = LocalDate.now().toEpochDay()
    fun nowMinute(): Int = LocalTime.now().let { it.hour * 60 + it.minute }
    fun partyActive(s: TodoState, now: Long = System.currentTimeMillis()) = s.partyUntil > now

    // ---- Levels ----

    /** XP needed to go from [level] to the next one. */
    fun need(level: Int) = 100 + 20 * (level - 1)

    fun level(xp: Int): Int {
        var lvl = 1
        var left = xp
        while (left >= need(lvl)) { left -= need(lvl); lvl++ }
        return lvl
    }

    fun into(xp: Int): Int {
        var lvl = 1
        var left = xp
        while (left >= need(lvl)) { left -= need(lvl); lvl++ }
        return left
    }

    fun title(level: Int) = when {
        level >= 30 -> "Legend"
        level >= 20 -> "Master"
        level >= 15 -> "Expert"
        level >= 10 -> "Pro"
        level >= 5 -> "Achiever"
        level >= 3 -> "Doer"
        else -> "Rookie"
    }

    // ---- Today's goal ----

    fun plannedToday(s: TodoState, today: Long = today()): Int =
        s.tasks.count { !it.done && it.dueDay != null && it.dueDay <= today } + doneDueToday(s, today)

    fun doneDueToday(s: TodoState, today: Long = today()): Int = s.records.count { it.kind == "task" && it.day == today && it.wasDue }

    fun extraToday(s: TodoState, today: Long = today()): Int = s.records.count { it.kind == "task" && it.day == today && !it.wasDue }

    fun goalMet(s: TodoState, today: Long = today()): Boolean {
        val planned = plannedToday(s, today)
        return planned > 0 && doneDueToday(s, today) >= planned
    }

    fun onBreak(s: TodoState, day: Long = today()) = s.breaks.containsKey(day)

    // ---- Streaks and stats ----

    fun streak(s: TodoState, today: Long = today()): Int {
        var day = if ((s.log[today] ?: 0) > 0) today else today - 1
        var n = 0
        var steps = 0
        while (day >= s.streakFrom && steps < 4000) {
            steps++
            when {
                (s.log[day] ?: 0) > 0 -> n++
                s.breaks.containsKey(day) || s.freezeDays.contains(day) -> Unit
                else -> break
            }
            day--
        }
        return n
    }

    fun bestStreak(s: TodoState): Int {
        val active = s.log.filter { it.value > 0 && it.key >= s.streakFrom }.keys
        if (active.isEmpty()) return 0
        var best = 0
        var run = 0
        var d = active.min()
        val end = max(active.max(), today())
        while (d <= end) {
            when {
                d in active -> { run++; best = max(best, run) }
                s.breaks.containsKey(d) || s.freezeDays.contains(d) -> Unit
                else -> run = 0
            }
            d++
        }
        return best
    }

    fun weekStartDay(s: TodoState, today: Long = today()): Long {
        val date = LocalDate.ofEpochDay(today)
        var back = 0L
        while (date.minusDays(back).dayOfWeek != DayOfWeek.of(s.weekStart)) back++
        return today - back
    }

    fun doneThisWeek(s: TodoState, today: Long = today()): Int = (weekStartDay(s, today)..today).sumOf { s.log[it] ?: 0 }

    /** Planned and done for a day: from the saved record, or live for today. */
    fun planFor(s: TodoState, day: Long, today: Long = today()): Plan? =
        if (day == today) Plan(plannedToday(s, today), doneDueToday(s, today)) else s.dayPlan[day]

    fun isPerfect(p: Plan?) = p != null && p.planned > 0 && p.done >= p.planned

    fun perfectDays(s: TodoState, today: Long = today()): Int =
        s.dayPlan.values.count { isPerfect(it) } + if (goalMet(s, today)) 1 else 0

    fun bestPerfectRun(s: TodoState, today: Long = today()): Int {
        var best = 0
        var run = 0
        val days = (s.dayPlan.keys + today).sorted()
        if (days.isEmpty()) return 0
        var d = days.first()
        while (d <= today) {
            when {
                isPerfect(planFor(s, d, today)) -> { run++; best = max(best, run) }
                s.breaks.containsKey(d) -> Unit
                else -> run = 0
            }
            d++
        }
        return best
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

    fun carriedDays(t: Task): Long = if (t.dueDay != null && t.origDue != null) max(0L, t.dueDay - t.origDue) else 0L

    /** Tasks that belong to "today": due today (or carried to today), or ticked today. */
    fun isToday(t: Task, today: Long = today()) = (t.dueDay != null && t.dueDay <= today && !t.done) || (t.done && t.doneDay == today)

    // ---- The daily roll-over ----

    /** Brings the state up to date for [today]. Safe to run any number of times. */
    fun normalize(s0: TodoState, today: Long = today()): TodoState {
        var s = s0
        if (s.lastDay == 0L) s = s.copy(lastDay = today)
        if (s.lastDay < today) {
            val plans = s.dayPlan.toMutableMap()
            val freezeDays = s.freezeDays.toMutableList()
            var freezes = s.freezes
            var notice = s.freezeNotice
            var d = max(s.lastDay, today - 400)
            while (d < today) {
                val planned = s.tasks.count { !it.done && it.dueDay != null && it.dueDay <= d } +
                    if (d == s.lastDay) s.records.count { it.kind == "task" && it.day == d && it.wasDue } else 0
                val done = if (d == s.lastDay) s.records.count { it.kind == "task" && it.day == d && it.wasDue } else 0
                plans[d] = Plan(planned, done)
                val missed = (s.log[d] ?: 0) == 0 && !s.breaks.containsKey(d) && d >= s.streakFrom && !freezeDays.contains(d)
                if (missed && freezes > 0 && streak(s.copy(freezeDays = freezeDays), d - 1) > 0) {
                    freezes--
                    freezeDays += d
                    notice = today
                }
                d++
            }
            plans.keys.filter { it < today - KEEP_DAYS }.forEach { plans.remove(it) }
            s = s.copy(
                dayPlan = plans, freezes = freezes, freezeDays = freezeDays.filter { it >= today - KEEP_DAYS },
                freezeNotice = notice, lastDay = today,
                records = s.records.filter { it.day >= today - KEEP_DAYS },
            )
        }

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
        // Steps: give new ids, and +2 XP for each step newly ticked (taken back if unticked).
        var nextStep = withList.nextStepId
        val steps = clean.steps.filter { it.text.isNotBlank() }.map { if (it.id <= 0) it.copy(id = nextStep++) else it }
        val wasDone = old?.steps?.filter { it.done }?.map { it.id }?.toSet() ?: emptySet()
        val nowDone = steps.filter { it.done }.map { it.id }.toSet()
        val gained = (nowDone - wasDone).size
        val lost = (wasDone - nowDone).intersect(steps.map { it.id }.toSet()).size
        val stepXp = XP_STEP * (gained - lost)
        val today = today()
        val withSteps = clean.copy(steps = steps)
        var out = if (old == null) {
            val t = withSteps.copy(id = withList.nextId)
            withList.copy(tasks = withList.tasks + t, nextId = withList.nextId + 1)
        } else {
            withList.copy(tasks = withList.tasks.map { if (it.id == withSteps.id) withSteps.copy(focusMin = it.focusMin) else it })
        }
        if (stepXp != 0) {
            out = out.copy(
                xp = max(0, out.xp + stepXp), nextStepId = nextStep,
                records = out.records + Rec(kind = "step", day = today, xp = stepXp, listId = listId),
            )
            val before = level(withList.xp)
            if (level(out.xp) > before) out = out.copy(partyLevel = level(out.xp), partyUntil = System.currentTimeMillis() + PARTY_MS)
        } else out = out.copy(nextStepId = nextStep)
        return out
    }

    fun delete(s: TodoState, id: Long): TodoState = s.copy(tasks = s.tasks.filterNot { it.id == id })

    fun clearDone(s: TodoState): TodoState {
        val today = today()
        val kept = s.tasks.mapNotNull { t ->
            if (!t.done) t
            else if (t.repeat != Repeat.NONE) {
                t.copy(done = false, doneDay = null, xpGiven = 0, dueDay = nextDate(today, t.repeat), origDue = nextDate(today, t.repeat))
            } else null
        }
        return s.copy(tasks = kept)
    }

    private fun applyGoal(s: TodoState, today: Long): Pair<TodoState, Boolean> {
        val met = goalMet(s, today)
        return when {
            met && s.bonusDay != today -> s.copy(
                xp = s.xp + XP_GOAL, bonusDay = today,
                records = s.records + Rec(kind = "goal", day = today, xp = XP_GOAL),
            ) to true
            !met && s.bonusDay == today -> s.copy(
                xp = max(0, s.xp - XP_GOAL), bonusDay = -1,
                records = s.records.filterNot { it.kind == "goal" && it.day == today },
            ) to false
            else -> s to false
        }
    }

    fun toggle(s: TodoState, id: Long, now: Long = System.currentTimeMillis()): ToggleResult {
        val today = today()
        val task = s.tasks.find { it.id == id } ?: return ToggleResult(s, Celebration.NONE, level(s.xp))
        val nowDone = !task.done
        val minute = nowMinute()
        val log = s.log.toMutableMap()
        log[today] = max(0, (log[today] ?: 0) + if (nowDone) 1 else -1)
        log.keys.filter { it < today - KEEP_DAYS }.forEach { log.remove(it) }

        var next = if (nowDone) {
            val gain = xpFor(task.priority)
            val carried = carriedDays(task).toInt()
            val wasDue = task.dueDay != null && task.dueDay <= today
            val onTime = wasDue && carried == 0 && (task.dueMinute == null || minute <= task.dueMinute)
            val rec = Rec(
                kind = "task", taskId = task.id, day = today, minute = minute, listId = task.listId,
                priority = task.priority, xp = gain, wasDue = wasDue, onTime = onTime, carried = carried,
                repeat = task.repeat != Repeat.NONE, timed = task.dueMinute != null,
            )
            s.copy(
                tasks = s.tasks.map { if (it.id == id) it.copy(done = true, doneDay = today, xpGiven = gain) else it },
                xp = s.xp + gain, log = log, totalDone = s.totalDone + 1, records = s.records + rec,
            )
        } else {
            val lastRec = s.records.lastOrNull { it.kind == "task" && it.taskId == id && it.day == today }
            s.copy(
                tasks = s.tasks.map { if (it.id == id) it.copy(done = false, doneDay = null, xpGiven = 0) else it },
                xp = max(0, s.xp - task.xpGiven), log = log, totalDone = max(0, s.totalDone - 1),
                records = if (lastRec != null) s.records - lastRec else s.records,
            )
        }

        val (withGoal, goalNow) = applyGoal(next, today)
        next = withGoal
        var celebration = when { goalNow -> Celebration.GOAL; nowDone -> Celebration.TASK; else -> Celebration.NONE }

        // A freeze for every 7 days of streak, holding up to 2.
        val st = streak(next, today)
        if (nowDone && st > 0 && st % 7 == 0 && next.freezeEarnedDay != today && next.freezes < 2) {
            next = next.copy(freezes = min(2, next.freezes + 1), freezeEarnedDay = today)
        }

        val before = level(s.xp)
        val after = level(next.xp)
        if (after > before) {
            celebration = Celebration.LEVEL_UP
            next = next.copy(partyLevel = after, partyUntil = now + PARTY_MS)
        }
        return ToggleResult(next, celebration, after)
    }

    // ---- Break days ----

    /** Takes today off: the streak pauses, today's tasks move to tomorrow, reminders stay quiet. */
    fun takeBreak(s: TodoState, reason: String, today: Long = today()): TodoState = s.copy(
        breaks = s.breaks + (today to reason),
        tasks = s.tasks.map {
            if (!it.done && it.dueDay != null && it.dueDay <= today) it.copy(dueDay = today + 1, origDue = today + 1) else it
        },
    )

    fun endBreak(s: TodoState, today: Long = today()): TodoState = s.copy(breaks = s.breaks - today)

    // ---- Achievements ----

    /** Unlocks every achievement newly earned, adds its XP, and queues it to be shown. */
    fun applyBadges(s: TodoState, today: Long = today()): TodoState {
        var next = s
        var guard = 0
        while (guard++ < 5) {
            val fresh = Badges.all.filter { b -> !next.badges.containsKey(b.id) && b.earned(next, today) }
            if (fresh.isEmpty()) break
            val before = level(next.xp)
            next = next.copy(
                badges = next.badges + fresh.associate { it.id to today },
                unseenBadges = next.unseenBadges + fresh.map { it.id },
                xp = next.xp + XP_BADGE * fresh.size,
                records = next.records + fresh.map { Rec(kind = "badge", day = today, xp = XP_BADGE) },
            )
            if (level(next.xp) > before) next = next.copy(partyLevel = level(next.xp), partyUntil = System.currentTimeMillis() + PARTY_MS)
        }
        return next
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

    fun resetStreak(s: TodoState) = s.copy(streakFrom = today() + if ((s.log[today()] ?: 0) > 0) 1 else 0, freezes = 0)
    fun resetXp(s: TodoState) = s.copy(xp = 0, bonusDay = -1, partyLevel = 0, partyUntil = 0)
    fun deleteCompleted(s: TodoState) = s.copy(tasks = s.tasks.filterNot { it.done && it.repeat == Repeat.NONE })
    fun eraseAll(s: TodoState) = TodoState(theme = s.theme)
}
