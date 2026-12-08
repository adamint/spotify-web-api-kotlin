# JVM and Native desktop quickstart

For a desktop app, use Authorization Code with PKCE; desktop binaries can be inspected, so do not embed a client secret. A local loopback redirect is straightforward and Spotify permits an HTTP URI for loopback IP literals.

## Gradle setup

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("com.adamratzman:spotify-api-kotlin-core:4.1.3")
}
```

For a Kotlin Multiplatform desktop project, put the dependency in `commonMain` and configure the target's Ktor client engine.

## Configure the app

Register `http://127.0.0.1:8888/callback` in the Spotify Developer Dashboard. Do not use `http://localhost:8888/callback`: current Spotify guidance requires loopback IP literals. The path and port must match the registered URI exactly; only PKCE loopback callbacks have Spotify's documented port exception. Keep the local callback listener bound to loopback, not a public interface.

The sample requires `user-top-read` and `playlist-modify-private`. Generate a random PKCE verifier and S256 challenge, pass a random `state`, open the authorization URL in the system browser, and validate `state` when the callback is received. The sample accepts the resulting access token via `SPOTIFY_ACCESS_TOKEN`; it does not persist it.

## Exchange the code and call the API

```kotlin
import com.adamratzman.spotify.spotifyClientPkceApi

suspend fun main() {
    val api = spotifyClientPkceApi(
        clientId = System.getenv("SPOTIFY_CLIENT_ID"),
        redirectUri = "http://127.0.0.1:8888/callback",
        authorizationCode = callbackCode,
        pkceCodeVerifier = savedVerifier
    ).build()

    println(api.users.getClientProfile().displayName)
}
```

This illustrates the library exchange API; the sample itself expects an access token after your PKCE exchange. `callbackCode` and `savedVerifier` stand for values produced by a PKCE handler; never hard-code them. Keep durable tokens in the operating system's credential store.

## Run the desktop sample

The `samples/desktop` README requires JDK 17. Set the client ID and short-lived user access token, then run from the repository root:

```sh
export SPOTIFY_CLIENT_ID='your-client-id'
export SPOTIFY_ACCESS_TOKEN='short-lived-user-access-token'
./gradlew -p samples/desktop runJvm
```

The sample creates a private playlist from the user's top tracks and prints its URL. `SPOTIFY_PLAYLIST_NAME` can optionally override the playlist name. Offline tests: `./gradlew -p samples/desktop jvmTest linuxX64Test`; Linux Native execution: `./gradlew -p samples/desktop linuxX64Run`.

## References

- [Spotify redirect URI rules](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri)
- [PKCE authorization](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Personal vs Business app access](../guides/access-modes.md)
