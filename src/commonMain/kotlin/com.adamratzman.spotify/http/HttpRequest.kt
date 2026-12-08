/* Spotify Web API, Kotlin Wrapper; MIT License, 2017-2022; Original author: Adam Ratzman */
package com.adamratzman.spotify.http

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyApiOptions
import com.adamratzman.spotify.SpotifyException.ParseException
import com.adamratzman.spotify.SpotifyException.SpotifyQuotaExceededException
import com.adamratzman.spotify.models.ErrorResponse
import com.adamratzman.spotify.models.SpotifyRatelimitedException
import com.adamratzman.spotify.models.serialization.nonstrictJson
import com.adamratzman.spotify.models.serialization.toObject
import com.adamratzman.spotify.utils.encodeUrl
import com.soywiz.klogger.Console
import com.soywiz.korio.async.launch
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.content.ByteArrayContent
import io.ktor.utils.io.core.toByteArray
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

private const val MAX_AUTOMATIC_RATE_LIMIT_WAIT_SECONDS = 30L
private const val MAX_AUTOMATIC_RATE_LIMIT_RETRIES = 2

public enum class HttpRequestMethod(internal val externalMethod: HttpMethod) {
    GET(HttpMethod.Get),
    POST(HttpMethod.Post),
    PUT(HttpMethod.Put),
    DELETE(HttpMethod.Delete);
}

@Serializable
public data class HttpHeader(val key: String, val value: String)

@Serializable
public data class HttpResponse(val responseCode: Int, val body: String, val headers: List<HttpHeader>)

public typealias HttpConnection = HttpRequest

/**
 * Provides a fast, easy, and slim way to execute and retrieve HTTP GET, POST, PUT, and DELETE requests
 */
