// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

fun <T> runTestOnDefaultDispatcher(block: suspend CoroutineScope.() -> T): TestResult =
    runTestOnDefaultDispatcher(block, shouldRetry = true)

fun <T> runTestOnDefaultDispatcher(
    block: suspend CoroutineScope.() -> T,
    shouldRetry: Boolean,
): TestResult =
    runTest(timeout = 60.seconds) {
        withContext(Dispatchers.Default) {
            try {
                block()
            } catch (exception: SpotifyException.BadRequestException) {
                if (exception.statusCode in 500..599) {
                    println("Received 5xx for block.")
                }
                if (shouldRetry) {
                    runTestOnDefaultDispatcher(block, shouldRetry = false)
                } else {
                    throw exception
                }
            } catch (exception: Exception) {
                if (shouldRetry) {
                    runTestOnDefaultDispatcher(block, shouldRetry = false)
                } else {
                    throw exception
                }
            }
        }
    }
