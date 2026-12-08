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

The runnable sample registers `spotify-sample://callback` in the Spotify Developer Dashboard:

- **Android:** the manifest handles `spotify-sample://callback` with a `VIEW` intent filter (`scheme=spotify-sample`, `host=callback`).
- **iOS:** `Info.plist` registers the `spotify-sample` URL scheme, and SwiftUI's `onOpenURL` handler reads the returned `code` or `error`.

The sample needs `user-top-read` and `playlist-modify-private`. Its callback handler displays the returned authorization code; the sample itself accepts a short-lived access token so its shared playlist logic stays focused. Complete PKCE token exchange in a secure flow, then supply the token to the sample. It does not persist the token.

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
    redirectUri = "spotify-sample://callback",
    authorizationCode = authorizationCode,
    pkceCodeVerifier = codeVerifier
).build()
```

Keep tokens in Android Keystore-backed storage or iOS Keychain-backed storage when persisting them. Never write a token or verifier to logs, analytics, crash reports, or a shared preferences file without platform protection.

## Run the mobile sample

The runnable sample is at `samples/kmp-mobile`. It uses Android API 34 and JDK 17; the sample branch README pins AGP 8.2.2, Kotlin 1.9.22, Ktor 2.3.8, serialization 1.6.2, and coroutines 1.7.3. These sample-specific pins have not yet been synchronized with the root SDK dependency upgrade (AGP 8.13.2, Kotlin 2.4.21, Ktor 3.6.2). Use the versions in the merged sample README once it is reconciled.

For Android, set the Client ID and install from the repository root:

```sh
export SPOTIFY_CLIENT_ID='your-client-id'
./gradlew -p samples/kmp-mobile/androidApp installDebug -PspotifyClientId="$SPOTIFY_CLIENT_ID"
```

Open **Spotify playlist sample**, paste a user token, choose **Create private top-tracks playlist**, and expect a playlist URL. The offline shared test is `./gradlew -p samples/kmp-mobile :shared:jvmTest`.

For iOS, on a Mac with Xcode, run:

```sh
export SPOTIFY_CLIENT_ID='your-client-id'
cd samples/kmp-mobile/iosApp
xcodebuild -project SpotifyMobileSample.xcodeproj \
  -scheme SpotifyMobileSample \
  -destination 'generic/platform=iOS Simulator' \
  SPOTIFY_CLIENT_ID="$SPOTIFY_CLIENT_ID" build
```

Set the `SPOTIFY_CLIENT_ID` user-defined build setting (or local `SpotifyClientId` value) before building. Run the app, paste a token, choose **Create private playlist**, and expect a playlist URL.

## References

- [PKCE flow](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Redirect URI rules](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri)
- [Spotify authorization overview](../guides/authorization.md)
