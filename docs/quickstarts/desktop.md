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

Register `http://127.0.0.1:8080/callback` in the Spotify Developer Dashboard. Do not use `http://localhost:8080/callback`: current Spotify guidance requires loopback IP literals. The path and port must match the registered URI exactly; only PKCE loopback callbacks have Spotify's documented port exception. Keep the local callback listener bound to loopback, not a public interface.

Request just the required scopes. For this read-only smoke example use `user-read-private`. Generate a random PKCE verifier and S256 challenge, pass a random `state`, open the authorization URL in the system browser, and validate `state` when the listener receives the callback.

## Exchange the code and call the API

```kotlin
import com.adamratzman.spotify.spotifyClientPkceApi

suspend fun main() {
    val api = spotifyClientPkceApi(
        clientId = System.getenv("SPOTIFY_CLIENT_ID"),
        redirectUri = "http://127.0.0.1:8080/callback",
        authorizationCode = callbackCode,
        pkceCodeVerifier = savedVerifier
    ).build()

    println(api.users.getClientProfile().displayName)
}
```

`callbackCode` and `savedVerifier` stand for values produced by the callback/PKCE handler; never hard-code them. The PKCE builder performs the token exchange and refresh setup. The owner should store durable tokens in the operating system's credential store.

## Run the desktop sample

The companion desktop project is being developed for `samples/desktop`. When its project files are present, follow its README for the Gradle wrapper task and host prerequisites. Register the callback URI printed by the sample, launch the sample, approve the consent screen, and expect a profile name to be printed after the loopback redirect.

## References

- [Spotify redirect URI rules](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri)
- [PKCE authorization](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Personal vs Business app access](../guides/access-modes.md)
