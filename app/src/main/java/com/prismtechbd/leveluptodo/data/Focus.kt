package com.prismtechbd.leveluptodo.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class Position(
    /** Index of the current block, or segs.size when the session is over. */
    val index: Int,
    val isBreak: Boolean,
    /** Milliseconds left in the current block. */
    val leftMs: Long,
    /** Wall-clock time the current block ends, if running. */
    val endsAt: Long,
    val focusBlockNo: Int,
    val focusBlocks: Int,
    val finished: Boolean,
)

/** Focus sessions: +1 XP per focused minute, +10 for finishing without stopping, +20 for the daily focus goal. */
object Focus {
    const val XP_FULL = 10
    const val XP_GOAL = 20
    private const val MIN = 60_000L

    /** Splits [total] focus minutes into blocks with breaks between them. Breaks don't count toward [total]. */
    fun plan(total: Int, breaks: Boolean, block: Int, brk: Int): List<Int> {
        if (!breaks || total <= block) return listOf(total)
        val out = mutableListOf<Int>()
        var left = total
        while (left > 0) {
            val f = min(block, left)
            out += f
            left -= f
            if (left > 0) out += -brk
        }
        return out
    }

    fun elapsedMs(se: Session, now: Long = System.currentTimeMillis()): Long =
        max(0L, (se.pausedAt ?: now) - se.startedAt - se.pausedMs)

    fun position(se: Session, now: Long = System.currentTimeMillis()): Position {
        val elapsed = elapsedMs(se, now)
        var acc = 0L
        val focusBlocks = se.segs.count { it > 0 }
        var focusNo = 0
        se.segs.forEachIndexed { i, m ->
            if (m > 0) focusNo++
            val len = abs(m) * MIN
            if (elapsed < acc + len) {
                val left = acc + len - elapsed
                return Position(i, m < 0, left, now + left, max(1, focusNo), focusBlocks, false)
            }
            acc += len
        }
        return Position(se.segs.size, false, 0, now, focusBlocks, focusBlocks, true)
    }

    /** Whole minutes of focus done so far (breaks left out). */
    fun focusedMinutes(se: Session, now: Long = System.currentTimeMillis()): Int {
        val elapsed = elapsedMs(se, now)
        var acc = 0L
        var focused = 0L
        for (m in se.segs) {
            val len = abs(m) * MIN
            val part = (elapsed - acc).coerceIn(0, len)
            if (m > 0) focused += part
            acc += len
        }
        return (focused / MIN).toInt()
    }

    fun totalFocus(se: Session) = se.segs.filter { it > 0 }.sum()

    fun start(s: TodoState, taskId: Long?, total: Int, breaks: Boolean, now: Long = System.currentTimeMillis()): TodoState {
        val task = s.tasks.firstOrNull { it.id == taskId }
        return s.copy(
            session = Session(task?.id, task?.text ?: "Focus", plan(total, breaks, s.focusBlock, s.focusBreak), now),
            lastFocus = null,
        )
    }

    fun pause(s: TodoState, now: Long = System.currentTimeMillis()): TodoState {
        val se = s.session ?: return s
        return if (se.pausedAt != null) s else s.copy(session = se.copy(pausedAt = now))
    }

    fun resume(s: TodoState, now: Long = System.currentTimeMillis()): TodoState {
        val se = s.session ?: return s
        val p = se.pausedAt ?: return s
        return s.copy(session = se.copy(pausedAt = null, pausedMs = se.pausedMs + (now - p)))
    }

    /** Adds 5 minutes to the current block. */
    fun addFive(s: TodoState, now: Long = System.currentTimeMillis()): TodoState {
        val se = s.session ?: return s
        val pos = position(se, now)
        if (pos.finished) return s
        val segs = se.segs.toMutableList()
        val m = segs[pos.index]
        segs[pos.index] = if (m > 0) m + 5 else m - 5
        return s.copy(session = se.copy(segs = segs))
    }

    fun focusToday(s: TodoState, today: Long = Rules.today()) = s.records.filter { it.kind == "focus" && it.day == today }.sumOf { it.minutes }

    /** Ends the session and pays out XP. A session stopped before 5 minutes earns nothing. */
    fun finish(s: TodoState, full: Boolean, now: Long = System.currentTimeMillis()): TodoState {
        val se = s.session ?: return s
        val today = Rules.today()
        val minutes = if (full) totalFocus(se) else focusedMinutes(se, now)
        if (minutes < 5 && !full) return s.copy(session = null, lastFocus = FocusResult(se.taskId, se.title, minutes, 0, false, today))
        val task = s.tasks.firstOrNull { it.id == se.taskId }
        val xp = minutes + if (full) XP_FULL else 0
        var next = s.copy(
            session = null,
            xp = s.xp + xp,
            tasks = if (task == null) s.tasks else s.tasks.map { if (it.id == task.id) it.copy(focusMin = it.focusMin + minutes) else it },
            records = s.records + Rec(
                kind = "focus", taskId = se.taskId ?: -1, day = today, minute = Rules.nowMinute(),
                listId = task?.listId ?: 1, xp = xp, minutes = minutes,
            ),
        )
        var total = xp
        if (next.focusGoalMin > 0 && next.focusGoalDay != today && focusToday(next, today) >= next.focusGoalMin) {
            next = next.copy(
                xp = next.xp + XP_GOAL, focusGoalDay = today,
                records = next.records + Rec(kind = "focusgoal", day = today, xp = XP_GOAL),
            )
            total += XP_GOAL
        }
        val before = Rules.level(s.xp)
        if (Rules.level(next.xp) > before) next = next.copy(partyLevel = Rules.level(next.xp), partyUntil = now + 45 * 60_000L)
        return next.copy(lastFocus = FocusResult(se.taskId, se.title, minutes, total, full, today))
    }

    /** Finishes a session whose time has run out (also when the phone was off at the time). */
    fun finishIfDone(s: TodoState, now: Long = System.currentTimeMillis()): TodoState {
        val se = s.session ?: return s
        return if (se.pausedAt == null && position(se, now).finished) finish(s, full = true, now = now) else s
    }

    fun label(min: Int): String = when {
        min < 60 -> "$min m"
        min % 60 == 0 -> "${min / 60} h"
        else -> "${min / 60} h ${min % 60} m"
    }
}
