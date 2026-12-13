# Testing and documentation builds

## Executed consumers

The `Executed samples` workflow stages the SDK in a local Maven repository. Kotlin/JVM and Java exercise typed
HTTP calls, Kotlin/JS and Wasm search a paginated catalog and handle empty results and errors, and Android builds
both debug and minified apps. The Kotlin/JS tests use Playwright-managed Chromium; the Wasm sample runs in Chrome.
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

To build the authored docs site and generated API reference:

```shell
python -m pip install -r requirements-docs.txt
python -m zensical build --strict
./gradlew --no-daemon dokkaGeneratePublicationHtml
```

Zensical writes to `build/docs-site`; Dokka writes to `build/dokka`. Docs CI builds both on pull requests and
deploys the combined site to GitHub Pages after a successful build on `main`.
