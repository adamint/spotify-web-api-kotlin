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

The full multiplatform build needs Google Maven and platform toolchains. For Android, install SDK 36, accept its
licenses, and set `ANDROID_HOME`. Run the focused Android PKCE tests without Spotify credentials:

```shell
./gradlew testAndroidHostTest --tests '*Pkce*'
```

## Live tests

To run credentialed integration tests, create your own Spotify app in the
[Spotify Developer Dashboard](https://developer.spotify.com/dashboard). Keep its credentials in environment variables,
not source control.

Set `SPOTIFY_CLIENT_ID` and `SPOTIFY_CLIENT_SECRET` for public endpoint tests. User endpoint tests also need
`SPOTIFY_REFRESH_TOKEN` in the refresh-token harness. Store these three secrets in the `live-tests` GitHub environment
for the live workflow.

On checkouts still using `CI Client Test Workflow`, the legacy harness reads `SPOTIFY_TOKEN_STRING` (serialized token)
and `SPOTIFY_REDIRECT_URI` instead of `SPOTIFY_REFRESH_TOKEN`; that workflow uses the `release` environment until migrated.
For a loopback redirect, use `http://127.0.0.1:PORT`, not `localhost`.

To specifically run player tests, you must include the `SPOTIFY_ENABLE_PLAYER_TESTS`=true environment variable.

Some tests may fail if the Spotify app has not granted all required scopes. Use a test account and grant only the
scopes those tests need.

Use the wrapper for focused targets, for example `./gradlew jvmTest` or `./gradlew iosSimulatorArm64Test`.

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