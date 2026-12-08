# Browser: sign in and show currently playing

This Kotlin/JS browser sample uses Spotify Authorization Code with PKCE and
displays the current playback through the documented
`GET /v1/me/player/currently-playing` endpoint. A browser bundle cannot safely
hold a client secret; this sample uses only a client ID and a short-lived
user access token in `sessionStorage`.

## Requirements and Spotify setup

- JDK 17 and Node.js 18 or newer.
- A Spotify Developer application in development mode.
- Register this exact redirect URI in the Spotify application:
  `http://127.0.0.1:8080/`
- Set `user-read-currently-playing` as the authorization scope.
- Copy `src/jsMain/resources/config.example.js` to
  `src/jsMain/resources/config.js` and set `window.SPOTIFY_CLIENT_ID` to your
  application's client ID. `config.js` is git-ignored; never put a client
  secret in it.

The sample creates a PKCE verifier and S256 challenge in the browser, verifies
OAuth `state` on return, and exchanges the authorization code without a client
secret. The access token stays in the current browser session.

## Run

From the repository root:

```sh
cp samples/js-browser/src/jsMain/resources/config.example.js samples/js-browser/src/jsMain/resources/config.js
# Edit config.js and replace the example client ID.
./gradlew -p samples/js-browser jsBrowserDevelopmentRun
```

Open `http://127.0.0.1:8080/`, choose **Sign in with Spotify**, approve access,
and return to the page. It displays the track and artist currently playing,
or “Nothing is playing right now.” when Spotify returns no active playback.

## Offline checks and secret scan

```sh
./gradlew -p samples/js-browser jsNodeTest jsBrowserDevelopmentWebpack
! grep -RniE 'client[_-]?secret|SPOTIFY_CLIENT_SECRET' samples/js-browser/build
```

The common `SpotifyPlayer` tests use injected Ktor `MockEngine` responses and
do not make Spotify requests. The bundle contains no client secret. The client
ID is public OAuth configuration; keep all client secrets on a trusted server.
