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
    val steps: List<Step> = emptyList(),
    /** Minutes of focus spent on this task. */
    val focusMin: Int = 0,
    /** Estimated minutes; null means "guess 30". */
    val estimate: Int? = null,
    /** Where the task is placed on the Day Plan timeline (one or more pieces). */
    val slots: List<Slot> = emptyList(),
)

@Serializable
data class Step(val id: Long, val text: String, val done: Boolean = false)

/**
 * A running focus session. [segs] are the planned blocks in minutes: positive for focus, negative for a break.
 * Time is measured from [startedAt], leaving out paused time.
 */
@Serializable
data class Session(
    val taskId: Long? = null,
    val title: String = "Focus",
    val segs: List<Int>,
    val startedAt: Long,
    val pausedAt: Long? = null,
    val pausedMs: Long = 0,
)

/** The last finished focus session, shown as a card until dismissed. */
@Serializable
data class FocusResult(val taskId: Long? = null, val title: String, val minutes: Int, val xp: Int, val full: Boolean, val day: Long)

@Serializable
data class TaskList(
    val id: Long,
    val name: String,
    val color: Long,
)

/** One thing that earned XP: a completed task, a met daily goal, or an achievement. */
@Serializable
data class Rec(
    val kind: String = "task", // task, goal, badge
    val taskId: Long = -1,
    val day: Long,
    val minute: Int = 0,
    val listId: Long = 1,
    val priority: Int = Priority.NORMAL,
    val xp: Int = 0,
    /** The task was planned for that day (due that day or carried to it). */
    val wasDue: Boolean = false,
    val onTime: Boolean = false,
    val carried: Int = 0,
    val repeat: Boolean = false,
    val timed: Boolean = false,
    val minutes: Int = 0,
)

/** How a finished day went: tasks planned for it, and how many of those were done. */
@Serializable
data class Plan(val planned: Int, val done: Int)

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
    val records: List<Rec> = emptyList(),
    val dayPlan: Map<Long, Plan> = emptyMap(),
    val lastDay: Long = 0,
    /** Days before this one do not count toward the streak (set by "Reset streak"). */
    val streakFrom: Long = 0,
    val breaks: Map<Long, String> = emptyMap(),
    val freezes: Int = 0,
    val freezeDays: List<Long> = emptyList(),
    val freezeEarnedDay: Long = -1,
    val freezeNotice: Long = -1,
    val bonusDay: Long = -1,
    val partyLevel: Int = 0,
    val partyUntil: Long = 0,
    val badges: Map<String, Long> = emptyMap(),
    val unseenBadges: List<String> = emptyList(),
    val theme: String = "peach",
    val haptics: Boolean = true,
    val confetti: Boolean = true,
    val sounds: Boolean = true,
    val checkin: Boolean = true,
    val checkinMinute: Int = 8 * 60,
    val defaultRemind: Int = Remind.OFF,
    /** 6 = Saturday, 7 = Sunday, 1 = Monday (java.time DayOfWeek values). */
    val weekStart: Int = 6,
    val session: Session? = null,
    val lastFocus: FocusResult? = null,
    val focusBlock: Int = 25,
    val focusBreak: Int = 5,
    val focusGoalMin: Int = 0,
    val focusGoalDay: Long = -1,
    val keepScreenOn: Boolean = true,
    val quickAdd: Boolean = false,
    val countdowns: List<Countdown> = emptyList(),
    val nextCountdownId: Long = 1,
    val countdownOnWidget: Boolean = true,
    /** off, weekly or daily. */
    val autoBackup: String = "off",
    val backupUri: String? = null,
    val lastBackup: Long = 0,
    val dnd: Boolean = false,
    /** Scroll the widget's task list. Off keeps swipes free for the launcher (app drawer). */
    val widgetScroll: Boolean = false,
    // Day Plan ("schedule"; not the older dayPlan snapshots used by Stats).
    val blocks: List<Block> = emptyList(),
    val nextBlockId: Long = 1,
    val blockChanges: List<BlockChange> = emptyList(),
    val planGap: Int = 10,
    val blockNotify: Boolean = true,
    val dayStart: Int = 7 * 60,
    val dayEnd: Int = 23 * 60,
    /** Look of the Home screen widgets: classic, ring, cards or block. */
    val widgetStyle: String = "ring",
    val nextStepId: Long = 1,
)

/** A date to count down to, like an exam. [day] is an epoch day. */
@Serializable
data class Countdown(
    val id: Long = 0,
    val name: String,
    val day: Long,
    val emoji: String = "🎯",
    val color: Long = 0xFFE07A5F,
)

/** A piece of a task placed on the timeline. [day] is an epoch day, [start] minutes after midnight. */
@Serializable
data class Slot(val day: Long, val start: Int, val dur: Int, val manual: Boolean = true)

/**
 * Time that is already taken (class, sleep...). [end] earlier than [start] means it runs past midnight.
 * [days] are 0 = Sunday ... 6 = Saturday, the day the block starts.
 */
@Serializable
data class Block(
    val id: Long = 0,
    val name: String,
    val color: Long = 0xFF7B61C9,
    val start: Int,
    val end: Int,
    val days: List<Int> = listOf(0, 1, 2, 3, 4, 5, 6),
    val sleep: Boolean = false,
    val notify: Boolean = false,
)

/** A one-day change to a block: skipped, or moved to other times. */
@Serializable
data class BlockChange(val blockId: Long, val day: Long, val skip: Boolean = false, val start: Int? = null, val end: Int? = null)
