package com.example.app.data.source

import kotlinx.serialization.Serializable

/** Storage representation of a task. Kept separate from the domain [com.example.app.domain.model.Task]. */
@Serializable
internal data class TaskDto(
    val id: String,
    val title: String,
    val completed: Boolean,
)
