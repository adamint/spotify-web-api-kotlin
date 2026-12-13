# Spotify Web API Kotlin

This site covers the library's authorization choices, local Kotlin setup, and current Spotify API compatibility.
The generated Kotlin API reference is published alongside these guides at
[the API reference root](https://adamint.github.io/spotify-web-api-kotlin/).

## Install 5.0.0

Add Maven Central to your repositories. In a Kotlin Multiplatform project, add this to the consuming source set:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.adamratzman:spotify-api-kotlin-core:5.0.0")
        }
    }
}
```

## Start here

- [Choose an authorization flow](guides/authorization.md)
- [Set up a Kotlin development environment](guides/kotlin-development.md)
- [Set up Android PKCE](guides/kotlin-development.md#android-pkce)
- [Review API compatibility by access tier](api-compatibility.md)
- [Check endpoint availability](api-availability.md)
- [Migrate from an earlier release](guides/migration.md)
- [Read the 5.0.0 changelog](changelog.md)
- [Run tests and build documentation](guides/testing.md)

The repository's [README](https://github.com/adamint/spotify-web-api-kotlin/blob/main/README.md) and
[testing guide](https://github.com/adamint/spotify-web-api-kotlin/blob/main/TESTING.md) have the full setup details.
