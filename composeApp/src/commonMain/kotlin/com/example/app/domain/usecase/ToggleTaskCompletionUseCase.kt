package com.example.app.domain.usecase

import com.example.app.domain.model.Task
import com.example.app.domain.repository.TaskRepository

/** Marks a task completed, or back to active if it was already completed. */
class ToggleTaskCompletionUseCase(private val repository: TaskRepository) {
    suspend operator fun invoke(id: String): Result<Task> =
        runSuspendCatching { repository.toggleTask(id) }
}
