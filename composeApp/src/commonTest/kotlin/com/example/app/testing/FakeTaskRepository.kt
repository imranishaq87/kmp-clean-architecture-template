package com.example.app.testing

import com.example.app.domain.model.Task
import com.example.app.domain.model.TaskException
import com.example.app.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/**
 * Hand-written in-memory [TaskRepository] for tests. Records calls and can be told to fail.
 */
class FakeTaskRepository(initial: List<Task> = emptyList()) : TaskRepository {

    val tasks = MutableStateFlow(initial)

    /** When non-null, every mutating call throws this. */
    var mutationError: Exception? = null

    /** When non-null, [observeTasks] emits nothing and throws this. */
    var observeError: Exception? = null

    val addCalls = mutableListOf<String>()
    val toggleCalls = mutableListOf<String>()
    val deleteCalls = mutableListOf<String>()
    var observeCalls = 0
        private set

    private var nextId = 1

    override fun observeTasks(): Flow<List<Task>> {
        observeCalls++
        val error = observeError
        return if (error != null) flow { throw error } else tasks
    }

    override suspend fun addTask(title: String): Task {
        addCalls += title
        mutationError?.let { throw it }
        val task = Task(id = "fake-${nextId++}", title = title, isCompleted = false)
        tasks.value = tasks.value + task
        return task
    }

    override suspend fun toggleTask(id: String): Task {
        toggleCalls += id
        mutationError?.let { throw it }
        val existing = tasks.value.firstOrNull { it.id == id } ?: throw TaskException.NotFound(id)
        val updated = existing.copy(isCompleted = !existing.isCompleted)
        tasks.value = tasks.value.map { if (it.id == id) updated else it }
        return updated
    }

    override suspend fun deleteTask(id: String) {
        deleteCalls += id
        mutationError?.let { throw it }
        if (tasks.value.none { it.id == id }) throw TaskException.NotFound(id)
        tasks.value = tasks.value.filterNot { it.id == id }
    }
}
