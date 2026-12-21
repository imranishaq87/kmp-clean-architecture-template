package com.example.app.domain.model

/**
 * Errors raised by the task domain. Callers receive them wrapped in [Result.failure].
 *
 * Messages are diagnostics for logs and debugging, not user-facing text: the presentation
 * layer chooses what to show based on the exception type.
 */
sealed class TaskException(message: String) : Exception(message) {

    /** The title was empty or only whitespace. */
    class BlankTitle : TaskException("Task title must not be blank")

    /** The title exceeded [maxLength] characters after trimming. */
    class TitleTooLong(val maxLength: Int) :
        TaskException("Task title must be at most $maxLength characters")

    /** No task with [id] exists. */
    class NotFound(val id: String) : TaskException("Task '$id' was not found")
}
