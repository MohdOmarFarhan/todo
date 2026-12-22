package com.prismtechbd.leveluptodo.reminders

import android.app.NotificationManager
import android.content.Context
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.TodoState

/**
 * Turns Do Not Disturb on during focus blocks and off for breaks, pauses and the end.
 * It only ever undoes what it turned on itself, so a DND the person set stays as it was.
 */
object Dnd {
    private const val PREFS = "dnd"
    private const val OURS = "ours"

    fun granted(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun apply(context: Context, s: TodoState) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ours = prefs.getBoolean(OURS, false)
        val se = s.session
        val want = s.dnd && se != null && se.pausedAt == null && Focus.position(se).let { !it.isBreak && !it.finished }
        if (want && !ours) {
            if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return
            runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
                .onSuccess { prefs.edit().putBoolean(OURS, true).apply() }
        } else if (!want && ours) {
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
            }
            prefs.edit().putBoolean(OURS, false).apply()
        }
    }
}
