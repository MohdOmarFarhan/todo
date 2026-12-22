package com.prismtechbd.leveluptodo.data

import java.time.DayOfWeek
import java.time.LocalDate

class Badge(
    val id: String,
    val emoji: String,
    val title: String,
    val desc: String,
    val target: Int,
    val group: String,
    val value: (TodoState, Long) -> Int,
) {
    fun earned(s: TodoState, today: Long) = value(s, today) >= target
    fun progress(s: TodoState, today: Long) = (value(s, today).toFloat() / target).coerceIn(0f, 1f)
}

object Badges {
    private fun tasks(s: TodoState) = s.records.filter { it.kind == "task" }
    private fun perDay(s: TodoState) = tasks(s).groupingBy { it.day }.eachCount()
    private fun bool(b: Boolean) = if (b) 1 else 0

    private fun done(n: Int, emoji: String, title: String) =
        Badge("done$n", emoji, title, if (n == 1) "Finish your first task" else "Finish $n tasks", n, "Tasks done") { s, _ -> s.totalDone }

    private fun streakBadge(n: Int, emoji: String, title: String) =
        Badge("streak$n", emoji, title, "Reach a $n-day streak", n, "Streaks") { s, t -> maxOf(Rules.streak(s, t), Rules.bestStreak(s)) }

    private fun levelBadge(n: Int, emoji: String) =
        Badge("level$n", emoji, "Level $n", "Reach level $n (${Rules.title(n)})", n, "Levels") { s, _ -> Rules.level(s.xp) }