public class HttpRequest constructor(
    public val url: String,
    public val method: HttpRequestMethod,
    public val bodyMap: Map<*, *>?,
    public val bodyString: String?,
    contentType: String?,
    public val headers: List<HttpHeader> = listOf(),
    public val api: GenericSpotifyApi? = null
) {
    public val contentType: ContentType = contentType?.let { ContentType.parse(it) } ?: ContentType.Application.Json

    public fun String?.toByteArrayContent(): ByteArrayContent? {
        return if (this == null) null else ByteArrayContent(this.toByteArray(), contentType)
    }

    public fun buildRequest(additionalHeaders: List<HttpHeader>?): HttpRequestBuilder = HttpRequestBuilder().apply {
        url(this@HttpRequest.url)
        method = this@HttpRequest.method.externalMethod

        setBody(
            when (this@HttpRequest.method) {
                HttpRequestMethod.DELETE -> {
                    bodyString.toByteArrayContent() ?: body
                }

                HttpRequestMethod.PUT, HttpRequestMethod.POST -> {
                    val contentString = if (contentType == ContentType.Application.FormUrlEncoded) {
                        bodyMap?.map {
                            "${it.key.toString().encodeUrl()}=${it.value?.toString()?.encodeUrl().orEmpty()}"
                        }?.joinToString("&") ?: bodyString
                    } else {
                        bodyString
                    }

                    contentString.toByteArrayContent() ?: ByteArrayContent("".toByteArray(), contentType)
                }

                else -> body
            }
        )

        // let additionalHeaders overwrite headers
        val allHeaders = if (additionalHeaders == null) {
            this@HttpRequest.headers
        } else {
            this@HttpRequest.headers.filter { oldHeaders -> oldHeaders.key !in additionalHeaders.map { it.key } } + additionalHeaders
        }

        allHeaders.forEach { (key, value) ->
            header(key, value)
        }
    }

    public suspend fun execute(
        additionalHeaders: List<HttpHeader>? = null,
        retryIfInternalServerErrorLeft: Int? = SpotifyApiOptions().retryOnInternalServerErrorTimes // default
    ): HttpResponse = executeInternal(additionalHeaders, retryIfInternalServerErrorLeft, 0, false)

    private suspend fun executeInternal(
        additionalHeaders: List<HttpHeader>?,
        retryIfInternalServerErrorLeft: Int?,
        rateLimitRetryCount: Int,
        attemptedTokenRefresh: Boolean
    ): HttpResponse {
        val httpRequest = buildRequest(additionalHeaders)
        if (api?.spotifyApiOptions?.enableDebugMode == true) Console.debug("Request: $this")
        val response = try {
            httpClient.request(httpRequest)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ResponseException) {
            e.response
        }
        val responseCode = response.status.value
        val body = response.bodyAsText()
        if (api?.spotifyApiOptions?.enableDebugMode == true) {
            Console.debug("Request status: $responseCode - body: $body")
        }

        if (
            responseCode in 500..599 &&
            (retryIfInternalServerErrorLeft == null || retryIfInternalServerErrorLeft == -1 || retryIfInternalServerErrorLeft > 0)
        ) {
            if (api?.spotifyApiOptions?.enableDebugMode == true) {
                Console.debug("Received internal server error $responseCode, attempting to retry ($retryIfInternalServerErrorLeft tries left)")
            }
            return executeInternal(
                additionalHeaders,
                retryIfInternalServerErrorLeft?.takeUnless { it == -1 }?.minus(1),
                rateLimitRetryCount,
                attemptedTokenRefresh
            )
        }

        if (responseCode == 429) {
            val errorReason = try {
                body.toObject(
                    ErrorResponse.serializer(),
                    api,
                    api?.spotifyApiOptions?.json ?: nonstrictJson
                ).error.reason
            } catch (_: ParseException) {
                null
            }
            if (errorReason == "QUOTA_EXCEEDED") {
                throw SpotifyQuotaExceededException()
            }

            val retryAfter = response.headers["Retry-After"]?.toLongOrNull()?.coerceAtLeast(0)
            if (
                api?.spotifyApiOptions?.retryWhenRateLimited == true &&
                retryAfter != null &&
                retryAfter <= MAX_AUTOMATIC_RATE_LIMIT_WAIT_SECONDS &&
                rateLimitRetryCount < MAX_AUTOMATIC_RATE_LIMIT_RETRIES
            ) {
                delay(retryAfter * 1000)
                return executeInternal(
                    additionalHeaders,
                    retryIfInternalServerErrorLeft,
                    rateLimitRetryCount + 1,
                    attemptedTokenRefresh
                )
            }
            throw SpotifyRatelimitedException(retryAfter ?: 0)
        }

        if (responseCode == 401 && api != null && api.spotifyApiOptions.automaticRefresh && !attemptedTokenRefresh) {
            api.refreshToken()
            val newAdditionalHeaders =
                additionalHeaders?.filter { it.key != "Authorization" }?.toMutableList() ?: mutableListOf()
            newAdditionalHeaders.add(HttpHeader("Authorization", "Bearer ${api.token.accessToken}"))
            return executeInternal(
                newAdditionalHeaders,
                retryIfInternalServerErrorLeft,
                rateLimitRetryCount,
                true
            )
        }

        return HttpResponse(
            responseCode = responseCode,
            body = body,
            headers = response.headers.entries().map { (key, value) ->
                HttpHeader(key, value.getOrNull(0) ?: "null")
            }
        )
    }

    override fun toString(): String {
        // we don't want to print this sensitive information
        val headersWithoutAuthorization = headers.filter { it.key != "Authorization" }
        val hasAuthorizationHeader = headersWithoutAuthorization.size != headers.size
        return """HttpConnection(
            |url=$url,
            |method=$method,
            |body=${bodyString ?: bodyMap},
            |contentType=$contentType,
            |headers=${headersWithoutAuthorization.toList()}
            |${if (hasAuthorizationHeader) "The authorization header was hidden." else "There was no authorization header."})
        """.trimMargin()
    }

    internal companion object {
        internal var httpClient = HttpClient {
            expectSuccess = false
        }
    }
}
