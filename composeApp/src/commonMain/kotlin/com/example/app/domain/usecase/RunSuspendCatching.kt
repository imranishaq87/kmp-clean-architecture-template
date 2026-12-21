package com.example.app.domain.usecase

import kotlinx.coroutines.CancellationException

/**
 * Like [runCatching], but never swallows coroutine cancellation.
 *
 * Shared by the use cases that call the repository, so a cancelled coroutine stops instead of
 * being reported to the user as a failed add, toggle or delete.
 */
internal suspend inline fun <T> runSuspendCatching(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
