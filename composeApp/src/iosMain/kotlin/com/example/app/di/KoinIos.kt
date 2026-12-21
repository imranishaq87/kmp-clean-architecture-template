package com.example.app.di

/**
 * Swift-facing Koin bootstrap.
 *
 * Kotlin/Native prefixes top-level functions whose name starts with `init` with `do`
 * when exporting them to Objective-C/Swift (`initKoin` -> `doInitKoin`). Naming this
 * function `doInitKoin` explicitly keeps the Swift call site obvious and avoids any
 * confusion with the common `initKoin(appDeclaration)` in `Koin.kt`.
 *
 * Swift: `KoinIosKt.doInitKoin()` — call exactly once, at app start
 * (see iosApp/iosApp/iOSApp.swift).
 */
fun doInitKoin() {
    initKoin()
}
