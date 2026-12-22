package com.prismtechbd.leveluptodo.data

object Countdowns {
    val emojis = listOf("🎯", "📚", "📝", "🎓", "✈️", "🎂", "💼", "🏆", "🕌", "❤️")
    val colors = listOf(0xFFE07A5F, 0xFFD9483B, 0xFFE0A85C, 0xFF2E9E6A, 0xFF3A86C8, 0xFF7B61C9, 0xFFD4537E, 0xFF5E5E5E)

    fun upcoming(s: TodoState, today: Long = Rules.today()) = s.countdowns.filter { it.day >= today }.sortedBy { it.day }

    fun daysLeft(day: Long, today: Long = Rules.today()) = day - today

    /** "Today", "Tomorrow" or "12 days". */
    fun left(day: Long, today: Long = Rules.today()): String = when (val n = day - today) {
        0L -> "Today"
        1L -> "Tomorrow"
        else -> "$n days"
    }

    fun widgetLine(s: TodoState, today: Long = Rules.today()): String? {
        if (!s.countdownOnWidget) return null
        val c = upcoming(s, today).firstOrNull() ?: return null
        val n = c.day - today
        val tail = when (n) { 0L -> "is today"; 1L -> "is tomorrow"; else -> "in $n days" }
        return "${c.emoji} ${c.name} $tail"
    }

    /** Past countdowns tidy themselves away. */
    fun clean(s: TodoState, today: Long = Rules.today()): TodoState =
        if (s.countdowns.any { it.day < today }) s.copy(countdowns = s.countdowns.filter { it.day >= today }) else s

    fun save(s: TodoState, c: Countdown): TodoState =
        if (c.id <= 0) s.copy(countdowns = s.countdowns + c.copy(id = s.nextCountdownId), nextCountdownId = s.nextCountdownId + 1)
        else s.copy(countdowns = s.countdowns.map { if (it.id == c.id) c else it })

    fun delete(s: TodoState, id: Long): TodoState = s.copy(countdowns = s.countdowns.filter { it.id != id })
}
