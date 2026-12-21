package com.example.app.di

import com.example.app.domain.usecase.AddTaskUseCase
import com.example.app.domain.usecase.DeleteTaskUseCase
import com.example.app.domain.usecase.ObserveTasksUseCase
import com.example.app.domain.usecase.ToggleTaskCompletionUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

/** Domain layer: stateless use cases, created fresh for each consumer. */
val domainModule = module {
    factoryOf(::ObserveTasksUseCase)
    factoryOf(::AddTaskUseCase)
    factoryOf(::ToggleTaskCompletionUseCase)
    factoryOf(::DeleteTaskUseCase)
}
