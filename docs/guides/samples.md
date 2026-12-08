# Sample walkthroughs

These walkthroughs reflect the sample branch `samples/multiplatform-examples` (PR #353). Read the sample README before running; the main SDK dependency upgrade is a separate branch, so its root toolchain versions do not automatically update sample-specific plugin pins.

## Browser JavaScript: PKCE now-playing sample

1. Create or select a Spotify app, copy only the Client ID, and register `http://127.0.0.1:8080/`.
2. Add the signed-in test user to the app allowlist when required. For current Development Mode rules, the app owner also needs Premium.
3. Copy `config.example.js` to `config.js`, set the sample Client ID, and run `./gradlew -p samples/js-browser jsBrowserDevelopmentRun`.
4. Open `http://127.0.0.1:8080/`, choose **Sign in with Spotify**, and approve `user-read-currently-playing`.
5. Expected result: the sample page displays the current track and artist, or “Nothing is playing right now.” if no track is active.

The browser flow uses PKCE; no app secret belongs in `.env`, a public build variable, or source control. For a production URL, use HTTPS and register the production callback separately.

## KMP mobile: Android/iOS shared API

1. Register `spotify-sample://callback` and request `user-top-read playlist-modify-private`.
2. Complete PKCE token exchange in your chosen secure flow; the sample callback handler only displays the code.
3. Install Android with `./gradlew -p samples/kmp-mobile/androidApp installDebug -PspotifyClientId="$SPOTIFY_CLIENT_ID"` or build iOS using the commands in [the KMP quickstart](../quickstarts/kmp-mobile.md).
4. Paste the short-lived token into the app and choose **Create private top-tracks playlist**.
5. Expected result: the sample displays a playlist URL. Offline shared test: `./gradlew -p samples/kmp-mobile :shared:jvmTest`.

The sample-specific plugin pins still use Kotlin 1.9.22/Ktor 2.3.8 and, for Android, AGP 8.2.2. They have not yet been synchronized with the root SDK version upgrade; use the merged sample README for final pins before combining the branches.

## Desktop: local loopback PKCE

1. Register `http://127.0.0.1:8888/callback`; use `127.0.0.1`, not `localhost`.
2. Set `SPOTIFY_CLIENT_ID` and a short-lived PKCE user token as `SPOTIFY_ACCESS_TOKEN`.
3. Run `./gradlew -p samples/desktop runJvm`.
4. Expected result: the sample creates a private playlist from top tracks and prints the Spotify playlist URL. Offline tests: `./gradlew -p samples/desktop jvmTest linuxX64Test`.

Desktop PKCE does not require the Spotify client secret. For the supported targets and engine setup, use the sample project's Gradle configuration.

## Before sharing a sample

Keep examples to one user unless the app has the appropriate Spotify access. Ask for the minimum scopes, explain why the app requests them, use official Spotify login/consent, and comply with Spotify's [Developer Policy](https://developer.spotify.com/policy). The recipes in this guide are implementation sketches, not distribution approval.
