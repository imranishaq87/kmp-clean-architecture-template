package com.example.app.presentation.feature.tasks

import com.example.app.domain.model.TaskException

/**
 * User-facing text for the tasks feature, and the mapping from errors to that text.
 *
 * The domain layer reports failures as [TaskException]s; their messages are diagnostics for
 * logs and are never shown to users. This object decides what the user sees instead.
 * Unknown errors always map to a safe fallback, so raw technical messages never reach the UI.
 *
 * The strings are plain constants for now. When the app adds localization, replace them with
 * string resources here; callers do not need to change.
 */
internal object TaskMessages {
    const val TASK_DELETED = "Task deleted"
    const val BLANK_TITLE = "Please enter a task title."
    const val TASK_NOT_FOUND = "That task no longer exists."
    const val GENERIC_ERROR = "Something went wrong. Please try again."
    const val LOAD_ERROR = "Couldn't load tasks. Please try again."

    fun titleTooLong(maxLength: Int): String = "Task titles can be at most $maxLength characters."

    /**
     * Returns the message to show for [error]. Known domain errors get a specific message;
     * anything else gets [fallback].
     */
    fun forError(error: Throwable, fallback: String = GENERIC_ERROR): String = when (error) {
        // No `else` branch: adding a new TaskException subtype fails compilation until it is mapped here.
        is TaskException -> when (error) {
            is TaskException.BlankTitle -> BLANK_TITLE
            is TaskException.TitleTooLong -> titleTooLong(error.maxLength)
            is TaskException.NotFound -> TASK_NOT_FOUND
        }
        else -> fallback
    }
}
