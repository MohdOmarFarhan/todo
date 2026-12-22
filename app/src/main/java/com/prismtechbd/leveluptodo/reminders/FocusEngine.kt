package com.prismtechbd.leveluptodo.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.prismtechbd.leveluptodo.MainActivity
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.launch

/**
 * Keeps a running focus session visible and on time: a live countdown notification with Pause and Stop,
 * and an alarm at the end of each block that plays the alert and moves to the break or the next block.
 */
object FocusEngine {
    private const val LIVE = "focus_live"
    private const val ALERT = "focus_alerts"
    private const val QUICK = "quick_add"
    const val LIVE_ID = 900_010
    const val ALERT_ID = 900_011
    const val QUICK_ID = 900_020
    const val ACTION_TICK = "com.prismtechbd.leveluptodo.FOCUS_TICK"
    const val ACTION_PAUSE = "com.prismtechbd.leveluptodo.FOCUS_PAUSE"
    const val ACTION_RESUME = "com.prismtechbd.leveluptodo.FOCUS_RESUME"
    const val ACTION_STOP = "com.prismtechbd.leveluptodo.FOCUS_STOP"
    const val ACTION_DONE = "com.prismtechbd.leveluptodo.FOCUS_DONE"

    private fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(LIVE, "Focus timer", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel(ALERT, "Focus alerts", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(QUICK, "Quick add", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
    }

    private fun action(context: Context, act: String, code: Int, taskId: Long = -1) = PendingIntent.getBroadcast(
        context, code, Intent(context, FocusReceiver::class.java).setAction(act).putExtra(Reminders.EXTRA_TASK, taskId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun openApp(context: Context, code: Int, extra: String? = null) = PendingIntent.getActivity(
        context, code,
        Intent(context, MainActivity::class.java).apply { if (extra != null) putExtra(extra, true) }
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun tickIntent(context: Context) = PendingIntent.getBroadcast(
        context, -3, Intent(context, FocusReceiver::class.java).setAction(ACTION_TICK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Brings the notification and the end-of-block alarm in line with the saved state. */
    fun sync(context: Context, s: TodoState) {
        channels(context)
        val nm = NotificationManagerCompat.from(context)
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(tickIntent(context))

        quickAdd(context, s)

        val se = s.session
        if (se == null) { nm.cancel(LIVE_ID); return }
        if (!Reminders.canNotify(context)) return
        val now = System.currentTimeMillis()
        val pos = Focus.position(se, now)
        val paused = se.pausedAt != null
        val b = NotificationCompat.Builder(context, LIVE)
            .setSmallIcon(R.drawable.ic_clock)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openApp(context, LIVE_ID, MainActivity.EXTRA_FOCUS))
        val leftMin = ((pos.leftMs + 59_999) / 60_000).toInt()
        when {
            paused -> b.setContentTitle("Paused · ${se.title}").setContentText("$leftMin min left in this block")
                .addAction(0, "Resume", action(context, ACTION_RESUME, 31)).addAction(0, "Stop", action(context, ACTION_STOP, 32))
            pos.isBreak -> b.setContentTitle("Break time").setContentText("Next: focus on ${se.title}")
                .setWhen(pos.endsAt).setUsesChronometer(true).setChronometerCountDown(true)
                .addAction(0, "Pause", action(context, ACTION_PAUSE, 33)).addAction(0, "Stop", action(context, ACTION_STOP, 32))
            else -> b.setContentTitle("Focus ${pos.focusBlockNo} of ${pos.focusBlocks} · ${se.title}").setContentText("+1 XP every minute")
                .setWhen(pos.endsAt).setUsesChronometer(true).setChronometerCountDown(true)
                .addAction(0, "Pause", action(context, ACTION_PAUSE, 33)).addAction(0, "Stop", action(context, ACTION_STOP, 32))
        }
        runCatching { nm.notify(LIVE_ID, b.build()) }

        if (!paused && !pos.finished) {
            val pi = tickIntent(context)
            if (Reminders.canExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, pos.endsAt + 500, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, pos.endsAt + 500, pi)
        }
    }

    private fun quickAdd(context: Context, s: TodoState) {
        val nm = NotificationManagerCompat.from(context)
        if (!s.quickAdd || !Reminders.canNotify(context)) { nm.cancel(QUICK_ID); return }
        val n = NotificationCompat.Builder(context, QUICK)
            .setSmallIcon(R.drawable.ic_tick)
            .setContentTitle("Level Up To-Do")
            .setContentText("Tap to add a task")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openApp(context, QUICK_ID, MainActivity.EXTRA_ADD))
            .addAction(0, "Add task", openApp(context, QUICK_ID + 1, MainActivity.EXTRA_ADD))
            .build()
        runCatching { nm.notify(QUICK_ID, n) }
    }

    fun alert(context: Context, title: String, text: String, taskId: Long? = null) {
        if (!Reminders.canNotify(context)) return
        channels(context)
        val b = NotificationCompat.Builder(context, ALERT)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSmallIcon(R.drawable.ic_clock)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, ALERT_ID, MainActivity.EXTRA_FOCUS))
        if (taskId != null && taskId >= 0) b.addAction(0, "Mark task done", action(context, ACTION_DONE, 34, taskId))
        runCatching { NotificationManagerCompat.from(context).notify(ALERT_ID, b.build()) }
    }
}

class FocusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Reminders.scope.launch {
            try {
                val before = Store.current(context)
                when (intent.action) {
                    FocusEngine.ACTION_PAUSE -> Store.update(context) { Focus.pause(it) }
                    FocusEngine.ACTION_RESUME -> Store.update(context) { Focus.resume(it) }
                    FocusEngine.ACTION_STOP -> {
                        val after = Store.update(context) { Focus.finish(it, full = false) }
                        after.lastFocus?.let { r ->
                            FocusEngine.alert(context, "Focus stopped", if (r.xp > 0) "${Focus.label(r.minutes)} focused · +${r.xp} XP" else "Under 5 minutes, so no XP this time", r.taskId)
                        }
                    }
                    FocusEngine.ACTION_DONE -> {
                        val id = intent.getLongExtra(Reminders.EXTRA_TASK, -1)
                        NotificationManagerCompat.from(context).cancel(FocusEngine.ALERT_ID)
                        Store.update(context) { s -> if (s.tasks.any { it.id == id && !it.done }) Rules.toggle(s, id).state else s }
                    }
                    else -> {
                        // End of a block: finish the session, or announce the break / next block.
                        val after = Store.refresh(context)
                        val se = after.session
                        if (before.session != null && se == null && after.lastFocus != null) {
                            val r = after.lastFocus
                            FocusEngine.alert(context, "Focus session complete", "${Focus.label(r.minutes)} focused · +${r.xp} XP", r.taskId)
                        } else if (se != null) {
                            val pos = Focus.position(se)
                            if (pos.isBreak) FocusEngine.alert(context, "Break time", "Rest for ${(pos.leftMs / 60_000) + 1} minutes")
                            else FocusEngine.alert(context, "Back to focus", "Block ${pos.focusBlockNo} of ${pos.focusBlocks}: ${se.title}")
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
