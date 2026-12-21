package com.example.app.presentation.feature.tasks

import com.example.app.domain.model.Task

/**
 * Immutable UI state for the tasks screen.
 *
 * [tasks] mirrors the repository stream exactly; it is never mutated locally.
 */
data class TasksState(
    val tasks: List<Task> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    /** Number of completed tasks, used for the "x of y done" subtitle. */
    val completedCount: Int get() = tasks.count { it.isCompleted }

    /** True when there is nothing to show and nothing in flight. */
    val isEmpty: Boolean get() = tasks.isEmpty() && !isLoading && error == null
}

/** Everything the user can ask the tasks screen to do. Sent through [TasksViewModel.onIntent]. */
sealed interface TasksIntent {
    /** Reload tasks, e.g. to retry after an error. The ViewModel already loads once when it is created. */
    data object Load : TasksIntent
    data class Add(val title: String) : TasksIntent
    data class Toggle(val id: String) : TasksIntent
    data class Delete(val id: String) : TasksIntent
}

/** One-shot events that must not be replayed on recomposition or configuration change. */
sealed interface TasksEffect {
    data class ShowMessage(val message: String) : TasksEffect
}
