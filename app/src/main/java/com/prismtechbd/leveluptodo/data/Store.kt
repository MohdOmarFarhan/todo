package com.prismtechbd.leveluptodo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.updateAll
import com.prismtechbd.leveluptodo.widget.TodoWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.todoStore: DataStore<Preferences> by preferencesDataStore(name = "todo")

/** One saved state on the phone, shared by the app and the widget. Nothing leaves the device. */
object Store {
    private val KEY = stringPreferencesKey("state")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun decode(raw: String?): TodoState =
        raw?.let { runCatching { json.decodeFromString<TodoState>(it) }.getOrNull() } ?: TodoState()

    fun flow(context: Context): Flow<TodoState> =
        context.applicationContext.todoStore.data.map { decode(it[KEY]) }

    suspend fun update(context: Context, change: (TodoState) -> TodoState): TodoState {
        val app = context.applicationContext
        var result = TodoState()
        app.todoStore.edit { prefs ->
            result = change(decode(prefs[KEY]))
            prefs[KEY] = json.encodeToString(result)
        }
        runCatching { TodoWidget().updateAll(app) }
        return result
    }
}
