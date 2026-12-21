package com.example.app.presentation.feature.tasks

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.koin.mp.KoinPlatform

/**
 * Thin Swift-friendly adapter around the shared [TasksViewModel], so a native SwiftUI
 * screen can be driven by exactly the same MVI state machine as the Compose screen.
 *
 * It contains no business logic: it only
 *  - resolves the ViewModel from Koin and keeps it in its own [ViewModelStore],
 *  - turns `StateFlow` / `Flow` into plain callbacks (delivered on the main thread,
 *    because [MainScope] uses `Dispatchers.Main`, i.e. the iOS main queue),
 *  - maps Swift method calls to [TasksIntent]s.
 *
 * It lives in the feature's package, next to the ViewModel it adapts. Swift sees it by its simple
 * name, `TasksViewModelBridge`. A new feature that needs a native SwiftUI screen gets its own
 * bridge built the same way (one callback per flow, one method per intent).
 *
 * Lifecycle: call [close] when the Swift owner goes away (the SwiftUI app does this in the
 * `deinit` of `BridgeOwner`, in `TasksObservable.swift`). That cancels the collectors and clears the [ViewModelStore],
 * which calls `ViewModel.onCleared()` and cancels its `viewModelScope`.
 */
class TasksViewModelBridge {

    private val viewModelStore = ViewModelStore()

    private val viewModel: TasksViewModel = ViewModelProvider.create(
        store = viewModelStore,
        factory = viewModelFactory {
            initializer { KoinPlatform.getKoin().get<TasksViewModel>() }
        },
    )[TasksViewModel::class]

    private val scope = MainScope()

    /** Invokes [onChange] with the current state immediately and on every change. */
    fun observeState(onChange: (TasksState) -> Unit) {
        viewModel.state.onEach(onChange).launchIn(scope)
    }

    /** Invokes [onEffect] with the message of each one-off [TasksEffect.ShowMessage]. */
    fun observeEffects(onEffect: (String) -> Unit) {
        viewModel.effects
            .onEach { effect ->
                when (effect) {
                    is TasksEffect.ShowMessage -> onEffect(effect.message)
                }
            }
            .launchIn(scope)
    }

    /** Reloads tasks, e.g. to retry after an error. Initial loading happens automatically. */
    fun load() = viewModel.onIntent(TasksIntent.Load)

    fun add(title: String) = viewModel.onIntent(TasksIntent.Add(title))

    fun toggle(id: String) = viewModel.onIntent(TasksIntent.Toggle(id))

    fun delete(id: String) = viewModel.onIntent(TasksIntent.Delete(id))

    /** Stops observation and clears the ViewModel. The bridge must not be used afterwards. */
    fun close() {
        scope.cancel()
        viewModelStore.clear()
    }
}
