# Testing and documentation builds

## Executed consumers

The `Executed samples` workflow stages the SDK in a local Maven repository. Kotlin/JVM and Java exercise typed
HTTP calls, Kotlin/JS and Wasm search a paginated catalog and handle empty results and errors, and Android builds
both debug and minified apps. A separate Android job runs the SDK device tests and the minified sample on API 36.
The Kotlin/JS tests use Playwright-managed Chromium; the Wasm sample runs in Chrome.
The SwiftUI sample links a staged Kotlin XCFramework and runs XCTest and XCUITest against a loopback fixture
on an iOS simulator.
Multiplatform CI runs a staged Native playlist consumer on Windows x64 and the Apple silicon iOS simulator.

See the [samples README](https://github.com/adamint/spotify-web-api-kotlin/blob/main/samples/README.md) for
the commands. These checks do not log in to Spotify or verify publication to Maven Central.

Use the Gradle wrapper with JDK 21 and install JDK 17 for the build toolchain. The fast JVM suite and API contract tests
do not need Spotify credentials:

```shell
./gradlew -PfastJvm=true fastTest
./gradlew -PfastJvm=true jvmTest --tests 'com.adamratzman.spotify.SpotifyApiContractRegressionTest'
```

For Android, install SDK 36 and build-tools 36.0.0 and accept the SDK licenses. Run Android unit tests with
`./gradlew testAndroidHostTest`. CI compiles but cannot run `iosX64` tests on Kotlin 2.5.
Credentialed integration tests require a test Spotify app, account, and the scopes the
tests exercise. See [TESTING.md](https://github.com/adamint/spotify-web-api-kotlin/blob/main/TESTING.md#live-tests)
for the local variables and GitHub environment. Keep credentials out of source control.

`./gradlew checkKotlinAbi` compares the JVM, Android, and KLib APIs against the baseline in `api/`, starting with
5.0.0. The full build's `check` also runs it; the `-PfastJvm=true` build does not. After an intentional public API
change, run `./gradlew updateKotlinAbi` on an Apple silicon Mac with the Android SDK and Xcode set up, review the
diff, and commit it with the API change. Linux CI infers ABI changes for targets it can't build; macOS CI compares
the actual Apple KLibs, so it catches changes to Apple-only declarations.

## Android device tests

Boot an API 36 emulator, set `ANDROID_HOME` to your SDK, and check that `adb devices` lists the emulator. Run:

```shell
./gradlew connectedAndroidDeviceTest
python3 samples/android-pkce/smoke.py
```

The SDK suite in `src/androidDeviceTest` uses Android Keystore, a loopback OAuth server, real callback activities,
and Android broadcasts. Pressing Back during a pending PKCE exchange finishes the activity without either callback.
Gradle writes the JUnit XML under `build/outputs/androidTest-results/connected/`. The release smoke installs a
separate `.smoke` app and drives the sample's UI against `samples/android-pkce/fixture_server.py`. Neither needs Spotify credentials.
The [samples README](https://github.com/adamint/spotify-web-api-kotlin/blob/main/samples/README.md#android-pkce)
lists the screens and the debug-only fixture setup.

## Documentation builds

To build the authored docs site and generated API reference:

```shell
python -m pip install -r requirements-docs.txt
python -m zensical build --strict
./gradlew --no-daemon dokkaGeneratePublicationHtml
```

Zensical writes to `build/docs-site`; Dokka writes to `build/dokka`. Docs CI builds both on pull requests and
deploys the combined site to GitHub Pages after a successful build on `main`.
