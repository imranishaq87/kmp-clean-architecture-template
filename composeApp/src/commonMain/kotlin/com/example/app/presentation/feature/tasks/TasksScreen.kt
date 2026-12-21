package com.example.app.presentation.feature.tasks

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app.domain.model.Task
import com.example.app.presentation.common.collectWhileStarted
import com.example.app.presentation.feature.tasks.components.EmptyState
import com.example.app.presentation.feature.tasks.components.ErrorState
import com.example.app.presentation.feature.tasks.components.LoadingState
import com.example.app.presentation.feature.tasks.components.TaskItem
import kotlinx.coroutines.flow.filter
import org.koin.compose.viewmodel.koinViewModel

/** Stateful entry point: wires [TasksViewModel] to the stateless [TasksScreen]. */
@Composable
fun TasksRoute(viewModel: TasksViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Effects are only collected while the screen is visible; while it is stopped they wait in the
    // ViewModel's channel and are shown, once each, when it becomes visible again.
    LaunchedEffect(viewModel, lifecycle) {
        viewModel.effects.collectWhileStarted(lifecycle) { effect ->
            when (effect) {
                is TasksEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    TasksScreen(state = state, onIntent = viewModel::onIntent, snackbarHostState = snackbarHostState)
}

/** Stateless tasks screen. Renders [state] and reports user actions as [TasksIntent]s. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    state: TasksState,
    onIntent: (TasksIntent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    // The keyboard goes away when the user taps outside the text field or scrolls the list.
    // iOS has no back gesture to hide it, so without this it would stay up over the tab bar.
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    LaunchedEffect(listState, focusManager) {
        snapshotFlow { listState.isScrollInProgress }
            .filter { it }
            .collect { focusManager.clearFocus() }
    }

    Scaffold(
        // Taps that a child handles (the field, a checkbox, a button) never reach this.
        modifier = modifier.pointerInput(focusManager) {
            detectTapGestures(onTap = { focusManager.clearFocus() })
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Tasks")
                        if (state.tasks.isNotEmpty()) {
                            Text(
                                "${state.completedCount} of ${state.tasks.size} done",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.fillMaxSize().widthIn(max = 640.dp)) {
                AddTaskRow(tasks = state.tasks, onAdd = { onIntent(TasksIntent.Add(it)) })
                when {
                    state.isLoading && state.tasks.isEmpty() -> LoadingState()
                    state.error != null -> ErrorState(state.error, onRetry = { onIntent(TasksIntent.Load) })
                    state.isEmpty -> EmptyState()
                    else -> LazyColumn(
                        // Task rows handle their own taps (tapping one toggles it), so the
                        // screen-wide handler above never sees them. Watch taps here without
                        // consuming them, so tapping a task also puts the keyboard away.
                        modifier = Modifier.fillMaxSize().pointerInput(focusManager) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                                    focusManager.clearFocus()
                                }
                            }
                        },
                        state = listState,
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        items(state.tasks, key = { it.id }) { task ->
                            TaskItem(
                                task = task,
                                onToggle = { onIntent(TasksIntent.Toggle(task.id)) },
                                onDelete = { onIntent(TasksIntent.Delete(task.id)) },
                                modifier = Modifier.fillMaxWidth().animateItem(),
                            )
                            HorizontalDivider(Modifier.padding(start = 64.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Text field + add button. Holds only transient UI text; validation lives in the use case.
 *
 * The text is cleared only once the new task appears in [tasks]. If the add fails, the ViewModel
 * shows a message and the text stays so the user can fix it.
 */
@Composable
private fun AddTaskRow(tasks: List<Task>, onAdd: (String) -> Unit, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    var pendingAdd by remember { mutableStateOf<PendingAdd?>(null) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(tasks, pendingAdd) {
        val pending = pendingAdd ?: return@LaunchedEffect
        if (pending.isAddedIn(tasks)) {
            text = pending.textAfterAdded(text)
            pendingAdd = null
        }
    }

    val submit = {
        pendingAdd = PendingAdd(submittedText = text, existingTasks = tasks)
        onAdd(text)
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("What needs doing?") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            // The keyboard's Done key adds the task and puts the keyboard away; the + button keeps
            // it up for entering several tasks in a row.
            keyboardActions = KeyboardActions(onDone = {
                submit()
                focusManager.clearFocus()
            }),
        )
        FilledIconButton(onClick = submit) {
            Icon(Icons.Filled.Add, contentDescription = "Add task")
        }
    }
}
