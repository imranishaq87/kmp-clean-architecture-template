package com.example.app.domain.usecase

import com.example.app.domain.model.Task
import com.example.app.domain.model.TaskException
import com.example.app.domain.repository.TaskRepository

/** Validates and creates a new task. The title is trimmed before it is stored. */
class AddTaskUseCase(private val repository: TaskRepository) {

    suspend operator fun invoke(title: String): Result<Task> {
        val trimmed = title.trim()
        return when {
            trimmed.isEmpty() -> Result.failure(TaskException.BlankTitle())
            trimmed.length > MAX_TITLE_LENGTH -> Result.failure(TaskException.TitleTooLong(MAX_TITLE_LENGTH))
            else -> runSuspendCatching { repository.addTask(trimmed) }
        }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 200
    }
}
