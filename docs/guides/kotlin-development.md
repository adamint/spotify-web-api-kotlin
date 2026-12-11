# Kotlin development setup

The repository uses the Gradle wrapper, so a separate global Gradle install is not needed. Use JDK 17 for Gradle and
the project's test tasks.

## IDE

- **VS Code:** install the official JetBrains Kotlin Language Server extension (`JetBrains.kotlin-server`) and the
  Java/Gradle extensions.
- **Android:** Android Studio includes Kotlin support. Install the Android SDK from its setup wizard if you plan to
  build Android targets.
- **Other Kotlin Multiplatform targets:** install the platform toolchains you intend to build; the CI matrix is the
  reference for supported targets.

## JDK 17

Check that Java 17 is selected before running Gradle:

```shell
java -version
```

On macOS, if JDK 17 is registered with `java_home`, select it in the current shell:

```shell
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
```

For Homebrew's `openjdk@17` formula, which may not be registered with `java_home`, use:

```shell
export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
```

## Verify the checkout

```shell
./gradlew -PfastJvm=true fastTest
```

This runs the credential-free JVM regressions. Android tasks additionally require the Android SDK and its accepted
licenses; other multiplatform targets may require their platform toolchains.

Keep the Gradle daemon enabled for local iteration; `--no-daemon` is useful in CI but adds a fresh JVM startup to local
commands. The fast JVM build does not configure Android or the sample projects.
It compiles only the selected regression/contract suites; use the full build without `-PfastJvm=true` for other tests.

After SDK installation, set `ANDROID_HOME` or add `sdk.dir=/absolute/path/to/Android/sdk` to the ignored
`local.properties` file. Do not commit machine-specific paths.

## Execute the samples

From the repository root, run the JVM consumer:

```shell
./gradlew -PfastJvm=true -PincludeSamples=true :samples:desktop:run
```

Build the browser consumer, then serve it locally:

```shell
./gradlew -PincludeSamples=true :samples:js-browser:jsBrowserDevelopmentExecutableDistribution
python3 samples/serve.py
```

Open <http://127.0.0.1:8765> and click **Load artist**. These are explicitly offline samples using real HTTP against
local fixtures; they do not establish live Spotify account access. See the repository's `samples/README.md` for headless
browser execution and the reproducible request-builder microbenchmark.
