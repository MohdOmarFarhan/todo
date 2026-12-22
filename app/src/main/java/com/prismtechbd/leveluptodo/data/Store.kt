package com.prismtechbd.leveluptodo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.updateAll
import com.prismtechbd.leveluptodo.reminders.Reminders
import com.prismtechbd.leveluptodo.widget.TodoWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.todoStore: DataStore<Preferences> by preferencesDataStore(name = "todo")

/** One saved state on the phone, shared by the app, the widget and the reminders. Nothing leaves the device. */
object Store {
    private val KEY = stringPreferencesKey("state")
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    fun decode(raw: String?): TodoState =
        raw?.let { runCatching { json.decodeFromString<TodoState>(it) }.getOrNull() } ?: TodoState()

    fun encode(s: TodoState): String = json.encodeToString(s)

    fun flow(context: Context): Flow<TodoState> =
        context.applicationContext.todoStore.data.map { Rules.normalize(decode(it[KEY])) }

    suspend fun current(context: Context): TodoState = flow(context).first()

    suspend fun update(context: Context, change: (TodoState) -> TodoState): TodoState {
        val app = context.applicationContext
        var result = TodoState()
        app.todoStore.edit { prefs ->
            result = Rules.applyBadges(Focus.finishIfDone(Rules.normalize(change(Focus.finishIfDone(Rules.normalize(decode(prefs[KEY])))))))
            prefs[KEY] = encode(result)
        }
        runCatching { Reminders.scheduleAll(app, result) }
        runCatching { com.prismtechbd.leveluptodo.reminders.FocusEngine.sync(app, result) }
        runCatching { TodoWidget().updateAll(app) }
        runCatching { com.prismtechbd.leveluptodo.widget.GoalWidget().updateAll(app) }
        runCatching { com.prismtechbd.leveluptodo.widget.FocusWidget().updateAll(app) }
        return result
    }

    /** Runs the daily roll-over and refreshes reminders and the widget. */
    suspend fun refresh(context: Context): TodoState = update(context) { it }
}
