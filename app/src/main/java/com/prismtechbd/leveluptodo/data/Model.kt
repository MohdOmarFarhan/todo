package com.prismtechbd.leveluptodo.data

import kotlinx.serialization.Serializable

object Priority {
    const val LOW = 0
    const val NORMAL = 1
    const val HIGH = 2
}

object Repeat {
    const val NONE = "none"
    const val DAILY = "daily"
    const val WEEKDAYS = "weekdays" // Sunday to Thursday
    const val WEEKLY = "weekly"
    const val MONTHLY = "monthly"
    val all = listOf(NONE, DAILY, WEEKDAYS, WEEKLY, MONTHLY)
}

object Remind {
    const val OFF = -1
    const val MORNING = -2 // 9:00 AM on the due day
    val options = listOf(OFF, 0, 10, 30, 60, MORNING)
}

@Serializable
data class Task(
    val id: Long,
    val text: String,
    val notes: String = "",
    val listId: Long = 1,
    val priority: Int = Priority.NORMAL,
    /** Epoch day the task is due, or null for no date. */
    val dueDay: Long? = null,
    /** Minutes after midnight, or null for "any time". */
    val dueMinute: Int? = null,
    /** The due day first set, to show how long a task has been carried over. */
    val origDue: Long? = null,
    /** Minutes before the due time, or a Remind constant. */
    val remind: Int = Remind.OFF,
    val repeat: String = Repeat.NONE,
    val done: Boolean = false,
    val doneDay: Long? = null,
    /** XP earned when ticked, so unticking takes back exactly that. */
    val xpGiven: Int = 0,
)

@Serializable
data class TaskList(
    val id: Long,
    val name: String,
    val color: Long,
)

@Serializable
data class TodoState(
    val tasks: List<Task> = emptyList(),
    val nextId: Long = 1,
    val lists: List<TaskList> = listOf(TaskList(1, "Personal", 0xFFE07A5F)),
    val nextListId: Long = 2,
    val xp: Int = 0,
    /** Tasks completed per day; key is the epoch day. */
    val log: Map<Long, Int> = emptyMap(),
    val totalDone: Int = 0,
    /** Days before this one do not count toward the streak (set by "Reset streak"). */
    val streakFrom: Long = 0,
    val bonusDay: Long = -1,
    val partyLevel: Int = 0,
    val partyUntil: Long = 0,
    val theme: String = "peach",
    val haptics: Boolean = true,
    val confetti: Boolean = true,
    val defaultRemind: Int = Remind.OFF,
    /** 6 = Saturday, 7 = Sunday, 1 = Monday (java.time DayOfWeek values). */
    val weekStart: Int = 6,
)
