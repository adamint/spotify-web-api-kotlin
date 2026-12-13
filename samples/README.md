# Run the SDK as a consumer

The sample workflow runs against the SDK staged in a local Maven repository. For local iteration, JVM, Java,
Kotlin/JS, and Android can also use a Gradle project dependency. The offline checks make real HTTP requests
to local fixtures without a real Spotify token.

Run the Gradle wrapper with JDK 21 and install JDK 17 for the build toolchain.
The full Gradle build, including the Java and browser commands below, also configures the Android target.
Install Android API 36 and build-tools 36.0.0 and set `ANDROID_HOME` or `sdk.dir` in the ignored `local.properties` file.

## JVM

From the repository root:

```shell
./gradlew -PfastJvm=true -PincludeSamples=true :samples:desktop:run
```

The sample starts its own loopback HTTP server, checks the authorization header, decodes an artist twice, and asserts
that SDK caching reduces the two calls to one HTTP request. A failing assertion fails the process.

## Java

From the repository root:

```shell
./gradlew -PincludeSamples=true :samples:java:run
```

The sample calls a Kotlin suspend API through `SpotifyContinuation`. A loopback HTTP server checks the
`Authorization` header and returns the checked-in artist fixture. The sample checks that the SDK decodes it into
an `Artist` with the expected ID and name. It uses a dummy token, not Spotify credentials.

## Browser

```shell
./gradlew -PincludeSamples=true :samples:js-browser:jsBrowserDevelopmentExecutableDistribution
python3 samples/serve.py
```

Open <http://127.0.0.1:8765> in a fresh tab to try the fixture without credentials. You can load a second page of
saved tracks and playlists, search for `sample`, and force a token refresh. Try `no results` and `unavailable` to
see the search empty and error states. Playback buttons show what happens when there's no active device. The server
binds only to loopback, and the fixture accepts only its dummy tokens. Stop it with Ctrl+C.

To try a real login in either browser sample:

