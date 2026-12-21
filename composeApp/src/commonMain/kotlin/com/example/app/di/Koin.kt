package com.example.app.di

import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration

/** All modules of the app, in dependency order. */
val appModules = listOf(dataModule, domainModule, presentationModule)

/**
 * Starts Koin with [appModules]. Platforms pass extra configuration through [appDeclaration],
 * e.g. `initKoin { androidContext(this@TemplateApplication) }` on Android.
 */
fun initKoin(appDeclaration: KoinAppDeclaration = {}) = startKoin {
    appDeclaration()
    modules(appModules)
}
