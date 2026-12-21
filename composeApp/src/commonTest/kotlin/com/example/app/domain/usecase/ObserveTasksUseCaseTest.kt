package com.example.app.domain.usecase

import com.example.app.domain.model.Task
import com.example.app.testing.FakeTaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ObserveTasksUseCaseTest {

    @Test
    fun emitsRepositoryTasks() = runTest {
        val seeded = listOf(Task("1", "One", isCompleted = false))
        val repository = FakeTaskRepository(seeded)

        assertEquals(seeded, ObserveTasksUseCase(repository)().first())
    }
}
