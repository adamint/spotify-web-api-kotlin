# KMP mobile playlist sample

The Android and iOS entry points share `shared/src/commonMain` playlist logic.
That logic uses an injected Ktor client and the current documented API routes:
`GET /v1/me/top/tracks`, `POST /v1/me/playlists` with `public: false`, and
`POST /v1/playlists/{playlist_id}/items`. The shared JVM tests use
`MockEngine`; no Spotify requests are needed to run them.

## Requirements and Spotify setup

- JDK 17, Android SDK (API 34), Android Gradle Plugin 8.2.2, and Xcode 15 or
  newer for iOS.
- A Spotify Developer application in development mode.
- A user access token with `user-top-read` and `playlist-modify-private`.
- Register this exact redirect URI in the Spotify application:
  `spotify-sample://callback`
- Set `SPOTIFY_CLIENT_ID` in the environment. The Android Gradle property
  `spotifyClientId` and iOS Xcode setting `SPOTIFY_CLIENT_ID` are public client
  configuration, not a client secret. Do not commit credentials.

The platform entry points accept a short-lived access token so the sample can
focus on shared playlist behavior. Obtain it using Authorization Code with
PKCE and the scopes above; do not use a client secret in a mobile application.
The callback handler demonstrates app-link routing and displays the returned
authorization code. Complete the PKCE token exchange in your chosen secure
flow, then paste the access token into the sample. This sample does not store
the token.

### OAuth callback registration

- **Android:** the manifest handles `spotify-sample://callback` through the
  `VIEW` intent filter (`scheme=spotify-sample`, `host=callback`). The activity
  displays callback `code` and `error` query values.
- **iOS:** `Info.plist` registers the `spotify-sample` URL scheme, and SwiftUI's
  `onOpenURL` handler reads the `code` or `error` query value.

## Android

Set the client ID and build/install on an Android device or emulator:

```sh
export SPOTIFY_CLIENT_ID='your-client-id'
./gradlew -p samples/kmp-mobile/androidApp installDebug -PspotifyClientId="$SPOTIFY_CLIENT_ID"
```

Open **Spotify playlist sample**, paste a user token, and select **Create
private top-tracks playlist**. The app displays the created playlist URL. The
Android build and device run are unverified in this cloud environment because
the Android SDK and Google Maven access are unavailable.

## iOS

From a macOS host with Xcode installed:

```sh
export SPOTIFY_CLIENT_ID='your-client-id'
cd samples/kmp-mobile/iosApp
xcodebuild -project SpotifyMobileSample.xcodeproj \
  -scheme SpotifyMobileSample \
  -destination 'generic/platform=iOS Simulator' \
  SPOTIFY_CLIENT_ID="$SPOTIFY_CLIENT_ID" build
open SpotifyMobileSample.xcodeproj
```

Before the Xcode build, set the `SPOTIFY_CLIENT_ID` user-defined build setting
in the project (or update `SpotifyClientId` in the local `Info.plist`).

Run the app in the selected simulator, paste a token, and tap **Create private
playlist**. The sample displays the resulting playlist URL. iOS cannot be
built or run in this Linux environment.

## Offline shared test

```sh
./gradlew -p samples/kmp-mobile :shared:jvmTest
```

This test injects Ktor `MockEngine` responses to verify the shared request flow
without network access. The mobile app builds are separate platform checks.
