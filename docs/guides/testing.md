# Testing and documentation builds

## Executed consumers

The `Executed samples` workflow stages the SDK in a local Maven repository. Kotlin/JVM and Java exercise typed
HTTP calls, Kotlin/JS and Wasm search a paginated catalog and handle empty results and errors, and Android builds
both debug and minified apps. The Kotlin/JS tests use Playwright-managed Chromium; the Wasm sample runs in Chrome.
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

Android targets need an installed Android SDK and accepted SDK licenses. Other multiplatform targets may need
platform-specific toolchains. Credentialed integration tests require a test Spotify app, account, and the scopes the
tests exercise. See [TESTING.md](https://github.com/adamint/spotify-web-api-kotlin/blob/main/TESTING.md#live-tests)
for the local variables and GitHub environment. Keep credentials out of source control.

`./gradlew checkKotlinAbi` compares the JVM, Android, and KLib APIs against the baseline in `api/`, starting with
5.0.0. The full build's `check` also runs it; the `-PfastJvm=true` build does not. After an intentional public API
change, run `./gradlew updateKotlinAbi` on an Apple silicon Mac with the Android SDK and Xcode set up, review the
diff, and commit it with the API change. Linux CI infers ABI changes for targets it can't build; macOS CI compares
the actual Apple KLibs, so it catches changes to Apple-only declarations.

To build the authored docs site and generated API reference:

```shell
python -m pip install -r requirements-docs.txt
python -m zensical build --strict
./gradlew --no-daemon dokkaGeneratePublicationHtml
```

Zensical writes to `build/docs-site`; Dokka writes to `build/dokka`. Docs CI builds both on pull requests and
deploys the combined site to GitHub Pages after a successful build on `main`.
