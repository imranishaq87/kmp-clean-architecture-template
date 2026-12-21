package com.example.app.di

import com.example.app.presentation.feature.tasks.TasksViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Presentation layer: ViewModels, scoped to their screen's lifecycle by Koin. */
val presentationModule = module {
    viewModelOf(::TasksViewModel)
}
