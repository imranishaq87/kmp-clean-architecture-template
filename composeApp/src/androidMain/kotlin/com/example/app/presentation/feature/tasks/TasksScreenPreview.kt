package com.example.app.presentation.feature.tasks

import android.content.res.Configuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.example.app.core.designsystem.AppTheme
import com.example.app.domain.model.Task

// Android Studio previews of the stateless TasksScreen, one per state it can be in. They only
// render state, so they need no ViewModel, Koin or repository.

private val sampleTasks = listOf(
    Task(id = "1", title = "Explore the Clean Architecture layers", isCompleted = false),
    Task(id = "2", title = "Add your first feature", isCompleted = false),
    Task(id = "3", title = "Run the app on Android and iOS", isCompleted = true),
)

@Composable
private fun TasksScreenPreview(state: TasksState) {
    AppTheme {
        TasksScreen(
            state = state,
            onIntent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}

@Preview(name = "Tasks", showBackground = true)
@Preview(name = "Tasks (dark)", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TasksPreview() = TasksScreenPreview(TasksState(tasks = sampleTasks))

@Preview(name = "Empty", showBackground = true)
@Composable
private fun EmptyPreview() = TasksScreenPreview(TasksState())

@Preview(name = "Loading", showBackground = true)
@Composable
private fun LoadingPreview() = TasksScreenPreview(TasksState(isLoading = true))

@Preview(name = "Error", showBackground = true)
@Composable
private fun ErrorPreview() = TasksScreenPreview(TasksState(error = TaskMessages.LOAD_ERROR))
