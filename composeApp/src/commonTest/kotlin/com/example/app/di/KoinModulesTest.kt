package com.example.app.di

import com.example.app.data.repository.InMemoryTaskRepository
import com.example.app.domain.repository.TaskRepository
import com.example.app.domain.usecase.AddTaskUseCase
import com.example.app.domain.usecase.DeleteTaskUseCase
import com.example.app.domain.usecase.ObserveTasksUseCase
import com.example.app.domain.usecase.ToggleTaskCompletionUseCase
import com.example.app.presentation.feature.tasks.TasksState
import com.example.app.presentation.feature.tasks.TasksViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.koin.core.context.stopKoin
import org.koin.test.KoinTest
import org.koin.test.get
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class KoinModulesTest : KoinTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        initKoin()
    }

    @AfterTest
    fun tearDown() {
        stopKoin()
        Dispatchers.resetMain()
    }

    @Test
    fun resolvesRepositoryAsSingleton() {
        val first = get<TaskRepository>()
        val second = get<TaskRepository>()

        assertIs<InMemoryTaskRepository>(first)
        assertSame(first, second)
    }

    @Test
    fun resolvesAllUseCases() {
        get<ObserveTasksUseCase>()
        get<AddTaskUseCase>()
        get<ToggleTaskCompletionUseCase>()
        get<DeleteTaskUseCase>()
        assertNotSame(get<AddTaskUseCase>(), get<AddTaskUseCase>(), "use cases are factories")
    }

    @Test
    fun resolvesViewModelInInitialState() {
        val vm = get<TasksViewModel>()
        assertEquals(TasksState(isLoading = true), vm.state.value, "the ViewModel starts loading when created")
    }

    @Test
    fun repositoryIsSeededAndSharedAcrossUseCases() = runTest {
        val seeded = get<ObserveTasksUseCase>()().first()
        assertTrue(seeded.isNotEmpty(), "the app graph seeds sample tasks")

        val added = get<AddTaskUseCase>()("from koin").getOrThrow()

        val after = get<TaskRepository>().observeTasks().first()
        assertEquals(seeded + added, after)
    }
}
