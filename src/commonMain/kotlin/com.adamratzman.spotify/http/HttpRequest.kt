// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.http

import com.adamratzman.spotify.GenericSpotifyApi
import com.adamratzman.spotify.SpotifyApiOptions
import com.adamratzman.spotify.SpotifyException.BadRequestException
import com.adamratzman.spotify.SpotifyException.ParseException
import com.adamratzman.spotify.models.AuthenticationError
import com.adamratzman.spotify.models.ErrorObject
import com.adamratzman.spotify.models.ErrorResponse
import com.adamratzman.spotify.models.SpotifyRatelimitedException
import com.adamratzman.spotify.models.serialization.nonstrictJson
import com.adamratzman.spotify.models.serialization.toObject
import com.adamratzman.spotify.utils.encodeUrl
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.ByteArrayContent
import io.ktor.utils.io.core.toByteArray
import korlibs.io.async.launch
import korlibs.logger.Console
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

public enum class HttpRequestMethod(
    internal val externalMethod: HttpMethod,
) {
    GET(HttpMethod.Get),
    POST(HttpMethod.Post),
    PUT(HttpMethod.Put),
    DELETE(HttpMethod.Delete),
}

@Serializable
public data class HttpHeader(
    val key: String,
    val value: String,
)

@Serializable
public data class HttpResponse(
    val responseCode: Int,
    val body: String,
    val headers: List<HttpHeader>,
)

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
    public val api: GenericSpotifyApi? = null,
) {
    public val contentType: ContentType = contentType?.let { ContentType.parse(it) } ?: ContentType.Application.Json

    public fun String?.toByteArrayContent(): ByteArrayContent? =
        if (this == null) null else ByteArrayContent(this.toByteArray(), contentType)

    public fun buildRequest(additionalHeaders: List<HttpHeader>?): HttpRequestBuilder =
        HttpRequestBuilder().apply {
            url(this@HttpRequest.url)
            method = this@HttpRequest.method.externalMethod

            setBody(
                when (this@HttpRequest.method) {
                    HttpRequestMethod.DELETE -> {
                        bodyString.toByteArrayContent() ?: body
                    }

                    HttpRequestMethod.PUT, HttpRequestMethod.POST -> {
                        val contentString =
                            if (contentType == ContentType.Application.FormUrlEncoded) {
                                bodyMap?.map { "${it.key.toString().encodeUrl()}=${it.value.toString().encodeUrl()}" }?.joinToString("&")
                                    ?: bodyString
                            } else {
                                bodyString
                            }

                        contentString.toByteArrayContent() ?: ByteArrayContent("".toByteArray(), contentType)
                    }

                    else -> {
                        body
                    }
                },
            )

            // let additionalHeaders overwrite headers
            val allHeaders =
                if (additionalHeaders == null) {
                    this@HttpRequest.headers
                } else {
                    val overriddenNames = additionalHeaders.mapTo(mutableSetOf()) { it.key.lowercase() }
                    this@HttpRequest.headers.filter { it.key.lowercase() !in overriddenNames } + additionalHeaders
                }

            allHeaders.forEach { (key, value) ->
                header(key, value)
            }
        }

    public suspend fun execute(
        additionalHeaders: List<HttpHeader>? = null,
        // default
        retryIfInternalServerErrorLeft: Int? = SpotifyApiOptions().retryOnInternalServerErrorTimes,
    ): HttpResponse {
        val httpRequest = buildRequest(additionalHeaders)
        if (api?.spotifyApiOptions?.enableDebugMode == true) Console.debug("Request: $this")
        try {
            return httpClient.request(httpRequest).let { response ->
                val respCode = response.status.value

                if (respCode in 500..599 &&
                    (retryIfInternalServerErrorLeft == null || retryIfInternalServerErrorLeft == -1 || retryIfInternalServerErrorLeft > 0)
                ) {
                    if (api?.spotifyApiOptions?.enableDebugMode ==
                        true
                    ) {
                        Console.debug(
                            "Received internal server error $respCode, attempting to retry ($retryIfInternalServerErrorLeft tries left)",
                        )
                    }
                    return@let execute(
                        additionalHeaders,
                        retryIfInternalServerErrorLeft =
                            if (retryIfInternalServerErrorLeft != null && retryIfInternalServerErrorLeft != -1) {
                                retryIfInternalServerErrorLeft - 1
                            } else {
                                retryIfInternalServerErrorLeft
                            },
                    )
                }
                // otherwise, if it's 5xx and retryIfInternalServerErrorLeft == 0 we just continue and fail

                if (respCode == 429) {
                    val responseBody = response.bodyAsText()
                    val error =
                        spotifyError(responseBody, respCode)
                            ?: throw BadRequestException("Invalid Spotify rate-limit response", statusCode = 429)
                    if (error.reason == "QUOTA_EXCEEDED") {
                        throw BadRequestException(error)
                    }
                    val ratelimit =
                        rateLimitDuration(response.headers[HttpHeaders.RetryAfter])
                            ?: throw BadRequestException(error)
                    if (api?.spotifyApiOptions?.enableDebugMode == true) Console.debug("Received 429, attempting to retry")
                    if (api?.spotifyApiOptions?.retryWhenRateLimited == true) {
                        delay(ratelimit * 1000)
                        return@let execute(
                            additionalHeaders,
                            retryIfInternalServerErrorLeft = retryIfInternalServerErrorLeft,
                        )
                    } else {
                        throw BadRequestException(error)
                    }
                }

                val body: String = response.bodyAsText()
                if (api?.spotifyApiOptions?.enableDebugMode == true) {
                    Console.debug("Request status: $respCode - body: $body")
                }

                if (respCode == 401 && body.contains("access token") && api?.spotifyApiOptions?.automaticRefresh == true) {
                    api.refreshToken()
                    val newAdditionalHeaders =
                        additionalHeaders?.filterNot { it.key.equals("Authorization", ignoreCase = true) }?.toMutableList()
                            ?: mutableListOf()
                    newAdditionalHeaders.add(HttpHeader("Authorization", "Bearer ${api.token.accessToken}"))
                    return execute(
                        newAdditionalHeaders,
                        retryIfInternalServerErrorLeft = retryIfInternalServerErrorLeft,
                    )
                }

                spotifyError(body, respCode)?.let { throw BadRequestException(it) }

                val httpResponseToReturn =
                    HttpResponse(
                        responseCode = respCode,
                        body = body,
                        headers =
                            response.headers.entries().map { (key, value) ->
                                HttpHeader(
                                    key,
                                    value.getOrNull(0) ?: "null",
                                )
                            },
                    )

                return httpResponseToReturn
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ResponseException) {
            val errorBody = e.response.bodyAsText()
            if (api?.spotifyApiOptions?.enableDebugMode == true) Console.debug("Error body: $errorBody")
            try {
                val respCode = e.response.status.value

                if (respCode in 500..599 &&
                    (retryIfInternalServerErrorLeft == null || retryIfInternalServerErrorLeft == -1 || retryIfInternalServerErrorLeft > 0)
                ) {
                    return execute(
                        additionalHeaders,
                        retryIfInternalServerErrorLeft =
                            if (retryIfInternalServerErrorLeft != null && retryIfInternalServerErrorLeft != -1) {
                                retryIfInternalServerErrorLeft - 1
                            } else {
                                retryIfInternalServerErrorLeft
                            },
                    )
                }

                if (respCode == 429) {
                    val error = spotifyError(errorBody, respCode)
                    val ratelimit = rateLimitDuration(e.response.headers[HttpHeaders.RetryAfter])
                    if (error?.reason == "QUOTA_EXCEEDED" || ratelimit == null) {
                        throw if (error != null) BadRequestException(error) else BadRequestException(e)
                    }
                    if (api?.spotifyApiOptions?.retryWhenRateLimited == true) {
                        delay(ratelimit * 1000)
                        return execute(
                            additionalHeaders,
                            retryIfInternalServerErrorLeft = retryIfInternalServerErrorLeft,
                        )
                    } else {
                        throw if (error != null) BadRequestException(error) else SpotifyRatelimitedException(ratelimit)
                    }
                }

                if (e.response.status.value == 401 && errorBody.contains("access token") &&
                    api != null && api.spotifyApiOptions.automaticRefresh
                ) {
                    api.refreshToken()
                    val newAdditionalHeaders =
                        additionalHeaders?.filterNot { it.key.equals("Authorization", ignoreCase = true) }?.toMutableList()
                            ?: mutableListOf()
                    newAdditionalHeaders.add(HttpHeader("Authorization", "Bearer ${api.token.accessToken}"))
                    return execute(
                        newAdditionalHeaders,
                        retryIfInternalServerErrorLeft = retryIfInternalServerErrorLeft,
                    )
                }

                spotifyError(errorBody, respCode)?.let { throw BadRequestException(it, e) }

                val error =
                    errorBody
                        .toObject(
                            ErrorResponse.serializer(),
                            api,
                            api?.spotifyApiOptions?.json ?: nonstrictJson,
                        ).error
                throw BadRequestException(error.copy(reason = (error.reason ?: "") + " URL: $url"))
            } catch (ignored: ParseException) {
                try {
                    val error =
                        errorBody.toObject(
                            AuthenticationError.serializer(),
                            api,
                            api?.spotifyApiOptions?.json ?: nonstrictJson,
                        )
                    throw BadRequestException(error, e.response.status.value, e)
                } catch (ignored: ParseException) {
                    throw BadRequestException(e)
                }
            }
        }
    }

    private fun spotifyError(
        body: String,
        responseCode: Int,
    ): ErrorObject? {
        if (responseCode !in 200..499 || !body.contains("\"error\"")) return null
        val error =
            try {
                nonstrictJson.decodeFromString(ErrorResponse.serializer(), body).error
            } catch (_: SerializationException) {
                return null
            }
        return when {
            responseCode in 400..499 -> error.copy(status = responseCode)

            // Some catalog batches return an error envelope even when the HTTP status indicates success.
            error.status in 400..499 -> error

            else -> null
        }
    }

    private fun rateLimitDuration(retryAfter: String?): Long? =
        retryAfter?.toLongOrNull()?.takeIf { it in 0 until Long.MAX_VALUE / 1000 }?.plus(1L)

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
        internal var httpClient =
            HttpClient {
                expectSuccess = false
            }
    }
}
