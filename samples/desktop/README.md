# Desktop: private top-tracks playlist

This Kotlin Multiplatform command-line sample targets the JVM and Linux x64
Kotlin/Native. It reads a user's top tracks and creates a **private** playlist
using Spotify's documented Web API endpoints. Requests are made through an
injected Ktor `HttpClient`; the common tests use Ktor `MockEngine` and never
contact Spotify.

## Requirements and Spotify setup

- JDK 17 (the Gradle/Kotlin toolchain used by this sample).
- A Spotify Developer application in development mode.
- A user access token with `user-top-read` and `playlist-modify-private`.
- Register this exact redirect URI in the Spotify application:
  `http://127.0.0.1:8888/callback`
- Use Authorization Code with PKCE; do not create or distribute a client
  secret for this desktop application. Set `SPOTIFY_CLIENT_ID` in the
  environment or local configuration used by your PKCE token flow. The sample
  itself takes the resulting access token from `SPOTIFY_ACCESS_TOKEN` and does
  not persist it. Never commit credentials.

The sample uses the current documented API routes: `GET /v1/me/top/tracks`,
`POST /v1/me/playlists` with `public: false`, then
`POST /v1/playlists/{playlist_id}/items`. It does not call undocumented
fallback routes.

## Run on the JVM

From the repository root, with JDK 17 selected:

```sh
export SPOTIFY_CLIENT_ID='your-client-id'
export SPOTIFY_ACCESS_TOKEN='short-lived-user-access-token'
./gradlew -p samples/desktop runJvm
```

The sample prints a Spotify playlist URL after creating it. `SPOTIFY_PLAYLIST_NAME`
optionally overrides the default `My top tracks`.

## Build and run on Linux x64 Native

Kotlin/Native requires its Linux compiler distribution; Gradle downloads it on
the first build.

```sh
export SPOTIFY_CLIENT_ID='your-client-id'
export SPOTIFY_ACCESS_TOKEN='short-lived-user-access-token'
./gradlew -p samples/desktop linuxX64Test
./gradlew -p samples/desktop linuxX64Run
```

The test uses a mock engine and runs offline. The executable makes live Spotify
requests and needs a valid access token.

## Offline verification

```sh
./gradlew -p samples/desktop jvmTest linuxX64Test
```

Both test tasks exercise the same common playlist logic with an injected Ktor
`MockEngine`. They assert the current route sequence without accessing the
network or Spotify.
