package com.prismtechbd.leveluptodo.data

import java.time.LocalDate
import kotlin.math.max

enum class Celebration { NONE, TASK, ALL_DONE, LEVEL_UP }

data class ToggleResult(
    val state: TodoState,
    val celebration: Celebration,
    val level: Int,
)

/** Rewards: +10 XP a task, +20 XP for clearing the list, a new level every 100 XP. */
object Rules {
    const val XP_TASK = 10
    const val XP_CLEAR = 20
    const val PER_LEVEL = 100
    private const val PARTY_MS = 45 * 60 * 1000L

    fun level(xp: Int) = xp / PER_LEVEL + 1
    fun into(xp: Int) = xp % PER_LEVEL
    fun today(): Long = LocalDate.now().toEpochDay()

    fun streak(log: Map<Long, Int>, today: Long = today()): Int {
        var day = if ((log[today] ?: 0) > 0) today else today - 1
        var n = 0
        while ((log[day] ?: 0) > 0 && n < 3660) { n++; day-- }
        return n
    }

    fun partyActive(s: TodoState, now: Long = System.currentTimeMillis()) = s.partyUntil > now

    fun add(s: TodoState, text: String): TodoState {
        val clean = text.trim()
        if (clean.isEmpty()) return s
        return s.copy(tasks = s.tasks + Task(s.nextId, clean), nextId = s.nextId + 1, bonus = false)
    }

    fun delete(s: TodoState, id: Long): TodoState = s.copy(tasks = s.tasks.filterNot { it.id == id })

    fun clearDone(s: TodoState): TodoState = s.copy(tasks = s.tasks.filterNot { it.done }, bonus = false)

    fun toggle(s: TodoState, id: Long, now: Long = System.currentTimeMillis()): ToggleResult {
        val task = s.tasks.find { it.id == id } ?: return ToggleResult(s, Celebration.NONE, level(s.xp))
        val nowDone = !task.done
        val tasks = s.tasks.map { if (it.id == id) it.copy(done = nowDone) else it }

        val today = today()
        val log = s.log.toMutableMap()
        log[today] = max(0, (log[today] ?: 0) + if (nowDone) 1 else -1)
        log.keys.filter { it < today - 60 }.forEach { log.remove(it) }

        var xp = max(0, s.xp + if (nowDone) XP_TASK else -XP_TASK)
        var bonus = s.bonus
        var celebration = if (nowDone) Celebration.TASK else Celebration.NONE
        val allDone = tasks.isNotEmpty() && tasks.all { it.done }
        if (allDone && !bonus) { xp += XP_CLEAR; bonus = true; celebration = Celebration.ALL_DONE }
        if (!allDone && bonus && !nowDone) { xp = max(0, xp - XP_CLEAR); bonus = false }

        val before = level(s.xp)
        val after = level(xp)
        var partyLevel = s.partyLevel
        var partyUntil = s.partyUntil
        if (after > before) { celebration = Celebration.LEVEL_UP; partyLevel = after; partyUntil = now + PARTY_MS }

        val next = s.copy(tasks = tasks, xp = xp, log = log, bonus = bonus, partyLevel = partyLevel, partyUntil = partyUntil)
        return ToggleResult(next, celebration, after)
    }
}
