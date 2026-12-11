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
./gradlew --no-daemon -PfastJvm=true fastTest
```

This runs the credential-free JVM regressions. Android tasks additionally require the Android SDK and its accepted
licenses; other multiplatform targets may require their platform toolchains.
