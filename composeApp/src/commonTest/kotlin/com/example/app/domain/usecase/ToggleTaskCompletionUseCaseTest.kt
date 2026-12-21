package com.example.app.domain.usecase

import com.example.app.domain.model.Task
import com.example.app.domain.model.TaskException
import com.example.app.testing.FakeTaskRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ToggleTaskCompletionUseCaseTest {

    private val repository = FakeTaskRepository(
        listOf(Task("1", "One", isCompleted = false), Task("2", "Two", isCompleted = true)),
    )
    private val toggle = ToggleTaskCompletionUseCase(repository)

    @Test
    fun togglesIncompleteTaskToCompleted() = runTest {
        val result = toggle("1")

        assertEquals(Task("1", "One", isCompleted = true), result.getOrThrow())
        assertTrue(repository.tasks.value.first { it.id == "1" }.isCompleted)
    }

    @Test
    fun togglesCompletedTaskBackToActive() = runTest {
        val result = toggle("2")

        assertEquals(false, result.getOrThrow().isCompleted)
    }

    @Test
    fun missingTaskPropagatesNotFoundAsFailure() = runTest {
        val result = toggle("missing")

        val error = assertIs<TaskException.NotFound>(result.exceptionOrNull())
        assertEquals("missing", error.id)
        assertEquals(listOf("missing"), repository.toggleCalls)
    }

    @Test
    fun unexpectedRepositoryExceptionIsReturnedAsFailure() = runTest {
        val boom = RuntimeException("io")
        repository.mutationError = boom

        assertSame(boom, toggle("1").exceptionOrNull())
    }
}
