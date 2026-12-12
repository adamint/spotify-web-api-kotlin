# Testing and documentation builds

## Executed consumers

The `Executed samples` workflow runs Kotlin/JVM and Java apps and a headless browser test against local HTTP
fixtures. See the [samples README](https://github.com/adamint/spotify-web-api-kotlin/blob/main/samples/README.md)
for the commands. These samples use the SDK as a Gradle project dependency; they do not verify published artifacts
or authenticate against Spotify.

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
