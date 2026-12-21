package com.example.app.data.source

import com.example.app.domain.model.TaskException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Keeps tasks in memory for the lifetime of the process.
 *
 * Every write runs under a [Mutex], so concurrent add/toggle/delete calls never lose updates.
 * Ids have the form `task-N`, where N increases monotonically and starts after the highest seeded id.
 */
internal class InMemoryTaskDataSource(initialTasks: List<TaskDto> = emptyList()) {

    private val mutex = Mutex()
    private val state = MutableStateFlow(initialTasks)
    private var lastId = initialTasks.maxOfOrNull { it.id.removePrefix(ID_PREFIX).toIntOrNull() ?: 0 } ?: 0

    val tasks: StateFlow<List<TaskDto>> = state.asStateFlow()

    suspend fun add(title: String): TaskDto = mutex.withLock {
        lastId++
        val task = TaskDto(id = "$ID_PREFIX$lastId", title = title, completed = false)
        state.value += task
        task
    }

    suspend fun toggle(id: String): TaskDto = mutex.withLock {
        val current = state.value
        val index = current.indexOfFirst { it.id == id }
        if (index == -1) throw TaskException.NotFound(id)
        val updated = current[index].copy(completed = !current[index].completed)
        state.value = current.toMutableList().apply { set(index, updated) }
        updated
    }

    suspend fun delete(id: String) {
        mutex.withLock {
            val current = state.value
            if (current.none { it.id == id }) throw TaskException.NotFound(id)
            state.value = current.filterNot { it.id == id }
        }
    }

    companion object {
        private const val ID_PREFIX = "task-"

        private val SEED_JSON = """
            [
              {"id": "task-1", "title": "Explore the Clean Architecture layers", "completed": false},
              {"id": "task-2", "title": "Add your first feature", "completed": false},
              {"id": "task-3", "title": "Run the app on Android and iOS", "completed": true}
            ]
        """.trimIndent()

        /** Sample tasks shown on first launch, decoded from JSON with kotlinx.serialization. */
        fun seedTasks(): List<TaskDto> = Json.decodeFromString<List<TaskDto>>(SEED_JSON)
    }
}
