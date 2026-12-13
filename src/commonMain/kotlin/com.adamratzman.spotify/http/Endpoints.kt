// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.http

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyException
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyException.TimeoutException
import com.adamratzman.spotify.SpotifyScope
import com.adamratzman.spotify.models.ErrorResponse
import com.adamratzman.spotify.models.serialization.toObject
import com.adamratzman.spotify.utils.ConcurrentHashMap
import com.adamratzman.spotify.utils.getCurrentTimeMs
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.math.ceil

public abstract class SpotifyEndpoint(
    public val api: GenericSpotifyApi,
) {
    public val cache: SpotifyCache = SpotifyCache()
    internal val json get() = api.spotifyApiOptions.json

    internal fun endpointBuilder(path: String) = EndpointBuilder(path, api)

    protected fun checkBulkRequesting(
        maxSize: Int,
        itemSize: Int,
    ) {
        if (itemSize > maxSize && !api.spotifyApiOptions.allowBulkRequests) {
            throw BadRequestException(
                "Too many items ($itemSize) provided, only $maxSize allowed",
                IllegalArgumentException(
                    "Bulk requests (SpotifyApi.spotifyApiOptions.allowBulkRequests) are not turned on, and too many items were provided",
                ),
            )
        }
        if (itemSize == 0) throw BadRequestException("No items provided!")
    }

    protected fun requireScopes(
        vararg requiredScopes: SpotifyScope,
        anyOf: Boolean = false,
    ) {
        val scopes = api.token.scopes ?: return
        val notFoundScopes = requiredScopes.filter { it !in scopes }
        if ((!anyOf && notFoundScopes.isNotEmpty()) || (anyOf && scopes.none { it in requiredScopes })) {
            throw SpotifyException.SpotifyScopesNeededException(missingScopes = notFoundScopes)
        }
    }

    /**
     * Allow support for parallel execution of chunked requests
     */
    protected suspend fun <T, R> bulkStatelessRequest(
        chunkSize: Int,
        items: List<T>,
        producer: suspend (List<T>) -> R,
    ): List<R> =
        coroutineScope {
            items
                .chunked(chunkSize)
                .map { chunk ->
                    async {
                        producer(chunk)
                    }
                }.awaitAll()
        }

    /**
     * Allow sequential execution of chunked requests for stateful requests
     */
    protected suspend fun <T, R> bulkStatefulRequest(
        chunkSize: Int,
        items: List<T>,
        producer: suspend (List<T>) -> R,
    ): List<R> =
        coroutineScope {
            items.chunked(chunkSize).map { chunk -> producer(chunk) }
        }

    internal open suspend fun get(url: String): String = execute<String>(url)

    internal suspend fun getNullable(url: String): String? = execute(url, retryOnNull = false)

    // Spotify answers many writes with 204 and no body; return "" rather than a null typed as String.
    internal open suspend fun post(
        url: String,
        body: String? = null,
        contentType: String? = null,
    ): String = execute<String?>(url, body, HttpRequestMethod.POST, contentType = contentType, retryOnNull = false).orEmpty()

    internal open suspend fun put(
        url: String,
        body: String? = null,
        contentType: String? = null,
    ): String = execute<String?>(url, body, HttpRequestMethod.PUT, contentType = contentType, retryOnNull = false).orEmpty()

    internal suspend fun delete(
        url: String,
        body: String? = null,
        contentType: String? = null,
    ): String = execute<String?>(url, body, HttpRequestMethod.DELETE, contentType = contentType, retryOnNull = false).orEmpty()

    @Suppress("UNCHECKED_CAST")
    internal open suspend fun <ReturnType : String?> execute(
        url: String,
        body: String? = null,
        method: HttpRequestMethod = HttpRequestMethod.GET,
        retry202: Boolean = true,
        contentType: String? = null,
        attemptedRefresh: Boolean = false,
        retryOnNull: Boolean = true,
    ): ReturnType {
        if (api.token.shouldRefresh()) {
            if (!api.spotifyApiOptions.automaticRefresh) {
                throw SpotifyException.ReAuthenticationNeededException(message = "The access token has expired.")
            } else {
                api.refreshToken()
            }
        }

        val spotifyRequest = SpotifyRequest(url, method, body, api)
        val cacheState = if (api.useCache) cache[spotifyRequest] else null

        if (cacheState?.isStillValid() == true) {
            return cacheState.data as ReturnType
        } else if (cacheState?.let { it.eTag == null } == true) {
            cache -= spotifyRequest
        }

        try {
            return withTimeout(api.spotifyApiOptions.requestTimeoutMillis ?: (100 * 1000L)) {
                try {
                    val httpRequest = createConnection(url, body, method, contentType)
                    val document =
                        httpRequest.execute(
                            additionalHeaders =
                                cacheState?.eTag?.let {
                                    listOf(HttpHeader("If-None-Match", it))
                                },
                            retryIfInternalServerErrorLeft = api.spotifyApiOptions.retryOnInternalServerErrorTimes,
                        )

                    val response =
                        handleResponse(document, cacheState, spotifyRequest, retry202) ?: run {
                            if (retryOnNull) {
                                execute<ReturnType>(url, body, method, false, contentType, attemptedRefresh, retryOnNull)
                            } else {
                                null
                            }
                        }

                    api.spotifyApiOptions.httpResponseSubscriber?.let { subscriber ->
                        launch(currentCoroutineContext()) {
                            subscriber(httpRequest, document)
                        }
                    }

                    response
                } catch (e: BadRequestException) {
                    if (e.statusCode == 401 && !attemptedRefresh && api.spotifyApiOptions.automaticRefresh) {
                        api.refreshToken()

                        execute<ReturnType>(
                            url,
                            body,
                            method,
                            retry202,
                            contentType,
                            true,
                            retryOnNull,
                        )
                    } else {
                        throw e
                    }
                }
            } as ReturnType
        } catch (e: CancellationException) {
            throw TimeoutException(
                e.message
                    ?: "The request $spotifyRequest timed out after (${api.spotifyApiOptions.requestTimeoutMillis ?: (100_000)}ms.",
                e,
            )
        }
    }

    private fun handleResponse(
        document: HttpResponse,
        cacheState: CacheState?,
        spotifyRequest: SpotifyRequest,
        retry202: Boolean,
    ): String? {
        val statusCode = document.responseCode

        if (statusCode == HttpStatusCode.NotModified.value) {
            requireNotNull(cacheState?.eTag) { "304 status only allowed on Etag-able endpoints" }
            return cacheState.data
        } else if (statusCode == HttpStatusCode.NoContent.value) {
            return null
        }

        if (statusCode !in 200..399) {
            val response =
                try {
                    document.body.toObject(ErrorResponse.serializer(), api, api.spotifyApiOptions.json)
                } catch (exception: SpotifyException.ParseException) {
                    throw BadRequestException("Invalid Spotify error response", statusCode = statusCode, cause = exception)
                }
            throw BadRequestException(response.error)
        } else if (statusCode == 202 && retry202) {
            return null
        }

        if (api.useCache) {
            val cacheControl = document.headers.find { it.key.equals("Cache-Control", true) }?.value
            val eTag = document.headers.find { it.key.equals("ETag", true) }?.value
            val state = cacheControl?.let { CacheState(document.body, eTag).update(it) }
            if (state == null) {
                cache -= spotifyRequest
            } else {
                cache[spotifyRequest] = state
            }
        }
        return document.body
    }

    private fun createConnection(
        url: String,
        body: String? = null,
        method: HttpRequestMethod = HttpRequestMethod.GET,
        contentType: String? = null,
    ) = HttpRequest(
        url,
        method,
        null,
        body,
        contentType,
        listOf(HttpHeader("Authorization", "Bearer ${api.token.accessToken}")),
        api,
    )
}

