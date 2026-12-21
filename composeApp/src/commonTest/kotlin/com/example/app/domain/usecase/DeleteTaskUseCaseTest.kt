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

class DeleteTaskUseCaseTest {

    private val repository = FakeTaskRepository(
        listOf(Task("1", "One", isCompleted = false), Task("2", "Two", isCompleted = false)),
    )
    private val delete = DeleteTaskUseCase(repository)

    @Test
    fun deletesExistingTask() = runTest {
        val result = delete("1")

        assertTrue(result.isSuccess)
        assertEquals(listOf("2"), repository.tasks.value.map { it.id })
    }

    @Test
    fun missingTaskPropagatesNotFoundAsFailure() = runTest {
        val result = delete("missing")

        val error = assertIs<TaskException.NotFound>(result.exceptionOrNull())
        assertEquals("missing", error.id)
        assertEquals(2, repository.tasks.value.size)
    }

    @Test
    fun unexpectedRepositoryExceptionIsReturnedAsFailure() = runTest {
        val boom = RuntimeException("io")
        repository.mutationError = boom

        assertSame(boom, delete("1").exceptionOrNull())
    }
}
