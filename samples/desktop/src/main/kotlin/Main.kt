// Spotify Web API, Kotlin Wrapper; MIT License, 2017-2026; Original author: Adam Ratzman
import com.adamratzman.spotify.http.HttpHeader
import com.adamratzman.spotify.http.HttpRequest
import com.adamratzman.spotify.http.HttpRequestMethod
import com.adamratzman.spotify.models.SpotifySearchBestMatch
import com.adamratzman.spotify.models.SpotifySearchResult
import com.adamratzman.spotify.models.Token
import com.adamratzman.spotify.spotifyClientApi
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.measureNanoTime

fun main(args: Array<String>) {
    if (args.contentEquals(arrayOf("--benchmark"))) {
        benchmarkRequestBuilder()
        return
    }

    val createSearchResult = ::SpotifySearchResult
    val copySearchResult = SpotifySearchResult::copy
    val bestMatch = SpotifySearchBestMatch()
    val search = createSearchResult(null, null, null, null, null, null, bestMatch, null)
    check(search.bestMatch == bestMatch)
    check(copySearchResult(search, null, null, null, null, null, null, null, null).bestMatch == null)

    val requests = AtomicInteger()
    val fixture =
        checkNotNull(Thread.currentThread().contextClassLoader.getResourceAsStream("artist.json"))
            .use { it.readBytes() }
    val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/v1/artists/sample-artist") { exchange ->
                val authorized =
                    exchange.requestMethod == "GET" &&
                        exchange.requestURI.path == "/v1/artists/sample-artist" &&
                        exchange.requestHeaders.getFirst("Authorization") == "Bearer offline-sample-token"
                requests.incrementAndGet()
                val body = if (authorized) fixture else """{"error":{"status":401,"message":"Unexpected request"}}""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.responseHeaders.add("Cache-Control", "private, max-age=60")
                exchange.sendResponseHeaders(if (authorized) 200 else 401, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }
    try {
        runBlocking {
            val api =
                spotifyClientApi {
                    authorization {
                        token = Token("offline-sample-token", "Bearer", 3600)
                    }
                    options {
                        proxyBaseUrl = "http://127.0.0.1:${server.address.port}/v1"
                        automaticRefresh = false
                        useCache = true
                    }
                }.build()
            repeat(2) {
                val artist = checkNotNull(api.artists.getArtist("sample-artist"))
                check(artist.id == "sample-artist")
                check(artist.name == "Offline Sample Artist")
            }
            check(requests.get() == 1) { "Expected one HTTP request; the second call should use the SDK cache." }
            println("PASS: JVM offline sample; typed artist decoded, authorization checked, second request cached.")
        }
    } finally {
        server.stop(0)
    }
}

private fun benchmarkRequestBuilder() {
    val headers = List(64) { HttpHeader("X-Sample-$it", "original") }
    val overrides = List(32) { HttpHeader("X-Sample-$it", "override") }
    val request = HttpRequest("http://localhost/v1/me", HttpRequestMethod.GET, null, null, null, headers)
    var checksum = 0

    fun measure(iterations: Int): Long =
        measureNanoTime {
            repeat(iterations) {
                checksum += request.buildRequest(overrides).headers["X-Sample-0"]!!.length
            }
        }
    measure(5_000)
    val iterations = 10_000
    val measurements = List(5) { measure(iterations) / iterations }.sorted()
    check(checksum == 55_000 * "override".length)
    println("Request-builder local microbenchmark: ${measurements[2]} ns/op median; 64 headers, 32 overrides, 5 x $iterations operations.")
}
