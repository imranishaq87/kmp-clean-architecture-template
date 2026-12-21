package com.example.app.data

import com.example.app.data.repository.InMemoryTaskRepository
import com.example.app.data.source.InMemoryTaskDataSource
import com.example.app.data.source.TaskDto
import com.example.app.domain.model.Task
import com.example.app.domain.model.TaskException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class InMemoryTaskRepositoryTest {

    private fun repository(seed: List<TaskDto> = emptyList()) =
        InMemoryTaskRepository(InMemoryTaskDataSource(seed))

    @Test
    fun startsEmptyWithoutSeed() = runTest {
        assertEquals(emptyList(), repository().observeTasks().first())
    }

    @Test
    fun addedTaskAppearsInObserveTasks() = runTest {
        val repo = repository()

        val task = repo.addTask("Write tests")

        assertEquals("Write tests", task.title)
        assertFalse(task.isCompleted)
        assertEquals(listOf(task), repo.observeTasks().first())
    }

    @Test
    fun observersReceiveSubsequentChanges() = runTest {
        val repo = repository()
        val emissions = mutableListOf<List<Task>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repo.observeTasks().collect { emissions += it }
        }

        val a = repo.addTask("a")
        repo.toggleTask(a.id)
        repo.deleteTask(a.id)

        assertEquals(
            listOf(
                emptyList(),
                listOf(a),
                listOf(a.copy(isCompleted = true)),
                emptyList(),
            ),
            emissions,
        )
    }

    @Test
    fun preservesInsertionOrderAndAssignsUniqueIds() = runTest {
        val repo = repository()

        val added = listOf("first", "second", "third").map { repo.addTask(it) }

        val tasks = repo.observeTasks().first()
        assertEquals(listOf("first", "second", "third"), tasks.map { it.title })
        assertEquals(added, tasks)
        assertEquals(3, tasks.map { it.id }.toSet().size)
    }

    @Test
    fun toggleFlipsCompletionAndBackAgain() = runTest {
        val repo = repository()
        val task = repo.addTask("flip")

        val once = repo.toggleTask(task.id)
        assertTrue(once.isCompleted)
        assertTrue(repo.observeTasks().first().single().isCompleted)

        val twice = repo.toggleTask(task.id)
        assertFalse(twice.isCompleted)
        assertEquals(task, repo.observeTasks().first().single())
    }

    @Test
    fun toggleOnlyAffectsTargetTask() = runTest {
        val repo = repository()
        val a = repo.addTask("a")
        val b = repo.addTask("b")

        repo.toggleTask(b.id)

        assertEquals(listOf(a, b.copy(isCompleted = true)), repo.observeTasks().first())
    }

    @Test
    fun deleteRemovesOnlyThatTask() = runTest {
        val repo = repository()
        val a = repo.addTask("a")
        val b = repo.addTask("b")
        val c = repo.addTask("c")

        repo.deleteTask(b.id)

        assertEquals(listOf(a, c), repo.observeTasks().first())
    }

    @Test
    fun toggleMissingTaskThrowsNotFound() = runTest {
        val repo = repository()
        repo.addTask("a")

        val error = assertFailsWith<TaskException.NotFound> { repo.toggleTask("nope") }
        assertEquals("nope", error.id)
    }

    @Test
    fun deleteMissingTaskThrowsNotFoundAndLeavesListUntouched() = runTest {
        val repo = repository()
        val a = repo.addTask("a")

        val error = assertFailsWith<TaskException.NotFound> { repo.deleteTask("nope") }
        assertEquals("nope", error.id)
        assertEquals(listOf(a), repo.observeTasks().first())
    }

    @Test
    fun deletingTwiceThrowsNotFoundTheSecondTime() = runTest {
        val repo = repository()
        val a = repo.addTask("a")
        repo.deleteTask(a.id)

        assertFailsWith<TaskException.NotFound> { repo.deleteTask(a.id) }
    }

    @Test
    fun seededDataIsExposedAndMappedToDomain() = runTest {
        val repo = repository(
            listOf(
                TaskDto(id = "task-1", title = "Seed one", completed = false),
                TaskDto(id = "task-2", title = "Seed two", completed = true),
            ),
        )

        assertEquals(
            listOf(Task("task-1", "Seed one", false), Task("task-2", "Seed two", true)),
            repo.observeTasks().first(),
        )
    }

    @Test
    fun newIdsDoNotCollideWithSeededIds() = runTest {
        val seed = listOf(
            TaskDto(id = "task-1", title = "a", completed = false),
            TaskDto(id = "task-7", title = "b", completed = false),
            TaskDto(id = "task-3", title = "c", completed = true),
        )
        val repo = repository(seed)

        val added = List(10) { repo.addTask("new $it") }

        val ids = repo.observeTasks().first().map { it.id }
        assertEquals(13, ids.size)
        assertEquals(13, ids.toSet().size, "ids must be unique, got $ids")
        assertTrue(added.none { new -> seed.any { it.id == new.id } })
        // Seeds keep their position, new tasks are appended after them.
        assertEquals(listOf("task-1", "task-7", "task-3"), ids.take(3))
    }

    @Test
    fun seededTasksCanBeToggledAndDeleted() = runTest {
        val repo = repository(listOf(TaskDto(id = "task-1", title = "seed", completed = false)))

        assertTrue(repo.toggleTask("task-1").isCompleted)
        repo.deleteTask("task-1")

        assertEquals(emptyList(), repo.observeTasks().first())
    }

    @Test
    fun defaultSeedTasksDecodeAndHaveUniqueIds() = runTest {
        val seed = InMemoryTaskDataSource.seedTasks()
        assertTrue(seed.isNotEmpty())
        assertEquals(seed.size, seed.map { it.id }.toSet().size)

        val repo = repository(seed)
        val added = repo.addTask("after seed")
        assertTrue(seed.none { it.id == added.id })
    }

    @Test
    fun concurrentAddsOnTestSchedulerAreAllKept() = runTest {
        val repo = repository()

        val added = List(100) { i -> async { repo.addTask("t$i") } }.awaitAll()

        val tasks = repo.observeTasks().first()
        assertEquals(100, tasks.size)
        assertEquals(100, tasks.map { it.id }.toSet().size)
        assertEquals(added.toSet(), tasks.toSet())
    }

    @Test
    fun concurrentAddsOnMultithreadedDispatcherAreAllKept() = runTest {
        val repo = repository(listOf(TaskDto(id = "task-1", title = "seed", completed = false)))

        val added = withContext(Dispatchers.Default) {
            List(100) { i -> async { repo.addTask("t$i") } }.awaitAll()
        }

        val tasks = repo.observeTasks().first()
        assertEquals(101, tasks.size)
        assertEquals(101, tasks.map { it.id }.toSet().size)
        assertEquals(100, added.map { it.id }.toSet().size)
        assertEquals((0 until 100).map { "t$it" }.toSet(), tasks.drop(1).map { it.title }.toSet())
    }

    @Test
    fun concurrentMixedWritesOnMultithreadedDispatcherStayConsistent() = runTest {
        val repo = repository()
        val initial = List(50) { repo.addTask("t$it") }

        withContext(Dispatchers.Default) {
            val toggles = initial.map { t -> async { repo.toggleTask(t.id) } }
            val deletes = initial.filterIndexed { i, _ -> i % 2 == 0 }.map { t -> async { repo.deleteTask(t.id) } }
            val adds = List(50) { i -> async { repo.addTask("n$i") } }
            (toggles + deletes + adds).awaitAll()
        }

        val tasks = repo.observeTasks().first()
        assertEquals(25 + 50, tasks.size)
        assertEquals(tasks.size, tasks.map { it.id }.toSet().size)
        val survivors = tasks.filter { it.title.startsWith("t") }
        assertEquals(25, survivors.size)
        assertTrue(survivors.all { it.isCompleted }, "every surviving original task was toggled exactly once")
        assertTrue(tasks.filter { it.title.startsWith("n") }.none { it.isCompleted })
    }
}
