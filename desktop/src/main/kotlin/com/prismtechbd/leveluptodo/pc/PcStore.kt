package com.prismtechbd.leveluptodo.pc

import com.prismtechbd.leveluptodo.data.Countdowns
import com.prismtechbd.leveluptodo.data.Focus
import com.prismtechbd.leveluptodo.data.Rules
import com.prismtechbd.leveluptodo.data.TodoState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The saved state on this PC, in %APPDATA%\LevelUpTodo. Same JSON as the phone app's backups. */
object PcStore {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
    val dir: File = File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "LevelUpTodo").apply { mkdirs() }
    private val file = File(dir, "state.json")

    fun decode(text: String): TodoState = json.decodeFromString(TodoState.serializer(), text)
    fun encode(s: TodoState): String = json.encodeToString(TodoState.serializer(), s)

    private fun pipe(s0: TodoState, change: (TodoState) -> TodoState): TodoState =
        com.prismtechbd.leveluptodo.data.Schedule.clean(Countdowns.clean(Rules.applyBadges(Focus.finishIfDone(Rules.normalize(change(Focus.finishIfDone(Rules.normalize(s0))))))))

    private val _state = MutableStateFlow(pipe(runCatching { decode(file.readText()) }.getOrElse { TodoState() }) { it })
    val state: StateFlow<TodoState> = _state

    @Synchronized
    fun update(change: (TodoState) -> TodoState): TodoState {
        val r = pipe(_state.value, change)
        runCatching {
            val tmp = File(dir, "state.tmp")
            tmp.writeText(encode(r))
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
        _state.value = r
        return r
    }

    fun refresh() = update { it }
}
