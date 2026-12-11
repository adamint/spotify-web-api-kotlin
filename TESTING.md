# Testing

Use the Gradle wrapper; a global Gradle installation is not needed. The project is tested with JDK 17. On macOS with
Homebrew's `openjdk@17`, set `JAVA_HOME` for the current shell:

```shell
export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
```

Run the credential-free JVM regression suite without configuring Android or Spotify credentials:

```shell
./gradlew -PfastJvm=true fastTest
```

The API contract tests also run offline:

```shell
./gradlew --no-daemon -PfastJvm=true jvmTest --tests 'com.adamratzman.spotify.SpotifyApiContractRegressionTest'
```

Keep the Gradle daemon enabled for local iteration; `--no-daemon` adds a new JVM startup to each invocation.
For actual JVM and browser consumers with local HTTP fixtures, see [the executed samples](samples/README.md).

`-PfastJvm=true` compiles only the fast regressions, API contract tests, and selected offline API tests, not the
credentialed integration suites.
Use the full build without that property to select other tests.

The full multiplatform build needs Google Maven and platform toolchains. Android tasks also need the Android SDK and
accepted Android SDK licenses. CI compiles each supported target and runs `OfflineSmokeTest`; the older integration
suite still requires Spotify credentials.

We use the multiplatform kotlin.test framework to run tests.

To run credentialed integration tests, create your own Spotify app in the
[Spotify Developer Dashboard](https://developer.spotify.com/dashboard). Keep its credentials in environment variables,
not source control.

To run **only** public endpoint tests, you only need `SPOTIFY_CLIENT_ID` and `SPOTIFY_CLIENT_SECRET` as environment variables.

To additionally run **all** private (client) endpoint tests, you need a valid Spotify application, redirect uri, and token string.
The additional environment variables you will need to add are `SPOTIFY_REDIRECT_URI` and `SPOTIFY_TOKEN_STRING`.

To specifically run player tests, you must include the `SPOTIFY_ENABLE_PLAYER_TESTS`=true environment variable.

Some tests may fail if the Spotify app has not granted all required scopes. Use a test account and grant only the
scopes those tests need.

Use the wrapper for focused targets, for example `./gradlew jvmTest` or `./gradlew macosX64Test`.

To output all http requests to the console, set the `SPOTIFY_LOG_HTTP`=true environment variable.

To build the maven artifact locally, you will need to follow these steps:
- Create `gradle.properties` if it doesn't exist already.
- Follow [this guide](https://gist.github.com/phit/bd3c6d156a2fa5f3b1bc15fa94b3256c). Instead of `.gpg` extension, use `.kbx` for your secring.
- Run `./gradlew publishToMavenLocal`

You can use this artifact to test locally by adding the `mavenLocal()` repository in any local gradle project.

To build the API reference and authored docs site, run:

```shell
./gradlew --no-daemon dokkaGeneratePublicationHtml
python -m pip install -r requirements-docs.txt
python -m mkdocs build --strict
```

Dokka output is written to `build/dokka`; the authored site is written to `build/docs-site`.