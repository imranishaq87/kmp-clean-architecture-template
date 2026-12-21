package com.example.app

import androidx.compose.ui.window.ComposeUIViewController

/**
 * Entry point for the shared Compose UI on iOS.
 *
 * Swift: `MainViewControllerKt.MainViewController()` returns a `UIViewController`
 * that can be hosted with `UIViewControllerRepresentable`.
 */
fun MainViewController() = ComposeUIViewController { App() }