internal class EndpointBuilder(
    private val path: String,
    api: GenericSpotifyApi,
) {
    val base = api.spotifyApiOptions.proxyBaseUrl ?: api.spotifyApiBase
    private val builder = StringBuilder(base + path)

    fun with(
        key: String,
        value: Any?,
    ): EndpointBuilder {
        if (value != null && (value !is String || value.isNotEmpty())) {
            if (builder.toString() == base + path) {
                builder.append("?")
            } else {
                builder.append("&")
            }
            builder.append(key).append("=").append(value.toString())
        }
        return this
    }

    override fun toString() = builder.toString()
}

public class SpotifyCache {
    public val cachedRequests: ConcurrentHashMap<SpotifyRequest, CacheState> = ConcurrentHashMap()

    internal operator fun get(request: SpotifyRequest): CacheState? {
        checkCache(request)
        return cachedRequests[request]
    }

    internal operator fun set(
        request: SpotifyRequest,
        state: CacheState,
    ) {
        if (request.api.useCache) cachedRequests.put(request, state)

        checkCache(request)
    }

    internal operator fun minusAssign(request: SpotifyRequest) {
        checkCache(request)
        cachedRequests.remove(request)
    }

    public fun clear(): Unit = cachedRequests.clear()

    private fun checkCache(request: SpotifyRequest) {
        if (!request.api.useCache) {
            clear()
        } else {
            cachedRequests.entries.removeAll { !it.value.isStillValid() }

            val cacheLimit = request.api.spotifyApiOptions.cacheLimit
            val cacheUse = cachedRequests.size

            if (cacheLimit != null && cacheUse > cacheLimit) {
                val amountRemoveFromEach = ceil((cacheUse - cacheLimit).toDouble() / request.api.endpoints.size).toInt()

                val entries = cachedRequests.entries

                val toRemove = entries.sortedBy { it.value.expireBy }.take(amountRemoveFromEach)

                if (toRemove.isNotEmpty()) entries.removeAll(toRemove)
            }
        }
    }
}

public data class SpotifyRequest(
    val url: String,
    val method: HttpRequestMethod,
    val body: String?,
    val api: GenericSpotifyApi,
)

@Serializable
public data class CacheState(
    val data: String,
    val eTag: String?,
    val expireBy: Long = 0,
) {
    @Transient
    private val cacheRegex = "max-age=(\\d+)".toRegex(RegexOption.IGNORE_CASE)

    internal fun isStillValid(): Boolean = getCurrentTimeMs() <= this.expireBy

    internal fun update(cacheControl: String): CacheState? {
        val directives = cacheControl.split(',').map { it.trim() }
        if (directives.any { it.equals("no-cache", true) || it.equals("no-store", true) }) return null
        val maxAge =
            directives.firstNotNullOfOrNull {
                cacheRegex
                    .matchEntire(it)
                    ?.groupValues
                    ?.get(1)
                    ?.toLongOrNull()
            } ?: return null
        val now = getCurrentTimeMs()
        if (maxAge !in 1..(Long.MAX_VALUE - now) / 1000) return null
        return copy(expireBy = now + 1000 * maxAge)
    }
}
