package com.example.app.domain.repository

import com.example.app.domain.model.Task
import kotlinx.coroutines.flow.Flow

/**
 * Source of truth for tasks. Implemented by the data layer.
 *
 * Mutating functions throw [com.example.app.domain.model.TaskException.NotFound]
 * when the referenced task does not exist.
 */
interface TaskRepository {

    /** Emits the current list of tasks, in insertion order, and every subsequent change. */
    fun observeTasks(): Flow<List<Task>>

    /** Creates an incomplete task with an already-validated [title] and returns it. */
    suspend fun addTask(title: String): Task

    /** Flips the completion state of the task with [id] and returns the updated task. */
    suspend fun toggleTask(id: String): Task

    /** Removes the task with [id]. */
    suspend fun deleteTask(id: String)
}
