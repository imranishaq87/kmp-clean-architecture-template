package com.example.app.di

import com.example.app.data.repository.InMemoryTaskRepository
import com.example.app.data.source.InMemoryTaskDataSource
import com.example.app.domain.repository.TaskRepository
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/**
 * Data layer: provides the single in-memory data source (seeded with sample tasks)
 * and binds its repository to the domain [TaskRepository] interface.
 */
val dataModule = module {
    single { InMemoryTaskDataSource(InMemoryTaskDataSource.seedTasks()) }
    singleOf(::InMemoryTaskRepository) { bind<TaskRepository>() }
}
