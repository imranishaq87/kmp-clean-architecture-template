package com.example.app.presentation

import androidx.lifecycle.viewModelScope
import com.example.app.data.repository.InMemoryTaskRepository
import com.example.app.data.source.InMemoryTaskDataSource
import com.example.app.data.source.TaskDto
import com.example.app.domain.model.Task
import com.example.app.domain.repository.TaskRepository
import com.example.app.domain.usecase.AddTaskUseCase
import com.example.app.domain.usecase.DeleteTaskUseCase
import com.example.app.domain.usecase.ObserveTasksUseCase
import com.example.app.domain.usecase.ToggleTaskCompletionUseCase
import com.example.app.presentation.feature.tasks.TaskMessages
import com.example.app.presentation.feature.tasks.TasksEffect
import com.example.app.presentation.feature.tasks.TasksIntent
import com.example.app.presentation.feature.tasks.TasksState
import com.example.app.presentation.feature.tasks.TasksViewModel
import com.example.app.testing.FakeTaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModelTest {

    private val mainDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun realRepository(seed: List<TaskDto> = emptyList()): TaskRepository =
        InMemoryTaskRepository(InMemoryTaskDataSource(seed))

    private fun viewModel(repository: TaskRepository) = TasksViewModel(
        observeTasks = ObserveTasksUseCase(repository),
        addTask = AddTaskUseCase(repository),
        toggleTaskCompletion = ToggleTaskCompletionUseCase(repository),
        deleteTask = DeleteTaskUseCase(repository),
    )

    private fun TestScope.collectEffects(vm: TasksViewModel): List<TasksEffect> {
        val effects = mutableListOf<TasksEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.toList(effects) }
        return effects
    }

    private fun TestScope.collectStates(vm: TasksViewModel): List<TasksState> {
        val states = mutableListOf<TasksState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.toList(states) }
        return states
    }

    @Test
    fun startsInLoadingStateSoNoEmptyListIsShownFirst() = runTest {
        val vm = viewModel(FakeTaskRepository(listOf(Task("1", "x", false))))

        assertEquals(TasksState(isLoading = true), vm.state.value)
        assertFalse(vm.state.value.isEmpty, "the first state must not be the empty state")
    }

    @Test
    fun initialLoadHappensOnceWithoutAnyIntent() = runTest {
        val fake = FakeTaskRepository(listOf(Task("1", "x", false)))
        val vm = viewModel(fake)

        advanceUntilIdle()

        assertEquals(1, fake.observeCalls, "the ViewModel loads exactly once when created")
        assertEquals(1, fake.tasks.subscriptionCount.value)
        assertEquals(TasksState(tasks = listOf(Task("1", "x", false))), vm.state.value)
    }

    @Test
    fun initialLoadShowsLoadingThenTasksFromRepository() = runTest {
        val seed = listOf(
            TaskDto("task-1", "one", completed = false),
            TaskDto("task-2", "two", completed = true),
        )
        val vm = viewModel(realRepository(seed))
        val states = collectStates(vm)

        advanceUntilIdle()

        val expectedTasks = listOf(Task("task-1", "one", false), Task("task-2", "two", true))
        assertEquals(
            listOf(
                TasksState(isLoading = true),
                TasksState(tasks = expectedTasks, isLoading = false),
            ),
            states,
        )
        assertEquals(1, vm.state.value.completedCount)
    }

    @Test
    fun reSubscribingToStateDoesNotLoadAgain() = runTest {
        val fake = FakeTaskRepository(listOf(Task("1", "x", false)))
        val vm = viewModel(fake)
        advanceUntilIdle()

        // Simulates the screen being recreated: each "screen" subscribes to state, then goes away.
        repeat(3) {
            val screen = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
            advanceUntilIdle()
            screen.cancel()
        }
        advanceUntilIdle()

        assertEquals(1, fake.observeCalls, "recreating the screen must not trigger another load")
        assertEquals(1, fake.tasks.subscriptionCount.value)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun explicitLoadStillReloadsWithASingleCollector() = runTest {
        val fake = FakeTaskRepository()
        val vm = viewModel(fake)
        advanceUntilIdle()

        vm.onIntent(TasksIntent.Load)
        assertTrue(vm.state.value.isLoading, "isLoading is set synchronously when Load is handled")
        advanceUntilIdle()

        assertEquals(2, fake.observeCalls)
        assertEquals(1, fake.tasks.subscriptionCount.value, "the previous observation is cancelled")
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun initialLoadFailureShowsErrorWithoutAnyIntent() = runTest {
        val fake = FakeTaskRepository()
        fake.observeError = IllegalStateException("db offline")
        val vm = viewModel(fake)

        advanceUntilIdle()

        assertEquals(TasksState(isLoading = false, error = TaskMessages.LOAD_ERROR), vm.state.value)
        assertEquals(1, fake.observeCalls)
    }

    @Test
    fun addIntentUpdatesStateThroughRepository() = runTest {
        val repo = realRepository()
        val vm = viewModel(repo)
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        val effects = collectEffects(vm)

        vm.onIntent(TasksIntent.Add("  Buy milk  "))
        advanceUntilIdle()

        val tasks = vm.state.value.tasks
        assertEquals(listOf("Buy milk"), tasks.map { it.title })
        assertFalse(tasks.single().isCompleted)
        assertTrue(effects.isEmpty(), "successful add emits no effect, got $effects")
    }

    @Test
    fun toggleIntentUpdatesStateThroughRepository() = runTest {
        val vm = viewModel(realRepository(listOf(TaskDto("task-1", "one", completed = false))))
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()

        vm.onIntent(TasksIntent.Toggle("task-1"))
        advanceUntilIdle()
        assertTrue(vm.state.value.tasks.single().isCompleted)

        vm.onIntent(TasksIntent.Toggle("task-1"))
        advanceUntilIdle()
        assertFalse(vm.state.value.tasks.single().isCompleted)
    }

    @Test
    fun deleteIntentRemovesTaskAndConfirms() = runTest {
        val vm = viewModel(
            realRepository(listOf(TaskDto("task-1", "one", false), TaskDto("task-2", "two", false))),
        )
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        val effects = collectEffects(vm)

        vm.onIntent(TasksIntent.Delete("task-1"))
        advanceUntilIdle()

        assertEquals(listOf("task-2"), vm.state.value.tasks.map { it.id })
        assertEquals(listOf<TasksEffect>(TasksEffect.ShowMessage(TaskMessages.TASK_DELETED)), effects)
    }

    @Test
    fun blankAddEmitsShowMessageAndLeavesListUnchanged() = runTest {
        val vm = viewModel(realRepository(listOf(TaskDto("task-1", "one", false))))
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        val before = vm.state.value
        val effects = collectEffects(vm)

        vm.onIntent(TasksIntent.Add("   "))
        advanceUntilIdle()

        assertEquals(before, vm.state.value)
        val effect = assertIs<TasksEffect.ShowMessage>(effects.single())
        assertEquals(TaskMessages.BLANK_TITLE, effect.message)
    }

    @Test
    fun tooLongAddEmitsShowMessageAndLeavesListUnchanged() = runTest {
        val vm = viewModel(realRepository())
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        val effects = collectEffects(vm)

        vm.onIntent(TasksIntent.Add("x".repeat(201)))
        advanceUntilIdle()

        assertTrue(vm.state.value.tasks.isEmpty())
        val effect = assertIs<TasksEffect.ShowMessage>(effects.single())
        assertEquals(TaskMessages.titleTooLong(AddTaskUseCase.MAX_TITLE_LENGTH), effect.message)
    }

    @Test
    fun toggleOrDeleteOfMissingTaskEmitsShowMessage() = runTest {
        val vm = viewModel(realRepository(listOf(TaskDto("task-1", "one", false))))
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        val before = vm.state.value
        val effects = collectEffects(vm)

        vm.onIntent(TasksIntent.Toggle("missing"))
        vm.onIntent(TasksIntent.Delete("missing"))
        advanceUntilIdle()

        assertEquals(before, vm.state.value)
        assertEquals(
            listOf<TasksEffect>(
                TasksEffect.ShowMessage(TaskMessages.TASK_NOT_FOUND),
                TasksEffect.ShowMessage(TaskMessages.TASK_NOT_FOUND),
            ),
            effects,
        )
    }

    @Test
    fun repositoryFailureOnMutationEmitsShowMessage() = runTest {
        val fake = FakeTaskRepository()
        fake.mutationError = IllegalStateException("storage unavailable")
        val vm = viewModel(fake)
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        val effects = collectEffects(vm)

        vm.onIntent(TasksIntent.Add("valid"))
        advanceUntilIdle()

        // The raw technical message must not reach the user.
        assertEquals(listOf<TasksEffect>(TasksEffect.ShowMessage(TaskMessages.GENERIC_ERROR)), effects)
        assertTrue(vm.state.value.tasks.isEmpty())
    }

    @Test
    fun failingFlowSetsErrorAndClearsLoading() = runTest {
        val fake = FakeTaskRepository()
        fake.observeError = IllegalStateException("db offline")
        val vm = viewModel(fake)

        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(TaskMessages.LOAD_ERROR, state.error, "the raw technical message must not reach the user")
        assertFalse(state.isLoading)
        assertTrue(state.tasks.isEmpty())
        assertFalse(state.isEmpty, "an error state must not be shown as the empty state")
    }

    @Test
    fun failingFlowWithoutMessageUsesGenericError() = runTest {
        val fake = FakeTaskRepository()
        fake.observeError = RuntimeException()
        val vm = viewModel(fake)

        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()

        assertNotNull(vm.state.value.error)
        assertEquals(TaskMessages.LOAD_ERROR, vm.state.value.error)
    }

    @Test
    fun retryAfterErrorRecovers() = runTest {
        val fake = FakeTaskRepository(listOf(Task("1", "one", false)))
        fake.observeError = IllegalStateException("db offline")
        val vm = viewModel(fake)
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        assertEquals(TaskMessages.LOAD_ERROR, vm.state.value.error)

        fake.observeError = null
        vm.onIntent(TasksIntent.Load)
        assertTrue(vm.state.value.isLoading)
        assertNull(vm.state.value.error, "retry clears the previous error immediately")
        advanceUntilIdle()

        assertEquals(TasksState(tasks = listOf(Task("1", "one", false))), vm.state.value)
    }

    @Test
    fun repeatedLoadKeepsASingleCollector() = runTest {
        val fake = FakeTaskRepository()
        val vm = viewModel(fake)

        repeat(3) { vm.onIntent(TasksIntent.Load) }
        advanceUntilIdle()

        assertEquals(1, fake.tasks.subscriptionCount.value, "previous observations must be cancelled")

        val states = collectStates(vm)
        vm.onIntent(TasksIntent.Add("once"))
        advanceUntilIdle()

        assertEquals(listOf("once"), vm.state.value.tasks.map { it.title })
        // Initial replay + exactly one update; duplicate collectors would not change the
        // StateFlow-conflated value, so we also assert the subscription count above.
        assertEquals(2, states.size, "states: $states")
    }

    @Test
    fun manyAddIntentsDispatchedBackToBackEndConsistent() = runTest {
        val vm = viewModel(realRepository())
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        val effects = collectEffects(vm)

        repeat(50) { vm.onIntent(TasksIntent.Add("task $it")) }
        advanceUntilIdle()

        val tasks = vm.state.value.tasks
        assertEquals(50, tasks.size)
        assertEquals(50, tasks.map { it.id }.toSet().size)
        assertEquals((0 until 50).map { "task $it" }, tasks.map { it.title })
        assertFalse(vm.state.value.isLoading)
        assertNull(vm.state.value.error)
        assertTrue(effects.isEmpty())
    }

    @Test
    fun interleavedIntentsEndInStateMatchingRepository() = runTest {
        val repo = realRepository()
        val vm = viewModel(repo)
        vm.onIntent(TasksIntent.Load)
        advanceUntilIdle()
        repeat(10) { vm.onIntent(TasksIntent.Add("t$it")) }
        advanceUntilIdle()
        val ids = vm.state.value.tasks.map { it.id }

        ids.forEachIndexed { i, id ->
            vm.onIntent(TasksIntent.Toggle(id))
            if (i % 3 == 0) vm.onIntent(TasksIntent.Delete(id))
            vm.onIntent(TasksIntent.Add("extra$i"))
        }
        advanceUntilIdle()

        val repoTasks = repo.observeTasks().first()
        assertEquals(repoTasks, vm.state.value.tasks)
        assertEquals(10 - 4 + 10, repoTasks.size)
        assertTrue(repoTasks.filter { it.title.startsWith("t") }.all { it.isCompleted })
    }

    // --- Effect buffering (L3) ---------------------------------------------------------------

    /** Coroutines still running in the ViewModel: the task observer plus any stuck producer. */
    private fun TasksViewModel.activeJobs(): Int =
        viewModelScope.coroutineContext[Job]!!.children.count { it.isActive }

    @Test
    fun effectsSentWithoutCollectorAreDeliveredInOrderOnceCollected() = runTest {
        val vm = viewModel(FakeTaskRepository(listOf(Task("1", "one", false))))
        advanceUntilIdle()

        // No collector yet, as when the Android screen is stopped.
        vm.onIntent(TasksIntent.Delete("1"))
        advanceUntilIdle()
        vm.onIntent(TasksIntent.Add(" "))
        advanceUntilIdle()

        val effects = vm.effects.take(2).toList()
        assertEquals(
            listOf<TasksEffect>(
                TasksEffect.ShowMessage(TaskMessages.TASK_DELETED),
                TasksEffect.ShowMessage(TaskMessages.BLANK_TITLE),
            ),
            effects,
        )
    }

    @Test
    fun fullBufferDropsOldestEffectsAndKeepsTheNewest() = runTest {
        val capacity = TasksViewModel.EFFECT_BUFFER_CAPACITY
        val vm = viewModel(FakeTaskRepository(listOf(Task("1", "one", false))))
        advanceUntilIdle()

        // capacity + 1 effects with nobody collecting: oldest first, newest last.
        vm.onIntent(TasksIntent.Toggle("missing"))
        advanceUntilIdle()
        repeat(capacity - 1) {
            vm.onIntent(TasksIntent.Add(""))
            advanceUntilIdle()
        }
        vm.onIntent(TasksIntent.Delete("1"))
        advanceUntilIdle()

        val effects = collectEffects(vm)
        advanceUntilIdle()

        assertEquals(capacity, effects.size, "exactly one effect (the oldest) is dropped")
        assertEquals(TasksEffect.ShowMessage(TaskMessages.BLANK_TITLE), effects.first())
        assertEquals(TasksEffect.ShowMessage(TaskMessages.TASK_DELETED), effects.last())
        assertFalse(TasksEffect.ShowMessage(TaskMessages.TASK_NOT_FOUND) in effects)
    }

    @Test
    fun producersNeverSuspendWhenTheBufferIsFull() = runTest {
        val capacity = TasksViewModel.EFFECT_BUFFER_CAPACITY
        val vm = viewModel(FakeTaskRepository())
        advanceUntilIdle()
        assertEquals(1, vm.activeJobs(), "only the task observer runs")

        repeat(capacity * 2) { vm.onIntent(TasksIntent.Add("")) }
        advanceUntilIdle()

        assertEquals(1, vm.activeJobs(), "no producer may stay suspended on a full buffer")

        // The ViewModel keeps working normally afterwards.
        vm.onIntent(TasksIntent.Add("still works"))
        advanceUntilIdle()
        assertEquals(listOf("still works"), vm.state.value.tasks.map { it.title })
    }

    @Test
    fun activeCollectorReceivesEveryEffectEvenBeyondBufferCapacity() = runTest {
        val count = TasksViewModel.EFFECT_BUFFER_CAPACITY * 2
        val vm = viewModel(FakeTaskRepository())
        advanceUntilIdle()
        val effects = collectEffects(vm)

        repeat(count) { vm.onIntent(TasksIntent.Add("")) }
        advanceUntilIdle()

        assertEquals(count, effects.size, "nothing is dropped while the UI keeps up")
        assertTrue(effects.all { it == TasksEffect.ShowMessage(TaskMessages.BLANK_TITLE) })
    }
}
