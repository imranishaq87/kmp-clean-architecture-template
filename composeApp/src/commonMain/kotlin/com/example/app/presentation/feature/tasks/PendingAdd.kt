package com.example.app.presentation.feature.tasks

import com.example.app.domain.model.Task

/**
 * An add the user has submitted but that has not shown up in [TasksState.tasks] yet.
 *
 * The ViewModel reports a failed add as a message but emits nothing on success, so the input row
 * uses this to tell the two apart: it clears its text only once the new task appears, and keeps
 * the text after a failure so the user can correct it.
 */
internal class PendingAdd(
    /** Exactly what was in the field when the user submitted. */
    val submittedText: String,
    existingTasks: List<Task>,
) {
    /** The use case stores the trimmed title, so that is what the new task will carry. */
    private val expectedTitle = submittedText.trim()
    private val knownIds = existingTasks.mapTo(HashSet()) { it.id }

    /** True when [tasks] contains a task that was not there before and has the submitted title. */
    fun isAddedIn(tasks: List<Task>): Boolean =
        tasks.any { it.id !in knownIds && it.title == expectedTitle }

    /**
     * The text the field should show once the add has landed: empty, unless the user has typed
     * something else since submitting, in which case their new text is kept.
     */
    fun textAfterAdded(currentText: String): String =
        if (currentText == submittedText) "" else currentText
}
