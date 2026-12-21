package com.example.app.domain.usecase

import com.example.app.domain.model.Task
import com.example.app.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow

/** Streams all tasks. */
class ObserveTasksUseCase(private val repository: TaskRepository) {
    operator fun invoke(): Flow<List<Task>> = repository.observeTasks()
}
