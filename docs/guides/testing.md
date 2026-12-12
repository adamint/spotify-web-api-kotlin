# Testing and documentation builds

## Executed consumers

The `Executed samples` workflow stages the SDK in a local Maven repository. Kotlin/JVM and Java exercise typed
HTTP calls, Kotlin/JS and Wasm search a paginated catalog and handle empty results and errors, and Android builds
both debug and minified apps. The Kotlin/JS tests use Playwright-managed Chromium; the Wasm sample runs in Chrome.
Multiplatform CI runs a staged Native playlist consumer on Windows x64 and the Intel iOS simulator.

See the [samples README](https://github.com/adamint/spotify-web-api-kotlin/blob/main/samples/README.md) for
the commands. These checks do not log in to Spotify or verify publication to Maven Central.

Use JDK 17 and the Gradle wrapper. The fast JVM suite and API contract tests do not need Spotify credentials:

```shell
./gradlew --no-daemon -PfastJvm=true fastTest
./gradlew --no-daemon -PfastJvm=true jvmTest --tests 'com.adamratzman.spotify.SpotifyApiContractRegressionTest'
```

Android targets need an installed Android SDK and accepted SDK licenses. Other multiplatform targets may need
platform-specific toolchains. Credentialed integration tests require a test Spotify app, account, and the scopes the
tests exercise; keep credentials in environment variables and out of source control.

To build the authored docs site and generated API reference:

```shell
python -m pip install -r requirements-docs.txt
python -m zensical build --strict
./gradlew --no-daemon dokkaGeneratePublicationHtml
```

Zensical writes to `build/docs-site`; Dokka writes to `build/dokka`. Docs CI builds both on pull requests and
deploys the combined site to GitHub Pages after a successful build on `main`.
