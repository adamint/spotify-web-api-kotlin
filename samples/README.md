# Run the SDK as a consumer

These samples depend on the SDK project, not copied SDK internals. They make real HTTP requests to local fixtures and
decode the response through the SDK. No Spotify credentials or live account are used.

Use JDK 17. The full Gradle build, including the Java and browser commands below, also configures the Android target.
Install Android API 31 and build-tools 35.0.0 and set `ANDROID_HOME` or `sdk.dir` in the ignored `local.properties` file.

## JVM

From the repository root:

```shell
./gradlew -PfastJvm=true -PincludeSamples=true :samples:desktop:run
```

The sample starts its own loopback HTTP server, checks the authorization header, decodes an artist twice, and asserts
that SDK caching reduces the two calls to one HTTP request. A failing assertion fails the process.

## Java

From the repository root with Java 17:

```shell
./gradlew -PincludeSamples=true :samples:java:run
```

The sample calls a Kotlin suspend API through `SpotifyContinuation`. A loopback HTTP server checks the
`Authorization` header and returns the checked-in artist fixture. The sample checks that the SDK decodes it into
an `Artist` with the expected ID and name. It uses a dummy token, not Spotify credentials.

## Browser

```shell
./gradlew -PincludeSamples=true :samples:js-browser:jsBrowserDevelopmentExecutableDistribution
python3 samples/serve.py
```

Open <http://127.0.0.1:8765> and click **Load artist**. The result must say `PASS: browser offline sample`.
The server binds only to loopback and accepts only the dummy sample token. Stop it with Ctrl+C.

With the same server running, execute the actual button interaction in headless Chrome:

```shell
./gradlew -PincludeSamples=true :samples:js-browser:jsBrowserTest
```

Chrome must be installed. Set `CHROME_BIN` if it is not discoverable.

## Performance check

```shell
./gradlew -PfastJvm=true -PincludeSamples=true :samples:desktop:run --args=--benchmark
```

This warms the request builder, then reports the median of five 10,000-operation batches with 64 original headers and
32 overrides. It measures local request construction, not Spotify latency or end-to-end throughput. There is deliberately
no machine-dependent timing assertion.

On one local macOS/JDK 17 run, the header-merge change reduced the median from 21,096 to 13,393 ns/op with this workload.
The fast build's test-compilation task dropped from 1.513s to 0.522s after excluding suites it never executes; all
19 selected tests still run. Both compilation profiles used `--rerun-tasks --no-build-cache --profile`. These are local
measurements, not guarantees for other machines or cold builds.

Samples are configured only with `-PincludeSamples=true`; normal SDK builds do not configure them.

## What this proves

These runs cover consumer compilation, actual JVM/browser HTTP engines, authorization headers, typed deserialization,
the Java continuation callback, JVM response caching, and the browser button/result interaction. They do not prove
live Spotify authentication, scopes, quota/tier access, playback, or release publication. Those require separate
credentialed integration runs.
