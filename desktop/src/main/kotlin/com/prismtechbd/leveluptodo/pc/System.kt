package com.prismtechbd.leveluptodo.pc

import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Rules
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.LocalDate
import kotlin.math.abs

/** Only one copy runs. A second launch tells the first to show its window, then quits. */
object Instance {
    private const val PORT = 47613
    val showRequests = MutableStateFlow(0)
    private var server: ServerSocket? = null

    fun claim(): Boolean {
        return try {
            val s = ServerSocket(PORT, 5, InetAddress.getLoopbackAddress())
            server = s
            Thread {
                while (true) {
                    runCatching { s.accept().use { showRequests.value++ } }.onFailure { if (s.isClosed) return@Thread }
                }
            }.apply { isDaemon = true }.start()
            true
        } catch (e: Exception) {
            runCatching { Socket(InetAddress.getLoopbackAddress(), PORT).use { } }
            false
        }
    }
}

/** "Start with Windows": a shortcut in the Startup folder that opens the app quietly in the tray. */
object Autostart {
    private val link: File get() = File(System.getenv("APPDATA") ?: "", "Microsoft\\Windows\\Start Menu\\Programs\\Startup\\Level Up To-Do.lnk")
    private fun exe(): String? = System.getProperty("jpackage.app-path")

    fun available() = exe() != null
    fun isOn() = link.exists()

    fun set(on: Boolean): Boolean {
        if (!on) return runCatching { link.delete(); true }.getOrDefault(false)
        val exe = exe() ?: return false
        val ps = "\$s=(New-Object -ComObject WScript.Shell).CreateShortcut('${link.absolutePath.replace("'", "''")}');" +
            "\$s.TargetPath='${exe.replace("'", "''")}';\$s.Arguments='--tray';\$s.WorkingDirectory='${File(exe).parent.replace("'", "''")}';\$s.Save()"
        return runCatching {
            val p = ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", ps).redirectErrorStream(true).start()
            p.inputStream.readBytes()
            p.waitFor() == 0 && link.exists()
        }.getOrDefault(false)
    }
}

/** Reminders, countdowns, the morning check-in, focus alerts and the midnight roll-over, checked every 10 seconds. */
object Engine {
    private val sentFile = File(PcStore.dir, "notified.txt")
    private var sentDay = Rules.today()
    private val sent = mutableSetOf<String>()
    private var lastPhase: String? = null
    private val startedAt = System.currentTimeMillis()

    init {
        runCatching {
            val lines = sentFile.readLines()
            if (lines.firstOrNull()?.toLongOrNull() == sentDay) sent += lines.drop(1)
        }
    }

    private fun mark(key: String): Boolean {
        if (!sent.add(key)) return false
        runCatching { sentFile.writeText((listOf(sentDay.toString()) + sent).joinToString("\n")) }
        return true
    }

    suspend fun run(notify: (String, String) -> Unit) {
        while (true) {
            runCatching { tick(notify) }
            delay(10_000)
        }
    }

    private fun tick(notify: (String, String) -> Unit) {
        val now = System.currentTimeMillis()
        val today = Rules.today()
        if (today != sentDay) { sentDay = today; sent.clear(); PcStore.refresh() }
        var s = PcStore.state.value

        // Focus session: phase changes and the end.
        val se = s.session
        if (se != null) {
            val pos = Focus.position(se, now)
            val phase = if (pos.finished) "end" else pos.index.toString()
            if (lastPhase != null && phase != lastPhase && se.pausedAt == null && !pos.finished) {
                if (pos.isBreak) notify("Break time", "Focus block done. Take ${abs(se.segs[pos.index])} minutes.")
                else notify("Back to focus", se.title)
            }
            lastPhase = phase
            if (pos.finished) {
                s = PcStore.refresh()
                s.lastFocus?.let { notify("Focus session complete", "${Focus.label(it.minutes)} focused · +${it.xp} XP") }
                lastPhase = null
            }
        } else lastPhase = null

        // Task reminders.
        s.tasks.forEach { t ->
            if (t.done || (t.dueDay != null && s.breaks.containsKey(t.dueDay))) return@forEach
            val at = Rules.remindAt(t) ?: return@forEach
            if (at <= now && at > now - 15 * 60_000 && at > startedAt - 60_000 && mark("r${t.id}@$at")) {
                notify(t.text, t.dueMinute?.let { "Due at " + timeText(it) } ?: "Due today")
            }
        }

        val minute = Rules.nowMinute()
        // Countdowns at 8 AM, the day before and on the day.
        if (minute >= 8 * 60) s.countdowns.forEach { c ->
            val n = c.day - today
            if ((n == 0L || n == 1L) && mark("c${c.id}@$today")) {
                notify("${c.emoji} ${c.name} " + if (n == 0L) "is today" else "is tomorrow", if (n == 0L) "Good luck. You've got this." else "One day to go.")
            }
        }
        // Morning check-in.
        if (s.checkin && minute >= s.checkinMinute && Rules.plannedToday(s, today) == 0 && !Rules.onBreak(s, today) && mark("checkin@$today")) {
            notify("No tasks today?", "Plan your day, or take today off to keep your streak safe.")
        }
    }
}

fun timeText(minute: Int): String {
    val h = minute / 60
    return "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, minute % 60, if (h < 12) "AM" else "PM")
}

fun dayText(day: Long, today: Long): String = when (day) {
    today -> "Today"
    today + 1 -> "Tomorrow"
    today - 1 -> "Yesterday"
    else -> {
        val d = LocalDate.ofEpochDay(day)
        d.format(java.time.format.DateTimeFormatter.ofPattern(if (d.year == LocalDate.ofEpochDay(today).year) "EEE, d MMM" else "d MMM yyyy"))
    }
}

fun remindText(r: Int): String = when (r) {
    -1 -> "Off"; -2 -> "9 AM that day"; 0 -> "At due time"; 60 -> "1 hour before"; else -> "$r min before"
}

fun repeatText(r: String): String = when (r) {
    "daily" -> "Daily"; "weekdays" -> "Sun–Thu"; "weekly" -> "Weekly"; "monthly" -> "Monthly"; else -> "Never"
}
