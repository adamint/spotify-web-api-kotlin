# Start here

`spotify-web-api-kotlin` is a Kotlin Multiplatform wrapper for Spotify's Web API. It supports browser JavaScript, Android, JVM, and Kotlin/Native targets. The library version covered by these guides is **4.1.3**; check the migration page before copying API names from proposed work on the SDK.

The repository toolchain on the dependency-upgrade branch is **JDK 17**, **Gradle 8.14.8**, **Kotlin 2.4.21**, **Android Gradle Plugin 8.13.2**, and **Dokka 2.2.0**. Its Ktor version is **3.6.2**. The released library examples below still use artifact `4.1.3`; toolchain versions are not the library's Maven version.

## Pick a quickstart

- **Browser app:** [JavaScript + Authorization Code with PKCE](quickstarts/js-browser.md). Never ship a client secret to a browser.
- **Android or iOS:** [Kotlin Multiplatform mobile + PKCE](quickstarts/kmp-mobile.md).
- **Desktop:** [JVM or Native + PKCE](quickstarts/desktop.md), using a loopback callback.

## Start with the right authorization

| What the app needs | Flow | Use it when |
| --- | --- | --- |
| Public catalog data only | Client Credentials | A trusted server or one-off script; no user-specific library, profile, or playback data. |
| A signed-in Spotify user, with no secret in the client | Authorization Code with PKCE | Browser, mobile, desktop, or any public client. |
| A signed-in Spotify user, with a protected secret | Authorization Code | A server-side web app that can safely keep the client secret. |

See [Choose an authorization flow](guides/authorization.md) for scope selection and redirect URI rules.

## Install

For Gradle Kotlin DSL, add Maven Central and the 4.1.3 multiplatform artifact:

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("com.adamratzman:spotify-api-kotlin-core:4.1.3")
}
```

In a Kotlin Multiplatform project, put the dependency in `commonMain`:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.adamratzman:spotify-api-kotlin-core:4.1.3")
        }
    }
}
```

Use the matching Ktor client engine for your target if your app supplies or customizes the HTTP client. For platform-specific setup and auth callbacks, start with the quickstart for that platform.

## The smallest authenticated call

The following assumes an authorization code and the PKCE verifier have already been received by the app's registered callback. The verifier must be the same value used to create the authorization request's challenge.

```kotlin
import com.adamratzman.spotify.spotifyClientPkceApi

suspend fun readProfile(
    clientId: String,
    redirectUri: String,
    authorizationCode: String,
    codeVerifier: String
) {
    val api = spotifyClientPkceApi(
        clientId = clientId,
        redirectUri = redirectUri,
        authorizationCode = authorizationCode,
        pkceCodeVerifier = codeVerifier
    ).build()

    println(api.users.getClientProfile().displayName)
}
```

Keep the access and refresh tokens in platform-appropriate secure storage. Do not log them or commit them.

## What exists today

The current release is [4.1.3](https://github.com/adamint/spotify-web-api-kotlin/releases/tag/v4.1.3). The [generated Dokka reference](reference.md) documents the published API. The migration guide describes Spotify's confirmed 2026 changes; the corresponding SDK update has not yet been released.
