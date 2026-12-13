# Changelog

## Unreleased

- Each artifact's `-javadoc.jar` now holds a README that links to the hosted API reference, not the whole Dokka site. That site was copied into all 10 platform artifacts, which made each release 92 MB instead of 13 MB. IDEs read KDoc from the `-sources.jar`, so in-editor docs don't change.
- The API reference no longer documents the vendored `com.soywiz.korim.format.jpg` JPEG codec.

## 5.1.0

- Add `getSpotifyPkceCodeVerifier()` and `getSpotifyAuthorizationState()`. They generate PKCE verifiers and OAuth state from a secure random source on every platform.
- `AbstractSpotifyPkceLoginActivity` now uses them by default. It used to build both from `kotlin.random.Random`, which isn't cryptographically secure, so the OAuth state could be guessed.
- Fix query and form encoding on JS, Wasm, iOS, and native. `&`, `=`, and `+` weren't encoded, so searching for "R&B" sent "R". This also completes the 5.0.1 token-request fix on those platforms.
- Fix `NullPointerException` on iOS and native for writes that Spotify answers with 204, like library saves, follows, and player commands. They now return an empty string.

## 5.0.1

- `SpotifyClientApi` builders accept a refresh token on its own. `build()` exchanges it for an access token, using the client secret or PKCE.
- URL-encode form fields in token requests. Before this, a redirect URI or token containing `&`, `=`, or `+` was sent corrupted.
- Stop putting the client secret and authorization code in login exception messages, and redact tokens in `Token.toString()`.

## 5.0.0

Changes since 4.1.3. See the [migration guide](guides/migration.md) before upgrading.

### Breaking

- `Playlist.items` is nullable. Spotify can omit items from editorial playlists.
- Recompile Kotlin callers of `SpotifySearchResult`. Java keeps the six-argument constructor and `copy` overload.
- Korlibs 6 changes image and file helper imports. URI serializers use concrete type names for polymorphic values.

### Spotify API changes

- Use `/items` for playlist contents, `/me/playlists` for playlist creation, and `/me/library` for saves and follows. The SDK keeps explicit opt-ins for legacy Business playlist routes.
- Spotify removes all occurrences of a playlist item. The SDK deprecates the removal overloads that take positions.
- Search uses Spotify's tier defaults and supports `bestMatch` and audiobooks. The SDK deprecates and ignores the `language` parameter.
- Add typed audiobook and chapter APIs and mixed show items. Batch catalog lookups fall back to single lookups on 403 or 404.
- Expose `account_id` as `accountId` on the current user profile.
- Deprecate methods for endpoints absent from the Personal tier. See [API availability](api-availability.md) for the list.

### Auth

- Deprecate `SpotifyImplicitGrantApi` and the old Implicit Grant helpers. Spotify removed the flow on November 27, 2025. Use Authorization Code with PKCE in public clients.
- Encode authorization URL parameters in the SDK. Use a loopback IP such as `127.0.0.1` for local HTTP redirects.
- Preserve stored token expiry and refresh tokens. When Spotify rejects a refresh grant with `invalid_grant`, authorize again.
- Bind Android PKCE callbacks to the pending login and preserve an in-progress exchange across rotation. A callback with the wrong state keeps the pending login, and Back during the exchange closes the login screen.
- The Android credential store persists the credential type and clears it with the refresh token after `invalid_grant`.

### Platforms

- Publish Wasm JS for the Web API. The Web Playback SDK wrapper remains browser JS only.
- Remove `macosX64`. Keep publishing `iosX64`, but only compile its tests under Kotlin 2.5.
- Build with Gradle 9.9.3, Kotlin 2.5.0, and AGP 9.5.3 using the KMP Android library plugin. Run the wrapper with JDK 21 and use a JDK 17 toolchain.

### Fixes

- Refresh requests with a stale `Authorization` header regardless of its casing. Handle rate limits without a `Retry-After` header and preserve Spotify's quota error reason.
- Fix cache directives and tolerate omitted fields and unavailable entries in Spotify responses.
- Validate recommendation seeds and URI values. Honor JPEG EXIF orientation when decoding images.
- Fix minified Android builds that use Tink.
- Register the Android broadcast receiver with `RECEIVER_EXPORTED`, which Android 14 requires. Ignore malformed Spotify broadcasts instead of crashing.
- Drop the `kotlinx-datetime` dependency in favor of `kotlin.time`.

### Samples and tooling

- New samples: a browser dashboard for JS and Wasm, a SwiftUI iOS app, and an Android PKCE showcase with broadcast handling. Each runs offline against fixtures in CI.
- CI checks the public ABI on every target, including Apple, and formats Kotlin, Gradle, and Swift with Spotless.
