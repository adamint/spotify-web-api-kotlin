# Testing

Use the Gradle wrapper with JDK 21, and install JDK 17 for the build toolchain. On macOS with
Homebrew's `openjdk@21`, set `JAVA_HOME` for the current shell:

```shell
export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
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

The full multiplatform build needs Google Maven and platform toolchains. For Android, install SDK 36 and build-tools
36.0.0, accept the SDK licenses, and set `ANDROID_HOME`. Run the focused Android PKCE tests without Spotify credentials:

```shell
./gradlew testAndroidHostTest --tests '*Pkce*'
```

On macOS with Xcode, run `./gradlew iosSimulatorArm64Test` on Apple silicon. Kotlin 2.5 cannot run `iosX64` tests.
CI compiles them with `compileTestKotlinIosX64` and still checks the published variant.

## Live tests

To run credentialed integration tests, create your own Spotify app in the
[Spotify Developer Dashboard](https://developer.spotify.com/dashboard). Keep its credentials in environment variables,
not source control.

Set `SPOTIFY_CLIENT_ID` and `SPOTIFY_CLIENT_SECRET` for public endpoint tests. Add `SPOTIFY_REFRESH_TOKEN` from
the confidential Authorization Code flow for user endpoint tests. The harness also accepts `SPOTIFY_TOKEN_STRING`
and uses it first if set. If you set `SPOTIFY_REDIRECT_URI` to a loopback URL, use `http://127.0.0.1:PORT`.
Store secrets for the `Live Spotify tests` workflow in the `live-tests` GitHub environment. The workflow runs
JVM and Android tests.

Set `SPOTIFY_ENABLE_PLAYER_TESTS=true` to run live player tests locally.

Some tests may fail if the Spotify app has not granted all required scopes. Use a test account and grant only the
scopes those tests need.

Use `./gradlew jvmTest` or `./gradlew testAndroidHostTest` to run the live harness locally.

To log HTTP requests locally, set `SPOTIFY_LOG_HTTP=true`. Don't share logs containing credentials.

## Publication and docs checks

On macOS with Xcode and the Android SDK installed, stage every Maven publication locally. Signing is not required:

```shell
SPOTIFY_API_PUBLISH_VERSION=0.0.0-local ./gradlew --no-daemon nmcpPublishAggregationToValidationRepository
```

In a separate Gradle app, point a Maven repository at this checkout's `build/nmcp-validation` and depend on
version `0.0.0-local`.

To build the API reference and authored docs site, run:

```shell
./gradlew --no-daemon dokkaGeneratePublicationHtml
python -m pip install -r requirements-docs.txt
python -m zensical build --strict
```

Dokka writes to `build/dokka` and Zensical writes to `build/docs-site`. Docs CI builds both on pull requests
and deploys to GitHub Pages after a successful build on `main`.