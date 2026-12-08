# Kotlin Multiplatform mobile quickstart

Use Authorization Code with PKCE for Android and iOS. The shared Kotlin module can build the client API once the platform has safely received the authorization callback. Configure Android App Links or iOS Universal Links where practical; a unique custom scheme is also supported.

## Gradle setup

```kotlin
kotlin {
    androidTarget()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation("com.adamratzman:spotify-api-kotlin-core:4.1.3")
        }
    }
}
```

Use the app's existing Ktor platform engine. Do not add a client secret to `commonMain`, Android resources, the iOS bundle, or source control.

## App registration and callback

For this walkthrough, register the exact redirect URI `com.example.spotify://callback` in the Spotify Developer Dashboard. Replace the example scheme with a reverse-domain scheme unique to your app, and configure the same URI in both platform projects:

- **Android:** add an intent filter for `VIEW`, `DEFAULT`, and `BROWSABLE` with scheme `com.example.spotify` and host `callback`; verify the returned `state` before consuming `code`.
- **iOS:** register `com.example.spotify` under URL Types (or configure a Universal Link), then route the callback to the shared auth handoff.
- **Both:** generate a fresh random PKCE verifier and `S256` challenge for each login attempt, store the verifier only until the callback, and send the same redirect URI in the authorization request and code exchange.

Request the minimum scopes. For profile read, use `user-read-private`. For a now-playing view, use `user-read-currently-playing` (or `user-read-playback-state` when also reading device/playback state).

## Build the user API

The platform callback handler supplies the authorization code; the shared layer exchanges it:

```kotlin
import com.adamratzman.spotify.spotifyClientPkceApi

suspend fun makeSpotifyApi(
    clientId: String,
    authorizationCode: String,
    codeVerifier: String
) = spotifyClientPkceApi(
    clientId = clientId,
    redirectUri = "com.example.spotify://callback",
    authorizationCode = authorizationCode,
    pkceCodeVerifier = codeVerifier
).build()
```

Keep tokens in Android Keystore-backed storage or iOS Keychain-backed storage when persisting them. Never write a token or verifier to logs, analytics, crash reports, or a shared preferences file without platform protection.

## Run the mobile sample

The companion sample is being developed for `samples/kmp-mobile`. When its project files are present, open the project in Android Studio, select the sample app target, and run it on an emulator or device. Add the sample's exact callback and Client ID to the Dashboard first. A successful run returns to the app and renders the signed-in user or other screen requested by the sample.

Follow the sample README for platform-specific callback setup and executable Gradle tasks; the app's registered URI must match the sample configuration character-for-character.

## References

- [PKCE flow](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Redirect URI rules](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri)
- [Spotify authorization overview](../guides/authorization.md)
