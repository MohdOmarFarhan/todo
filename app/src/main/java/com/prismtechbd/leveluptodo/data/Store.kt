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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var shared: StateFlow<TodoState?>? = null
    private var lastRaw: String? = null
    private var lastState: TodoState? = null
    private var effectsJob: Job? = null

    /** Decodes the saved JSON only when it actually changed. */
    private fun decodeCached(raw: String?): TodoState = synchronized(this) {
        val hit = lastState
        if (hit != null && raw == lastRaw) hit else decode(raw).also { lastRaw = raw; lastState = it }
    }

    /** One copy of the state for the whole app process (screen, widgets, reminders), worked out off the main thread. */
    private fun shared(app: Context): StateFlow<TodoState?> = shared ?: synchronized(this) {
        shared ?: app.todoStore.data
            .map { Schedule.clean(Countdowns.clean(Rules.normalize(decodeCached(it[KEY])))) }
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Eagerly, null)
            .also { shared = it }
    }

    fun flow(context: Context): Flow<TodoState> = shared(context.applicationContext).filterNotNull()

    suspend fun current(context: Context): TodoState = flow(context).first()

    /**
     * Saves a change. The screen sees it as soon as it is written. Reminders, the focus
     * notification and the widgets follow: right away when [wait] is true (receivers, widget
     * taps), or a moment later in the background from the app, so the screen never waits for them.
     */
    suspend fun update(context: Context, wait: Boolean = true, change: (TodoState) -> TodoState): TodoState {
        val app = context.applicationContext
        shared(app)
        var result = TodoState()
        app.todoStore.edit { prefs ->
            result = Schedule.clean(Countdowns.clean(Rules.applyBadges(Focus.finishIfDone(Rules.normalize(change(Focus.finishIfDone(Rules.normalize(decodeCached(prefs[KEY])))))))))
            prefs[KEY] = encode(result)
        }
        if (wait) {
            effectsJob?.cancel()
            effects(app, result)
        } else {
            effectsJob?.cancel()
            effectsJob = scope.launch { delay(150); effects(app, result) }
        }
        return result
    }

    private suspend fun effects(app: Context, s: TodoState) {
        runCatching { Reminders.scheduleAll(app, s) }
        runCatching { com.prismtechbd.leveluptodo.reminders.FocusEngine.sync(app, s) }
        runCatching { com.prismtechbd.leveluptodo.reminders.Dnd.apply(app, s) }
        runCatching { TodoWidget().updateAll(app) }
        runCatching { com.prismtechbd.leveluptodo.widget.GoalWidget().updateAll(app) }
        runCatching { com.prismtechbd.leveluptodo.widget.FocusWidget().updateAll(app) }
    }

    /** Runs the daily roll-over and refreshes reminders and the widget. */
    suspend fun refresh(context: Context): TodoState = update(context) { it }
}
