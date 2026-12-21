package com.example.app.presentation

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.app.data.repository.InMemoryTaskRepository
import com.example.app.data.source.InMemoryTaskDataSource
import com.example.app.data.source.TaskDto
import com.example.app.domain.usecase.AddTaskUseCase
import com.example.app.domain.usecase.DeleteTaskUseCase
import com.example.app.domain.usecase.ObserveTasksUseCase
import com.example.app.domain.usecase.ToggleTaskCompletionUseCase
import com.example.app.presentation.common.collectWhileStarted
import com.example.app.presentation.feature.tasks.TaskMessages
import com.example.app.presentation.feature.tasks.TasksEffect
import com.example.app.presentation.feature.tasks.TasksIntent
import com.example.app.presentation.feature.tasks.TasksViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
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
import kotlin.test.assertTrue

/** Effect collection must follow the screen lifecycle without losing or duplicating effects. */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectWhileStartedTest {

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private val owner = TestLifecycleOwner()
    private val effects = Channel<String>(Channel.BUFFERED)
    private val received = mutableListOf<String>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        owner.registry.currentState = Lifecycle.State.CREATED
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.startCollecting() = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        effects.receiveAsFlow().collectWhileStarted(owner.lifecycle) { received += it }
    }

    private fun moveTo(state: Lifecycle.State) {
        owner.registry.currentState = state
    }

    @Test
    fun effectsAreNotConsumedBeforeTheScreenIsStarted() = runTest {
        startCollecting()
        effects.send("early")
        advanceUntilIdle()
        assertTrue(received.isEmpty(), "nothing may be collected while only CREATED")

        moveTo(Lifecycle.State.STARTED)
        advanceUntilIdle()
        assertEquals(listOf("early"), received, "queued effects arrive once the screen is visible")
    }

    @Test
    fun effectsSentWhileStoppedWaitAndArriveOnceAfterRestart() = runTest {
        startCollecting()
        moveTo(Lifecycle.State.RESUMED)
        effects.send("visible")
        advanceUntilIdle()

        moveTo(Lifecycle.State.CREATED) // app backgrounded: ON_STOP
        effects.send("while stopped 1")
        effects.send("while stopped 2")
        advanceUntilIdle()
        assertEquals(listOf("visible"), received, "effects must not be consumed while stopped")

        moveTo(Lifecycle.State.RESUMED)
        advanceUntilIdle()
        assertEquals(listOf("visible", "while stopped 1", "while stopped 2"), received)
    }

    @Test
    fun repeatedLifecycleTransitionsNeverDuplicateEffects() = runTest {
        startCollecting()
        repeat(5) { cycle ->
            moveTo(Lifecycle.State.STARTED)
            effects.send("effect $cycle")
            advanceUntilIdle()
            moveTo(Lifecycle.State.CREATED)
            advanceUntilIdle()
        }
        moveTo(Lifecycle.State.STARTED)
        advanceUntilIdle()

        assertEquals((0 until 5).map { "effect $it" }, received)
    }

    @Test
    fun collectionEndsWhenTheLifecycleIsDestroyed() = runTest {
        val job = startCollecting()
        moveTo(Lifecycle.State.STARTED)
        advanceUntilIdle()

        moveTo(Lifecycle.State.DESTROYED)
        advanceUntilIdle()

        assertTrue(job.isCompleted, "collection must stop for good once the screen is destroyed")
    }

    @Test
    fun viewModelEffectEmittedWhileStoppedIsShownOnceAfterRestart() = runTest {
        val repository = InMemoryTaskRepository(InMemoryTaskDataSource(listOf(TaskDto("task-1", "one", false))))
        val vm = TasksViewModel(
            ObserveTasksUseCase(repository),
            AddTaskUseCase(repository),
            ToggleTaskCompletionUseCase(repository),
            DeleteTaskUseCase(repository),
        )
        val shown = mutableListOf<TasksEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effects.collectWhileStarted(owner.lifecycle) { shown += it }
        }
        moveTo(Lifecycle.State.STARTED)
        advanceUntilIdle()

        moveTo(Lifecycle.State.CREATED)
        vm.onIntent(TasksIntent.Delete("task-1"))
        advanceUntilIdle()
        assertTrue(shown.isEmpty(), "the delete confirmation must wait while the screen is stopped")

        moveTo(Lifecycle.State.STARTED)
        advanceUntilIdle()
        moveTo(Lifecycle.State.CREATED)
        moveTo(Lifecycle.State.STARTED)
        advanceUntilIdle()

        assertEquals(listOf<TasksEffect>(TasksEffect.ShowMessage(TaskMessages.TASK_DELETED)), shown)
    }
}
