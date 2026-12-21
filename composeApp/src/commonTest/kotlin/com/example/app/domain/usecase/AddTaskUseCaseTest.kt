package com.example.app.domain.usecase

import com.example.app.domain.model.TaskException
import com.example.app.testing.FakeTaskRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AddTaskUseCaseTest {

    private val repository = FakeTaskRepository()
    private val addTask = AddTaskUseCase(repository)

    @Test
    fun trimsTitleBeforeStoring() = runTest {
        val result = addTask("   Buy milk \n\t")

        val task = result.getOrThrow()
        assertEquals("Buy milk", task.title)
        assertFalse(task.isCompleted)
        assertEquals(listOf("Buy milk"), repository.addCalls)
        assertEquals(listOf(task), repository.tasks.value)
    }

    @Test
    fun emptyTitleFailsWithBlankTitleAndDoesNotTouchRepository() = runTest {
        val result = addTask("")

        assertIs<TaskException.BlankTitle>(result.exceptionOrNull())
        assertTrue(repository.addCalls.isEmpty())
    }

    @Test
    fun whitespaceOnlyTitleFailsWithBlankTitleAndDoesNotTouchRepository() = runTest {
        val result = addTask("  \t\n  ")

        assertIs<TaskException.BlankTitle>(result.exceptionOrNull())
        assertTrue(repository.addCalls.isEmpty())
        assertTrue(repository.tasks.value.isEmpty())
    }

    @Test
    fun titleOfMaxPlusOneCharsFailsWithTitleTooLong() = runTest {
        val result = addTask("a".repeat(AddTaskUseCase.MAX_TITLE_LENGTH + 1))

        val error = assertIs<TaskException.TitleTooLong>(result.exceptionOrNull())
        assertEquals(200, error.maxLength)
        assertTrue(repository.addCalls.isEmpty())
    }

    @Test
    fun titleOfExactlyMaxCharsIsAccepted() = runTest {
        val title = "a".repeat(200)

        val result = addTask(title)

        assertEquals(title, result.getOrThrow().title)
        assertEquals(listOf(title), repository.addCalls)
    }

    @Test
    fun lengthIsMeasuredAfterTrimming() = runTest {
        val title = "b".repeat(200)

        val result = addTask("   $title   ")

        assertEquals(title, result.getOrThrow().title)
    }

    @Test
    fun repositoryExceptionIsReturnedAsFailure() = runTest {
        val boom = IllegalStateException("disk full")
        repository.mutationError = boom

        val result = addTask("Valid")

        assertTrue(result.isFailure)
        assertSame(boom, result.exceptionOrNull())
    }
}
