package com.example.app.presentation.common

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Collects this flow only while [lifecycle] is at least [Lifecycle.State.STARTED], i.e. while the
 * screen is visible. Collection stops when the screen is stopped and restarts when it is started
 * again; the function returns once the lifecycle is destroyed.
 *
 * Use it for one-time effects backed by a `Channel` (`receiveAsFlow()`): while collection is
 * stopped, new effects stay queued in the channel and are delivered, once each, when the screen
 * comes back, instead of being consumed while nothing can show them.
 *
 * Collecting on [Dispatchers.Main.immediate] means an effect taken from the channel is handed to
 * [action] straight away, so it cannot be dropped between being received and being handled.
 */
internal suspend fun <T> Flow<T>.collectWhileStarted(lifecycle: Lifecycle, action: suspend (T) -> Unit) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
        withContext(Dispatchers.Main.immediate) {
            collect { action(it) }
        }
    }
}
