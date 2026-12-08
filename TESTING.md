# Testing

The default development check is an offline, credential-free JVM regression suite:

```shell
./gradlew -PfastJvm=true fastTest
```

It uses a JVM-only build configuration, so it does not resolve Android plugins or require Google Maven.
It uses a Ktor mock engine and never contacts Spotify. Run the broader target suite locally
with `./gradlew jvmTest`; the full multiplatform matrix also runs separately in CI.

Live integration tests require a Spotify application from the
[developer dashboard](https://developer.spotify.com/dashboard/applications). Public endpoint
tests need `SPOTIFY_CLIENT_ID` and `SPOTIFY_CLIENT_SECRET`. Client endpoint tests additionally
need `SPOTIFY_REDIRECT_URI` and `SPOTIFY_TOKEN_STRING`; player tests require
`SPOTIFY_ENABLE_PLAYER_TESTS=true`. Live tests can fail when the token is missing required scopes
or the Spotify account cannot access an endpoint.

To output HTTP requests to the console, set `SPOTIFY_LOG_HTTP=true`.

To build the Maven artifact locally, create `gradle.properties`, follow
[this guide](https://gist.github.com/phit/bd3c6d156a2fa5f3b1bc15fa94b3256c) (using `.kbx`
instead of `.gpg` for the secring), then run `./gradlew publishToMavenLocal`.

To build docs, run `./gradlew dokkaHtml`; output is placed under the ignored `docs` directory.