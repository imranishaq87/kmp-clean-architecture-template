package com.example.app.presentation

import com.example.app.domain.model.TaskException
import com.example.app.presentation.feature.tasks.TaskMessages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskMessagesTest {

    @Test
    fun blankTitleMapsToBlankTitleMessage() {
        assertEquals(TaskMessages.BLANK_TITLE, TaskMessages.forError(TaskException.BlankTitle()))
    }

    @Test
    fun titleTooLongMapsToMessageWithTheLimit() {
        val message = TaskMessages.forError(TaskException.TitleTooLong(maxLength = 42))
        assertEquals(TaskMessages.titleTooLong(42), message)
        assertTrue("42" in message)
    }

    @Test
    fun notFoundMapsToNotFoundMessageWithoutLeakingTheId() {
        val message = TaskMessages.forError(TaskException.NotFound("task-secret-7"))
        assertEquals(TaskMessages.TASK_NOT_FOUND, message)
        assertFalse("task-secret-7" in message)
    }

    @Test
    fun knownErrorsGetDistinctMessages() {
        val messages = listOf(
            TaskMessages.forError(TaskException.BlankTitle()),
            TaskMessages.forError(TaskException.TitleTooLong(200)),
            TaskMessages.forError(TaskException.NotFound("x")),
            TaskMessages.forError(IllegalStateException()),
        )
        assertEquals(messages.size, messages.toSet().size)
    }

    @Test
    fun domainMessagesAreNotShownToUsers() {
        listOf(TaskException.BlankTitle(), TaskException.TitleTooLong(200), TaskException.NotFound("x")).forEach {
            assertFalse(TaskMessages.forError(it) == it.message, "domain message leaked for ${it::class.simpleName}")
        }
    }

    @Test
    fun unexpectedErrorMapsToGenericMessageAndHidesTheRawMessage() {
        val message = TaskMessages.forError(IllegalStateException("SQL error at row 42: constraint failed"))
        assertEquals(TaskMessages.GENERIC_ERROR, message)
        assertFalse("SQL" in message)
    }

    @Test
    fun unexpectedErrorWithoutMessageMapsToGenericMessage() {
        assertEquals(TaskMessages.GENERIC_ERROR, TaskMessages.forError(RuntimeException()))
    }

    @Test
    fun unexpectedErrorUsesTheGivenFallback() {
        assertEquals(
            TaskMessages.LOAD_ERROR,
            TaskMessages.forError(RuntimeException("db offline"), fallback = TaskMessages.LOAD_ERROR),
        )
    }

    @Test
    fun domainErrorsIgnoreTheFallback() {
        assertEquals(
            TaskMessages.TASK_NOT_FOUND,
            TaskMessages.forError(TaskException.NotFound("x"), fallback = TaskMessages.LOAD_ERROR),
        )
    }
}
