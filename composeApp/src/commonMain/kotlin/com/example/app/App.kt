package com.example.app

import androidx.compose.runtime.Composable
import com.example.app.core.designsystem.AppTheme
import com.example.app.presentation.feature.tasks.TasksRoute

/** Shared root composable used by both Android and iOS entry points. */
@Composable
fun App() {
    AppTheme {
        TasksRoute()
    }
}