    val all: List<Badge> = listOf(
        done(1, "✅", "First step"),
        done(10, "🔟", "Getting going"),
        done(50, "🧱", "Building up"),
        done(100, "💯", "Century"),
        done(250, "🚀", "Lift-off"),
        done(500, "🏔️", "Summit"),
        done(1000, "👑", "Thousand club"),

        streakBadge(3, "🔥", "On fire"),
        streakBadge(7, "📅", "Full week"),
        streakBadge(30, "🌙", "Month strong"),
        streakBadge(100, "💎", "Unstoppable"),

        Badge("perfect1", "🎯", "Bullseye", "Meet today's goal for the first time", 1, "Daily goal") { s, t -> Rules.perfectDays(s, t) },
        Badge("perfect10", "🏹", "Sharpshooter", "Meet the daily goal 10 times", 10, "Daily goal") { s, t -> Rules.perfectDays(s, t) },
        Badge("perfect50", "🏆", "Goal machine", "Meet the daily goal 50 times", 50, "Daily goal") { s, t -> Rules.perfectDays(s, t) },
        Badge("perfectweek", "🌟", "Perfect week", "Meet the goal 7 days in a row", 7, "Daily goal") { s, t -> Rules.bestPerfectRun(s, t) },

        levelBadge(5, "⭐"),
        levelBadge(10, "🌠"),
        levelBadge(20, "🪐"),
        Badge("xp1000", "⚡", "XP hunter", "Earn 1,000 XP", 1000, "Levels") { s, _ -> s.xp },
        Badge("xp5000", "🔋", "XP legend", "Earn 5,000 XP", 5000, "Levels") { s, _ -> s.xp },

        Badge("early", "🌅", "Early bird", "Finish a task before 8 AM", 1, "Habits") { s, _ -> bool(tasks(s).any { it.minute < 8 * 60 }) },
        Badge("night", "🦉", "Night owl", "Finish a task after 11 PM", 1, "Habits") { s, _ -> bool(tasks(s).any { it.minute >= 23 * 60 }) },
        Badge("ontime", "⏰", "Right on time", "Finish 20 tasks before they're due", 20, "Habits") { s, _ -> tasks(s).count { it.onTime } },
        Badge("comeback", "↩️", "Comeback", "Finish a task carried over 3+ days", 1, "Habits") { s, _ -> bool(tasks(s).any { it.carried >= 3 }) },
        Badge("high", "🚩", "High achiever", "Finish 50 high-priority tasks", 50, "Habits") { s, _ -> tasks(s).count { it.priority == Priority.HIGH } },
        Badge("organiser", "🗂️", "Organiser", "Have 5 lists", 5, "Habits") { s, _ -> s.lists.size },
        Badge("weekend", "🏖️", "Weekend warrior", "Finish 5 tasks on a Friday or Saturday", 5, "Habits") { s, _ ->
            perDay(s).filter { (d, _) -> LocalDate.ofEpochDay(d).dayOfWeek.let { it == DayOfWeek.FRIDAY || it == DayOfWeek.SATURDAY } }.values.maxOrNull() ?: 0
        },
        Badge("marathon", "🏃", "Marathon", "Finish 10 tasks in one day", 10, "Habits") { s, _ -> perDay(s).values.maxOrNull() ?: 0 },
        Badge("hopper", "🦘", "List hopper", "Finish tasks in 3 lists in one day", 3, "Habits") { s, _ ->
            tasks(s).groupBy { it.day }.values.maxOfOrNull { day -> day.map { it.listId }.toSet().size } ?: 0
        },
        Badge("habit", "🔁", "Creature of habit", "Finish 30 repeating tasks", 30, "Habits") { s, _ -> tasks(s).count { it.repeat } },
        Badge("planner", "🗓️", "Planner", "Finish 25 tasks that had a set time", 25, "Habits") { s, _ -> tasks(s).count { it.timed } },
        Badge("focus1", "🎧", "In the zone", "Finish your first focus session", 1, "Focus") { s, _ -> s.records.count { it.kind == "focus" } },
        Badge("deepwork", "🧠", "Deep work", "Focus 90 minutes in one session", 90, "Focus") { s, _ -> s.records.filter { it.kind == "focus" }.maxOfOrNull { it.minutes } ?: 0 },
        Badge("focus10h", "⏳", "10 hours deep", "Focus for 10 hours in total", 600, "Focus") { s, _ -> s.records.filter { it.kind == "focus" }.sumOf { it.minutes } },
        Badge("focus50h", "🏛️", "50 hours deep", "Focus for 50 hours in total", 3000, "Focus") { s, _ -> s.records.filter { it.kind == "focus" }.sumOf { it.minutes } },
        Badge("focusweek", "🗝️", "Focused week", "Focus on 7 days in a row", 7, "Focus") { s, _ ->
            val days = s.records.filter { it.kind == "focus" }.map { it.day }.toSortedSet()
            var best = 0; var run = 0; var prev = Long.MIN_VALUE
            days.forEach { d -> run = if (d == prev + 1) run + 1 else 1; best = maxOf(best, run); prev = d }
            best
        },
        Badge("nightshift", "🌃", "Night shift", "Finish a focus session after 10 PM", 1, "Focus") { s, _ -> bool(s.records.any { it.kind == "focus" && it.minute >= 22 * 60 }) },
        Badge("nodistract", "📵", "No distractions", "Finish 5 full focus sessions in one day", 5, "Focus") { s, _ ->
            s.records.filter { it.kind == "focus" && it.xp > it.minutes }.groupingBy { it.day }.eachCount().values.maxOrNull() ?: 0
        },
        Badge("stepper", "🪜", "Step by step", "Tick off 50 steps", 50, "Habits") { s, _ -> s.records.filter { it.kind == "step" }.sumOf { it.xp } / Rules.XP_STEP },

        Badge("selfcare", "🌿", "Self-care", "Take a break day when you need one", 1, "Balance") { s, _ -> bool(s.breaks.isNotEmpty()) },
        Badge("backontrack", "🛤️", "Back on track", "Finish a task the day after a break", 1, "Balance") { s, _ ->
            bool(tasks(s).any { s.breaks.containsKey(it.day - 1) })
        },
        Badge("closecall", "🧊", "Close call", "Have a freeze save your streak", 1, "Balance") { s, _ -> bool(s.freezeDays.isNotEmpty()) },
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }
}