1. Register `http://127.0.0.1:8765/callback` as a redirect URI in your Spotify app settings. Use `127.0.0.1`, not `localhost`.
2. Build and serve the sample as shown here or in [Browser Wasm](#browser-wasm).
3. Open `http://127.0.0.1:8765/?clientId=YOUR_CLIENT_ID` and click **Sign in with Spotify**. You don't need a client secret.

Once signed in, everything comes from Spotify: your profile and avatar, saved tracks, top artists, playlists,
search, and now playing. **Load more** follows Spotify's next-page URL. To use play, pause, or next, you'll need
Spotify Premium and an active device. Open Spotify and start playing on that device first.

The access token, expiry, and refresh token stay in this tab's session storage. The SDK refreshes the token when it
expires, and **Force token refresh** lets you see the new expiry without waiting. If Spotify rejects the refresh
token, sign in again. **Sign out** clears the local tokens; it doesn't revoke access in your Spotify account.

With the same server running, verify those interactions in headless Chromium:

```shell
./gradlew -PincludeSamples=true :samples:js-browser:jsBrowserTest
npm exec --yes --package=@playwright/cli@0.1.25 -- bash samples/js-browser/run.sh
```

The script uses Chrome. Gradle downloads Playwright's Chromium for the Kotlin tests on the first run. On Linux, install the
[Playwright system dependencies](https://playwright.dev/docs/browsers#install-system-dependencies) if Chromium cannot start.

## Android PKCE

Build and install the app on an Android device or emulator:

```shell
./gradlew -PincludeSamples=true :samples:android-pkce:installDebug
adb shell am start -n com.adamratzman.spotify.samples.pkce/.MainActivity
adb shell am start -W -a android.intent.action.VIEW -c android.intent.category.BROWSABLE \
  -d 'spotify-api-kotlin-sample://callback?error=access_denied'
adb logcat -d -s SpotifyPkceSample:I
```

The callback should open `CallbackActivity` and log `Spotify sign-in did not complete`. This checks the merged
manifest and callback delivery without authenticating. For real login, register `spotify-api-kotlin-sample://callback`
in your Spotify app settings and rebuild with `-PspotifySampleClientId=<client-id>`, then tap **Sign in with Spotify**.
After login, try **Profile**, **Saved** (including **Load more**), **Top artists**, **Playlists**, and track **Search**.
**Player** reads what's playing and lets you play, pause, or skip. Start playback on an active Spotify device first;
playback controls need Premium. **Broadcasts** opens **Now playing (broadcasts)** with the last track, playback
position, and queue change. Enable **Device Broadcast Status** in Spotify Settings and start playback on this device.
The sample registers its receiver at runtime because Android 8+ limits manifest-registered implicit broadcasts.
**Force token refresh** on the profile screen saves the refreshed token and
shows its expiry. Signing in again returns you to the profile and resets saved-track pagination. **Sign out** only
clears the local session. If you used the older profile-only sample, sign in again
to grant the additional scopes.
See the [Android guide](../docs/guides/kotlin-development.md#android-pkce) for the manifest setup, including how to remove the unused
legacy receiver in a PKCE-only app.

To try the screens without a Spotify account, run `python3 samples/android-pkce/fixture_server.py`, then `adb reverse tcp:8765 tcp:8765`.
The debug app built **without** a client ID opens the fixture profile. Remove the bridge with
`adb reverse --remove tcp:8765` when done.

On a booted API 36 emulator, run the SDK device tests and the release smoke from the repo root:

```shell
./gradlew connectedAndroidDeviceTest
python3 samples/android-pkce/smoke.py
```

The smoke starts its own fixture and adb bridge. It installs the R8-minified release as
`com.adamratzman.spotify.samples.pkce.smoke`, navigates the screens, and checks the displayed results. It doesn't
replace the signed-in debug app or use its port 8765 bridge.
The script also simulates the return from a successful sign-in, sends the three Spotify broadcast actions with adb,
and checks the UI. It doesn't need the Spotify app or a Spotify account.

## Browser Wasm

This standalone app resolves the SDK only from a local Maven repository. It runs the same dashboard and fixture
checks as the JS app. Playback uses the Web API, not the Kotlin/JS playback wrapper.

With Chrome installed, stage the SDK and run the same check as CI:

```shell
export SPOTIFY_API_PUBLISH_VERSION=0.0.0-ci
sdk_repository="$PWD/build/staged-wasm-maven"
./gradlew "-Dmaven.repo.local=$sdk_repository" \
  publishKotlinMultiplatformPublicationToMavenLocal publishWasmJsPublicationToMavenLocal
./gradlew -p samples/wasm-browser "-PsdkRepository=$sdk_repository" \
  "-PsdkVersion=$SPOTIFY_API_PUBLISH_VERSION" wasmJsDevelopmentExecutableCompileSync
npm exec --yes --package=@playwright/cli@0.1.25 -- bash samples/wasm-browser/run.sh
```

For manual Wasm sign-in, run this after the build instead of the headless check:

```shell
bundle=samples/wasm-browser/build/compileSync/wasmJs/main/developmentExecutable/kotlin
cp samples/wasm-browser/index.html "$bundle/index.html"
python3 samples/serve.py --directory "$bundle"
```

Use the same redirect URI and `?clientId=` URL as the JS sample. Stop the other sample server first if it's running.

## Native

The standalone Native sample resolves the SDK only from a local Maven repository. It sends a playlist edit and
removal over real loopback HTTP. The fixture checks authorization and both JSON bodies, and the sample checks the
returned snapshot. No Spotify credentials are needed.

On Linux x64, stage the SDK and run the sample:

```shell
export SPOTIFY_API_PUBLISH_VERSION=0.0.0-ci
sdk_repository="$PWD/build/staged-native-maven"
./gradlew "-Dmaven.repo.local=$sdk_repository" \
  publishKotlinMultiplatformPublicationToMavenLocal publishLinuxX64PublicationToMavenLocal
python3 samples/native/run_with_fixture.py \
  ./gradlew --rerun-tasks -p samples/native linuxX64Test \
  "-PsdkRepository=$sdk_repository" "-PsdkVersion=$SPOTIFY_API_PUBLISH_VERSION"
```

CI stages and runs the same consumer on Windows x64 and the Apple silicon iOS simulator. A skipped test fails the
sample check if it never sends the expected requests.

## iOS SwiftUI

On a Mac with Xcode and an iOS 17 or newer simulator installed, stage the SDK and build the sample's XCFramework
from the repository root. SDK publication also needs the Android SDK configured as described above.

```shell
sdk_repository="$PWD/build/staged-ios-maven"
./gradlew "-Dmaven.repo.local=$sdk_repository" \
  publishKotlinMultiplatformPublicationToMavenLocal publishIosArm64PublicationToMavenLocal \
  publishIosSimulatorArm64PublicationToMavenLocal publishIosX64PublicationToMavenLocal
./gradlew -p samples/ios-swiftui :shared:assembleSpotifySampleDebugXCFramework
```

The sample defaults to that repository and the SDK's `0.0.0.SNAPSHOT` version. To use another staging directory or
version, set `-Dmaven.repo.local` and `SPOTIFY_API_PUBLISH_VERSION` when publishing, then pass `-PsdkRepository`
and `-PsdkVersion` to the sample build. Rebuild the XCFramework after changing the Kotlin facade or staged SDK.

Open `samples/ios-swiftui/SpotifySample.xcodeproj` and run the **SpotifySample** scheme on a simulator.
For real login, copy `samples/ios-swiftui/Local.xcconfig.example` to `samples/ios-swiftui/Local.xcconfig` and
set `SPOTIFY_CLIENT_ID`. Register `spotify-api-kotlin-sample://callback` in the Spotify app settings. No client
secret is needed.

- **Profile** shows your account and token expiry. **Force token refresh** updates the expiry.
- **Library** shows saved tracks, top artists, and playlists. **Load more** follows the SDK's next-page link.
- **Search** finds catalog tracks. **Player** shows what's playing and lets you play, pause, or skip on an active
  Spotify device. Playback controls require Spotify Premium; this app doesn't stream audio itself.

The app keeps the access token, refresh token, expiry, and granted scopes in the device-only iOS Keychain,
under the configured Spotify client ID. Changing the client ID won't restore a session from another app.
If you used an older build that didn't store sessions per client ID, sign in again.
It restores the token at launch, saves refreshed tokens, and asks you to sign in again if Spotify rejects
the refresh grant. **Sign out** deletes the local session; it doesn't revoke access in your Spotify account.

### Run it offline

The loopback fixture covers the same screens without a Spotify account. Start `python3 samples/fixtures/ios.py`
and add `-spotify-fixture` to the scheme's run arguments. Tap **Sign in to fixture**, then try searching for
`offline`. Fixture mode uses a separate Keychain entry. To use a different port, pass `--port` to the server and
set `SPOTIFY_FIXTURE_PORT` in the scheme's run environment. To try an error, sign out and set
`SPOTIFY_FIXTURE_GRANT` to `fixture-revoked`, `fixture-no-device`, or `fixture-no-premium`.

Run the XCTest and XCUITest targets against a fresh fixture server:

```shell
xcrun simctl list devices available
python3 samples/fixtures/ios.py -- xcodebuild test \
  -project samples/ios-swiftui/SpotifySample.xcodeproj -scheme SpotifySample \
  -destination 'platform=iOS Simulator,id=<simulator-udid>' -parallel-testing-enabled NO \
  -derivedDataPath samples/ios-swiftui/build/Xcode
```

The unit tests cover PKCE callbacks, saved-track pagination, refresh persistence, invalid grants, and player
commands. The UI tests walk all the screens, check refresh, restore, and sign-out, and verify the revoked-session message.
The facade treats a confirmed `204 No Content` as success if the Native SDK's player write path expects a body.
To test the optimized build, assemble the Release XCFramework and run the UI tests with `-configuration Release`:

```shell
./gradlew -p samples/ios-swiftui :shared:assembleSpotifySampleReleaseXCFramework
python3 samples/fixtures/ios.py -- xcodebuild test \
  -project samples/ios-swiftui/SpotifySample.xcodeproj -scheme SpotifySample -configuration Release \
  -only-testing:SpotifySampleUITests \
  -destination 'platform=iOS Simulator,id=<simulator-udid>' -parallel-testing-enabled NO \
  -derivedDataPath samples/ios-swiftui/build/Xcode
```

## Use the staged SDK in the other samples

```shell
export SPOTIFY_API_PUBLISH_VERSION=0.0.0-ci
sdk_repository="$PWD/build/staged-sample-maven"
./gradlew "-Dmaven.repo.local=$sdk_repository" \
  publishKotlinMultiplatformPublicationToMavenLocal publishJvmPublicationToMavenLocal \
  publishAndroidPublicationToMavenLocal publishJsPublicationToMavenLocal
./gradlew -PincludeSamples=true "-PsdkRepository=$sdk_repository" \
  "-PsdkVersion=$SPOTIFY_API_PUBLISH_VERSION" :samples:desktop:run :samples:java:run \
  :samples:android-pkce:assembleDebug
```

Add `:samples:js-browser:jsBrowserDevelopmentExecutableDistribution` and `:samples:js-browser:jsBrowserTest`
to build and test the JS app against its staged variant. With the fixture running, use the browser runner above
to walk through the dashboard.
Provide both staging properties; a missing SDK artifact fails resolution instead of falling back to the project.

## Performance check

```shell
./gradlew -PfastJvm=true -PincludeSamples=true :samples:desktop:run --args=--benchmark
```

This warms the request builder, then reports the median of five 10,000-operation batches with 64 original headers and
32 overrides. It measures local request construction, not Spotify latency or end-to-end throughput. There is deliberately
no machine-dependent timing assertion.

On one local macOS/JDK 17 run, the header-merge change reduced the median from 21,096 to 13,393 ns/op with this workload.
The fast build's test-compilation task dropped from 1.513s to 0.522s with the 19 tests selected at the time.
Both compilation profiles used `--rerun-tasks --no-build-cache --profile`. Fast CI now runs all offline API suites,
so those timings are not a baseline for the current suite.

Normal SDK builds do not configure the samples. The integrated samples need `-PincludeSamples=true`;
the Wasm, Native, and iOS SwiftUI samples have their own Gradle builds.

## What this proves

The offline runs cover staged artifacts, JVM and browser HTTP, pagination, typed responses, the Java continuation
callback, JVM response caching, Android profile and PKCE callback delivery, Native playlist writes, and SwiftUI
PKCE, session, library, search, and player flows. The browser dashboard checks also walk both paged lists, token
refresh and rejection, and playback errors. These checks mock Spotify, so they don't prove live authentication,
scopes, quota/tier access, playback, or release publication.
