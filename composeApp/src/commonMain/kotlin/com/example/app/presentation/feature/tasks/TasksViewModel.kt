package com.example.app.presentation.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app.domain.usecase.AddTaskUseCase
import com.example.app.domain.usecase.DeleteTaskUseCase
import com.example.app.domain.usecase.ObserveTasksUseCase
import com.example.app.domain.usecase.ToggleTaskCompletionUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * MVI ViewModel for the tasks screen.
 *
 * - **Input:** a single entry point, [onIntent].
 * - **Output:** [state] (persistent UI state) and [effects] (one-shot events).
 *
 * **Single source of truth.** The task list in [state] is driven *only* by the repository
 * flow returned from [ObserveTasksUseCase]. Add/Toggle/Delete never mutate the list locally;
 * they call the use case and the repository re-emits. Because the repository serializes writes,
 * concurrent intents cannot leave the UI in an inconsistent state.
 *
 * **Effects policy.** [TasksEffect.ShowMessage] is sent for every failed mutation and as a
 * confirmation after a successful delete. Successful adds and toggles are self-evident in the
 * list and emit nothing. All user-facing text comes from [TaskMessages]; exception messages are
 * never shown.
 *
 * **Effect delivery.** Effects go through a [Channel], so each one is delivered once to the single
 * collector and is kept while nobody collects (for example while the Android screen is stopped).
 * The buffer holds [EFFECT_BUFFER_CAPACITY] effects; when it is full the *oldest* is dropped,
 * because the newest message describes the user's latest action. Sending therefore never suspends,
 * so a slow or absent UI can never leave intent coroutines stuck.
 *
 * **Loading.** The ViewModel starts observing tasks once, when it is created, and starts in the
 * loading state so the UI never shows an empty list before the first result. Recreating or
 * re-subscribing to the screen does not load again, because the ViewModel outlives it.
 * [TasksIntent.Load] reloads on demand (for example, Retry after an error); it cancels the previous
 * observation, so there is never more than one collector.
 */
class TasksViewModel(
    private val observeTasks: ObserveTasksUseCase,
    private val addTask: AddTaskUseCase,
    private val toggleTaskCompletion: ToggleTaskCompletionUseCase,
    private val deleteTask: DeleteTaskUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(TasksState(isLoading = true))
    val state: StateFlow<TasksState> = _state.asStateFlow()

    private val _effects = Channel<TasksEffect>(
        capacity = EFFECT_BUFFER_CAPACITY,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val effects: Flow<TasksEffect> = _effects.receiveAsFlow()

    private var observeJob: Job? = null

    init {
        load()
    }

    fun onIntent(intent: TasksIntent) {
        when (intent) {
            TasksIntent.Load -> load()
            is TasksIntent.Add -> add(intent.title)
            is TasksIntent.Toggle -> toggle(intent.id)
            is TasksIntent.Delete -> delete(intent.id)
        }
    }

    private fun load() {
        observeJob?.cancel()
        _state.update { it.copy(isLoading = true, error = null) }
        observeJob = viewModelScope.launch {
            observeTasks()
                .catch { e ->
                    val message = TaskMessages.forError(e, fallback = TaskMessages.LOAD_ERROR)
                    _state.update { it.copy(isLoading = false, error = message) }
                }
                .collect { tasks ->
                    _state.update { it.copy(tasks = tasks, isLoading = false, error = null) }
                }
        }
    }

    private fun add(title: String) {
        viewModelScope.launch {
            addTask(title).onFailure { showError(it) }
        }
    }

    private fun toggle(id: String) {
        viewModelScope.launch {
            toggleTaskCompletion(id).onFailure { showError(it) }
        }
    }

    private fun delete(id: String) {
        viewModelScope.launch {
            deleteTask(id)
                .onSuccess { sendEffect(TasksEffect.ShowMessage(TaskMessages.TASK_DELETED)) }
                .onFailure { showError(it) }
        }
    }

    private fun showError(error: Throwable) {
        sendEffect(TasksEffect.ShowMessage(TaskMessages.forError(error)))
    }

    /**
     * Never suspends: with [BufferOverflow.DROP_OLDEST] a full buffer drops its oldest effect
     * instead. `trySend` can then only fail if the channel is closed, which this ViewModel never
     * does, so the result needs no handling.
     */
    private fun sendEffect(effect: TasksEffect) {
        _effects.trySend(effect)
    }

    internal companion object {
        /** Effects kept while nobody collects; the same size as the previous `Channel.BUFFERED`. */
        const val EFFECT_BUFFER_CAPACITY = 64
    }
}
