package com.example.app.presentation

import com.example.app.data.repository.InMemoryTaskRepository
import com.example.app.data.source.InMemoryTaskDataSource
import com.example.app.domain.model.Task
import com.example.app.domain.usecase.AddTaskUseCase
import com.example.app.domain.usecase.DeleteTaskUseCase
import com.example.app.domain.usecase.ObserveTasksUseCase
import com.example.app.domain.usecase.ToggleTaskCompletionUseCase
import com.example.app.presentation.feature.tasks.PendingAdd
import com.example.app.presentation.feature.tasks.TaskMessages
import com.example.app.presentation.feature.tasks.TasksEffect
import com.example.app.presentation.feature.tasks.TasksIntent
import com.example.app.presentation.feature.tasks.TasksViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PendingAddTest {

    private val existing = listOf(Task("1", "Buy milk", false))

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // --- Pure rules -------------------------------------------------------------------------

    @Test
    fun notAddedWhileTheListIsUnchanged() {
        val pending = PendingAdd("Walk the dog", existing)

        assertFalse(pending.isAddedIn(existing))
    }

    @Test
    fun addedWhenANewTaskWithTheTrimmedTitleAppears() {
        val pending = PendingAdd("  Walk the dog  ", existing)

        assertTrue(pending.isAddedIn(existing + Task("2", "Walk the dog", false)))
    }

    @Test
    fun anExistingTaskWithTheSameTitleDoesNotCount() {
        val pending = PendingAdd("Buy milk", existing)

        assertFalse(pending.isAddedIn(existing), "a duplicate title must not look like success")
        assertTrue(pending.isAddedIn(existing + Task("2", "Buy milk", false)))
    }

    @Test
    fun aDifferentNewTaskDoesNotCount() {
        val pending = PendingAdd("Walk the dog", existing)

        assertFalse(pending.isAddedIn(existing + Task("2", "Something else", false)))
    }

    @Test
    fun textIsClearedOnlyIfTheUserHasNotTypedSince() {
        val pending = PendingAdd("Walk the dog", existing)

        assertEquals("", pending.textAfterAdded("Walk the dog"))
        assertEquals("Next task", pending.textAfterAdded("Next task"))
    }

    // --- With the real ViewModel ------------------------------------------------------------

    private fun viewModel(): TasksViewModel {
        val repository = InMemoryTaskRepository(InMemoryTaskDataSource(emptyList()))
        return TasksViewModel(
            observeTasks = ObserveTasksUseCase(repository),
            addTask = AddTaskUseCase(repository),
            toggleTaskCompletion = ToggleTaskCompletionUseCase(repository),
            deleteTask = DeleteTaskUseCase(repository),
        )
    }

    @Test
    fun failedAddNeverResolvesSoTheTextIsKept() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        val tooLong = "y".repeat(AddTaskUseCase.MAX_TITLE_LENGTH + 1)

        val pending = PendingAdd(tooLong, vm.state.value.tasks)
        vm.onIntent(TasksIntent.Add(tooLong))
        advanceUntilIdle()

        assertFalse(pending.isAddedIn(vm.state.value.tasks), "the field must keep the text")
        assertEquals(
            TasksEffect.ShowMessage(TaskMessages.titleTooLong(AddTaskUseCase.MAX_TITLE_LENGTH)),
            vm.effects.first(),
        )
    }

    @Test
    fun successfulAddResolvesSoTheTextIsCleared() = runTest {
        val vm = viewModel()
        advanceUntilIdle()

        val pending = PendingAdd(" Walk the dog ", vm.state.value.tasks)
        vm.onIntent(TasksIntent.Add(" Walk the dog "))
        advanceUntilIdle()

        assertTrue(pending.isAddedIn(vm.state.value.tasks))
        assertEquals("", pending.textAfterAdded(" Walk the dog "))
    }
}
