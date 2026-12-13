# Kotlin development setup

Use the Gradle 9.9.3 wrapper with JDK 21. Install JDK 17 for the JVM toolchain.
The build uses Kotlin 2.5.0 and AGP 9.5.3 with the `com.android.kotlin.multiplatform.library` plugin.

## IDE

- **VS Code:** install the official JetBrains Kotlin Language Server extension (`JetBrains.kotlin-server`) and the
  Java/Gradle extensions.
- **Android:** Android Studio includes Kotlin support. Install the Android SDK from its setup wizard if you plan to
  build Android targets.
- **Other Kotlin Multiplatform targets:** install the platform toolchains you intend to build; the CI matrix is the
  reference for supported targets.

## JDK 21 and 17

Install both JDKs. Check that Java 21 is selected before running Gradle:

```shell
java -version
```

On macOS, if JDK 21 is registered with `java_home`, select it in the current shell:

```shell
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
```

For Homebrew's `openjdk@21` formula, use:

```shell
export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
```

## Verify the checkout

```shell
./gradlew -PfastJvm=true fastTest
```

This runs the credential-free JVM regressions. Android tasks additionally require the Android SDK and its accepted
licenses; other multiplatform targets may require their platform toolchains.

Keep the Gradle daemon enabled for local iteration; `--no-daemon` is useful in CI but adds a fresh JVM startup to local
commands. The fast JVM build does not configure Android or the sample projects.
It compiles only the selected regression/contract suites; use the full build without `-PfastJvm=true` for other tests.

After SDK installation, set `ANDROID_HOME` or add `sdk.dir=/absolute/path/to/Android/sdk` to the ignored
`local.properties` file. Do not commit machine-specific paths.

## Android PKCE

The Android artifact supports API 23 and later. For API 23–25, see Android's
[core library desugaring guide](https://developer.android.com/studio/write/java8-support#library-desugaring).

1. Register your app and its exact redirect URI in the [Spotify Dashboard](https://developer.spotify.com/dashboard).
   The [Android sample](https://github.com/adamint/spotify-web-api-kotlin/tree/main/samples/android-pkce) uses
   `spotify-api-kotlin-sample://callback`. Use an app-specific scheme in your own Android app. For a local loopback
   callback, use `http://127.0.0.1:PORT`, not `localhost`. Don't put a client secret in an Android app.
2. Extend `AbstractSpotifyPkceLoginActivity`. Set `clientId`, `redirectUri`, and only the scopes you need. Declare the
   activity with `android:exported="true"`, `android:launchMode="singleTop"`, an AppCompat theme, and a browsable
   `VIEW` intent filter matching your URI. Add a direct AppCompat dependency.
3. Remove `com.spotify.sdk.android.auth.browser.RedirectUriReceiverActivity` with `tools:node="remove"` in your manifest
   if you don't use the legacy SDK's login activity. Spotify Android Auth 5.0.0 still declares that receiver;
   this SDK's PKCE flow uses your own callback activity instead. Use the
   [sample manifest](https://github.com/adamint/spotify-web-api-kotlin/blob/main/samples/android-pkce/src/main/AndroidManifest.xml)
   as a reference.
4. Start login with `startSpotifyClientPkceLoginActivity(YourLoginActivity::class.java)`. Handle both `onSuccess` and
   `onFailure`. Use one `SpotifyDefaultCredentialStore` per app; call `setSpotifyApi(api)` to save credentials and
   `getSpotifyClientPkceApi()` to restore them. Restart login if refresh requires reauthorization.

The sample uses the restored session for profile, paged saved tracks, top artists, playlists, track search, and
playback controls. Its profile screen can force a refresh and show the expiry the SDK saved. See
[Testing](testing.md#android-device-tests) to run the SDK tests and exercise the minified sample without Spotify credentials.

Spotify removed Implicit Grant on November 27, 2025. To move existing implicit-grant logins to PKCE, see the
[migration guide](migration.md#moving-off-implicit-grant-in-500).

For playback through the installed Spotify app, use the separate
[Spotify App Remote SDK](https://developer.spotify.com/documentation/android/tutorials/getting-started).

### Spotify device broadcasts

Android 8+ limits manifest-registered implicit broadcasts. Register an `AbstractSpotifyBroadcastReceiver` at runtime
with `registerSpotifyBroadcastReceiver` and unregister it when no longer needed. The sample registers for Spotify's
metadata, playback state, and queue actions while its activity is started, and shows the latest received values in
**Now playing (broadcasts)**.

Enable **Device Broadcast Status** in Spotify Settings and start playback on the same Android device. Treat these
broadcasts as display data: other apps can send the same actions. The [release smoke](testing.md#android-device-tests)
checks all three actions with adb without installing Spotify.

## Execute the samples

From the repository root, run the JVM consumer:

```shell
./gradlew -PfastJvm=true -PincludeSamples=true :samples:desktop:run
```

Build the browser consumer, then serve it locally:

```shell
./gradlew -PincludeSamples=true :samples:js-browser:jsBrowserDevelopmentExecutableDistribution
python3 samples/serve.py
```

Open <http://127.0.0.1:8765> in a fresh tab and search for `sample`, or load a second page of saved tracks or playlists.
Both browser samples make real HTTP requests to local fixtures without a Spotify account. See the
[samples README](https://github.com/adamint/spotify-web-api-kotlin/blob/main/samples/README.md) for headless execution.

To sign in with a real account, register `http://127.0.0.1:8765/callback` in your Spotify app settings. With
`python3 samples/serve.py` running, open `http://127.0.0.1:8765/?clientId=YOUR_CLIENT_ID` and click **Sign in with Spotify**.
The same flow works in the Wasm sample; see the [Wasm build and serve commands](https://github.com/adamint/spotify-web-api-kotlin/blob/main/samples/README.md#browser-wasm).

Both samples use PKCE and need no client secret. After sign-in the whole dashboard uses your Spotify account,
including catalog search. The SDK refreshes the token when it expires. **Sign out** clears the local session.

On iOS, the [SwiftUI sample](https://github.com/adamint/spotify-web-api-kotlin/blob/main/samples/README.md#ios-swiftui)
links the staged SDK through a Kotlin XCFramework. It opens Spotify PKCE sign-in with `ASWebAuthenticationSession`
and uses Keychain to restore the session. Browse your profile, saved tracks, top artists, and playlists, search the
catalog, or control playback on an active Spotify device. The unit and UI tests run without a Spotify account.
