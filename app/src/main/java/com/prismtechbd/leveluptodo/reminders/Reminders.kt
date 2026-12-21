package com.prismtechbd.leveluptodo.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.prismtechbd.leveluptodo.MainActivity
import com.prismtechbd.leveluptodo.R
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

object Reminders {
    const val CHANNEL = "reminders"
    const val EXTRA_TASK = "taskId"
    private const val ACTION_REMIND = "com.prismtechbd.leveluptodo.REMIND"
    const val ACTION_DONE = "com.prismtechbd.leveluptodo.DONE"
    const val ACTION_SNOOZE = "com.prismtechbd.leveluptodo.SNOOZE"
    private const val ACTION_MIDNIGHT = "com.prismtechbd.leveluptodo.MIDNIGHT"
    private const val PREFS = "reminders"
    private const val KEY_IDS = "scheduled"

    fun canExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun remindIntent(context: Context, id: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context, id.toInt(),
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND).putExtra(EXTRA_TASK, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun setAlarm(context: Context, at: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        if (canExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    /** Cancels every reminder set before and sets one for each task that has one coming up. */
    fun scheduleAll(context: Context, s: TodoState) {
        val am = context.getSystemService(AlarmManager::class.java)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getStringSet(KEY_IDS, emptySet())!!.forEach { am.cancel(remindIntent(context, it.toLong())) }
        val now = System.currentTimeMillis()
        val ids = mutableSetOf<String>()
        s.tasks.forEach { t ->
            val at = Rules.remindAt(t) ?: return@forEach
            if (at > now) { setAlarm(context, at, remindIntent(context, t.id)); ids += t.id.toString() }
        }
        prefs.edit().putStringSet(KEY_IDS, ids).apply()
        scheduleMidnight(context)
    }

    private fun scheduleMidnight(context: Context) {
        val zone = ZoneId.systemDefault()
        val at = LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + 60_000
        val pi = PendingIntent.getBroadcast(
            context, -1,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_MIDNIGHT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun snooze(context: Context, id: Long) {
        setAlarm(context, System.currentTimeMillis() + 10 * 60_000, remindIntent(context, id))
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Task reminders", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    fun show(context: Context, id: Long, title: String, text: String) {
        if (!canNotify(context)) return
        ensureChannel(context)
        fun action(act: String, code: Int) = PendingIntent.getBroadcast(
            context, id.toInt() * 10 + code,
            Intent(context, ActionReceiver::class.java).setAction(act).putExtra(EXTRA_TASK, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(
            context, id.toInt(),
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_TASK, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tick)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Done", action(ACTION_DONE, 1))
            .addAction(0, "Snooze 10 min", action(ACTION_SNOOZE, 2))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id.toInt(), n) }
    }

    fun cancelShown(context: Context, id: Long) = NotificationManagerCompat.from(context).cancel(id.toInt())

    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

/** Fires a reminder, or runs the midnight roll-over. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Reminders.scope.launch {
            try {
                val s = Store.refresh(context)
                val id = intent.getLongExtra(Reminders.EXTRA_TASK, -1)
                val t = s.tasks.firstOrNull { it.id == id }
                if (id >= 0 && t != null && !t.done) {
                    val time = t.dueMinute?.let { "Due at %d:%02d".format(it / 60, it % 60) } ?: "Due today"
                    Reminders.show(context, t.id, t.text, time + " · +" + Rules.xpFor(t.priority) + " XP")
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** The "Done" and "Snooze" buttons on a reminder. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Reminders.EXTRA_TASK, -1)
        val pending = goAsync()
        Reminders.scope.launch {
            try {
                Reminders.cancelShown(context, id)
                when (intent.action) {
                    Reminders.ACTION_DONE -> Store.update(context) { s ->
                        if (s.tasks.any { it.id == id && !it.done }) Rules.toggle(s, id).state else s
                    }
                    Reminders.ACTION_SNOOZE -> Reminders.snooze(context, id)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Sets the reminders again after the phone restarts or the time changes. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Reminders.scope.launch {
            try { Store.refresh(context) } finally { pending.finish() }
        }
    }
}
