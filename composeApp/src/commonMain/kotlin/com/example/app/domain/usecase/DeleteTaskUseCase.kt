package com.example.app.domain.usecase

import com.example.app.domain.repository.TaskRepository

/** Permanently removes a task. */
class DeleteTaskUseCase(private val repository: TaskRepository) {
    suspend operator fun invoke(id: String): Result<Unit> =
        runSuspendCatching { repository.deleteTask(id) }
}
