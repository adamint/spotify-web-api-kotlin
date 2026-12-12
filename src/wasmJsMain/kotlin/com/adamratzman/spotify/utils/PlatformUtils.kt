/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2023; Original author: Adam Ratzman */
package com.adamratzman.spotify.utils

import io.ktor.http.encodeURLQueryComponent
import kotlin.time.Clock
import kotlin.time.Instant

internal actual fun String.encodeUrl(): String = encodeURLQueryComponent()

public actual val currentApiPlatform: Platform = Platform.Js

public actual typealias ConcurrentHashMap<K, V> = HashMap<K, V>

public actual fun <K, V> ConcurrentHashMap<K, V>.asList(): List<Pair<K, V>> = toList()

public actual fun <T> runBlockingOnJvmAndNative(block: suspend () -> T): T =
    error("Wasm JS does not support runBlocking")

public actual fun getCurrentTimeMs(): Long = Clock.System.now().toEpochMilliseconds()

internal actual fun formatDate(date: Long): String = Instant.fromEpochMilliseconds(date).toString()
