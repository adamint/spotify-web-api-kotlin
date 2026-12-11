# Testing and documentation builds

## Executed consumers

The `Executed samples` workflow runs a JVM consumer and a headless browser button interaction against local HTTP
fixtures. Run them locally using `samples/README.md`. These checks exercise the SDK as a project dependency; they do
not use private SDK test hooks and do not claim live Spotify validation. and documentation builds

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
python -m mkdocs build --strict
./gradlew --no-daemon dokkaGeneratePublicationHtml
```

MkDocs writes to `build/docs-site`; Dokka writes to `build/dokka`.
