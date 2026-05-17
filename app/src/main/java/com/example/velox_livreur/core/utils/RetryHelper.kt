package com.example.velox_livreur.core.utils

import kotlinx.coroutines.delay

suspend fun <T> withRetry(
    maxAttempts: Int = AppConfig.RETRY_MAX_ATTEMPTS,
    initialDelayMs: Long = AppConfig.RETRY_INITIAL_DELAY_MS,
    block: suspend () -> T,
): T {
    var lastException: Exception? = null
    repeat(maxAttempts) { attempt ->
        try {
            return block()
        } catch (e: Exception) {
            lastException = e
            if (attempt < maxAttempts - 1) {
                delay(initialDelayMs * (1L shl attempt))
            }
        }
    }
    throw lastException!!
}
