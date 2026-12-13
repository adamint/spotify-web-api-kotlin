// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
package com.adamratzman.spotify.utils

import io.ktor.utils.io.core.toByteArray
import kotlin.io.encoding.Base64

internal fun String.base64ByteEncode() = Base64.encode(toByteArray())

public fun String.urlEncodeBase64String(): String {
    var result = this
    while (result.endsWith("=")) result = result.removeSuffix("=")

    return result.replace("/", "_").replace("+", "-")
}

internal expect fun String.encodeUrl(): String

private const val HEX_DIGITS = "0123456789ABCDEF"

// RFC 3986: keep unreserved characters, percent-encode every other UTF-8 byte.
internal fun String.percentEncodeUnreserved(): String =
    buildString {
        for (byte in this@percentEncodeUnreserved.encodeToByteArray()) {
            val c = byte.toInt().toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '.' || c == '_' || c == '~') {
                append(c)
            } else {
                val b = byte.toInt() and 0xFF
                append('%').append(HEX_DIGITS[b shr 4]).append(HEX_DIGITS[b and 0x0F])
            }
        }
    }
