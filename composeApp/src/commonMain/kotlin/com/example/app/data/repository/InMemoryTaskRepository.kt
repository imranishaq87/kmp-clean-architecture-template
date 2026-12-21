package com.example.app.data.repository

import com.example.app.data.mapper.toDomain
import com.example.app.data.source.InMemoryTaskDataSource
import com.example.app.domain.model.Task
import com.example.app.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [TaskRepository] backed by [InMemoryTaskDataSource]; translates storage DTOs into domain models. */
internal class InMemoryTaskRepository(private val dataSource: InMemoryTaskDataSource) : TaskRepository {

    override fun observeTasks(): Flow<List<Task>> =
        dataSource.tasks.map { tasks -> tasks.map { it.toDomain() } }

    override suspend fun addTask(title: String): Task = dataSource.add(title).toDomain()

    override suspend fun toggleTask(id: String): Task = dataSource.toggle(id).toDomain()

    override suspend fun deleteTask(id: String) = dataSource.delete(id)
}
