# Kotlin Spotify Web API

A Kotlin Multiplatform client for the [Spotify Web API](https://developer.spotify.com/documentation/web-api/).

5.0.0 targets:

- JVM (Kotlin and Java) and Android
- Browser JS and Wasm JS
- iOS: `iosArm64`, `iosSimulatorArm64`, and `iosX64`
- Linux x64 (`linuxX64`) and Windows x64 (`mingwX64`)

The SDK does not publish a macOS Native target. `iosX64` is still published, but Kotlin 2.5 can only
compile its tests, not run them.

## Install

Replace `<version>` with a release from [Maven Central](https://central.sonatype.com/artifact/com.adamratzman/spotify-api-kotlin-core).
For shared Kotlin Multiplatform code, add the dependency to `commonMain`.

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("com.adamratzman:spotify-api-kotlin-core:<version>")
}
```

## Choose an authorization flow

| What you're building | Flow | API |
|---|---|---|
| A trusted backend that only needs public catalog data | Client Credentials | `SpotifyAppApi` |
| A browser, mobile, desktop, or other public client | Authorization Code with PKCE | `SpotifyClientApi` |
| A trusted backend that needs user data and can keep a client secret confidential | Authorization Code | `SpotifyClientApi` |

Don't ship a client secret in a public client. Spotify removed Implicit Grant on November 27, 2025. Use PKCE
instead. Use an HTTPS or custom-scheme redirect URI. For local HTTP redirects, use a loopback IP literal like
`http://127.0.0.1:8888/callback`, not `localhost`. See the [authorization guide](docs/guides/authorization.md)
for an example. Refresh tokens expire six months after authorization. If Spotify returns `invalid_grant`,
send the user through authorization again.

On a trusted backend, call `spotifyAppApi(clientId, clientSecret).build()` from a coroutine to get a catalog client.
For example, `api.artists.getArtist(artistId)` returns a typed `Artist?`.

## Java

Java apps can depend on `com.adamratzman:spotify-api-kotlin-jvm` with the same version.
Call Kotlin suspend APIs from Java with `SpotifyContinuation<T>` and implement `onSuccess` and `onFailure`.
See the [Java sample source](samples/java) and the [executed-samples guide](samples/README.md) for the run commands.
The repository's Kotlin, browser, and Java consumer samples make HTTP requests to local fixtures and
don't need Spotify credentials.

## Android

See the [Android guide](docs/guides/kotlin-development.md#android-pkce) for PKCE setup, Spotify App Remote, and broadcast notifications.
If a custom Android build type can't resolve the library variant, set `matchingFallbacks` for that build type
to `release` or `debug`, whichever fits your build.

## Docs

- [API reference](https://adamint.github.io/spotify-web-api-kotlin/)
- [Guide](https://adamint.github.io/spotify-web-api-kotlin/guide/)
- [Changelog](docs/changelog.md)
- [Spotify API availability by Personal and Business tier](docs/api-availability.md)

## API notes

- **Builder options:** Set `SpotifyApiOptions` in the builder block. For example, set `requiredScopes` to
  check the scopes on a user token, or use `onTokenRefresh` to persist a refreshed token. If a user session
  throws `SpotifyException.ReAuthenticationNeededException`, prompt the user to authorize again.
- **Paging:** Read `items` from a `PagingObject` or `CursorBasedPagingObject`. Call `getNext()` to follow
  the next page, or `getPrevious()` when the response has a previous page link.
- **Track relinking:** Pass a `market` where the endpoint supports it. If Spotify returns a replacement track,
  `linkedTrack` (the `linked_from` response field) identifies the original track, not the replacement.
- **Browser playback:** Kotlin/JS wraps Spotify's [Web Playback SDK](https://developer.spotify.com/documentation/web-playback-sdk/reference/).
  Wait for `onSpotifyWebPlaybackSDKReady` before creating a `Player`. Wasm JS supports the Web API, not the playback wrapper.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). If something doesn't work, [open an issue](https://github.com/adamint/spotify-web-api-kotlin/issues)
with the library version, target, and a small repro.
