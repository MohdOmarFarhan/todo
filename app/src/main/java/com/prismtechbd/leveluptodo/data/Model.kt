package com.prismtechbd.leveluptodo.data

import kotlinx.serialization.Serializable

@Serializable
data class Task(
    val id: Long,
    val text: String,
    val done: Boolean = false,
)

@Serializable
data class TodoState(
    val tasks: List<Task> = emptyList(),
    val nextId: Long = 1,
    val xp: Int = 0,
    /** Tasks completed per day; key is the epoch day. */
    val log: Map<Long, Int> = emptyMap(),
    /** True once the clear-all bonus was given for the current list. */
    val bonus: Boolean = false,
    val partyLevel: Int = 0,
    val partyUntil: Long = 0,
    val theme: String = "peach",
)
