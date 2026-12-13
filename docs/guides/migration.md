# Migration notes

The library's Maven coordinates remain unchanged.

This modernization updates Spotify playlist, library, and Search contracts. The most visible source-level change is
that `Playlist.items` is nullable because Spotify may omit editorial playlist contents. Older typed library helpers
remain deprecated compatibility forwarders; generic library requests use Spotify's 40-URI request limit.

`SpotifySearchResult` now includes `bestMatch` and `audiobooks`. Java callers can still use the six-argument
constructor and `copy` from 4.1.3. Recompile Kotlin code that uses this data class against 5.0.0.

URI serializers still encode concrete values as strings such as `"spotify:album:album-id"`. If your app registers URI
types for polymorphic serialization, migrate any stored type names before upgrading. For example, an album URI
previously stored as `["SimpleUri","spotify:album:album-id"]` now uses `["AlbumUri","spotify:album:album-id"]`.

Korlibs moved `Bitmap` to `korlibs.image.bitmap.Bitmap` and `VfsFile` to `korlibs.io.file.VfsFile`.
Update your imports and recompile if you use these types with the SDK's image and file helpers.
Playlist cover uploads that pass Base64 `imageData` do not require new imports.

If your `AbstractSpotifyPkceLoginActivity` subclass overrides `onNewIntent(intent: Intent?)`, use
`onNewIntent(intent: Intent)` instead. Call `super.onNewIntent(intent)` so the SDK receives the callback.
See the [Android guide](kotlin-development.md#android-pkce).

## Native targets in 5.0.0

The SDK no longer publishes `macosX64` because
[Kotlin 2.5.0 rejects that target](https://kotlinlang.org/docs/whatsnew25.html#support-for-xcode-27-and-changes-to-native-target-support).
The SDK does not publish `macosArm64` either. `iosX64` remains published and its tests compile, but Kotlin 2.5
cannot run them. Use `iosSimulatorArm64` for simulator tests on Apple silicon.

## Moving off Implicit Grant in 5.0.0

Spotify stopped accepting Implicit Grant on November 27, 2025. The `SpotifyImplicitGrantApi` type is deprecated.
The legacy authorization URL overload and JS callback parser are deprecated at error level. The existing-token
`spotifyImplicitGrantApi` builders are deprecated at warning level. The legacy Android wrapper still uses Spotify
Android Auth, now at 5.0.0. The SDK's PKCE helpers don't use that wrapper.

- Replace `getSpotifyAuthorizationUrl(..., isImplicitGrantFlow = true)` with `getSpotifyPkceAuthorizationUrl`.
  If you were already using confidential Authorization Code, drop `isImplicitGrantFlow` from the call.
- Replace `parseSpotifyCallbackHashToToken` with reading `code` and verifying `state` from the callback query.
  Exchange the code and original verifier with `spotifyClientPkceApi(...).build()`.
- On Android, extend `AbstractSpotifyPkceLoginActivity` and launch it with `startSpotifyClientPkceLoginActivity`.
  Read saved PKCE credentials with `getSpotifyClientPkceApi`.
- If you already have a valid access token from another flow, replace `spotifyImplicitGrantApi` with
  `spotifyClientApi(clientId, null, null, token).build()` in a coroutine.

Update any `localhost` redirect in both your app and the Spotify dashboard. Use HTTPS, a custom scheme,
or an HTTP loopback IP literal such as `http://127.0.0.1:8888/callback`. See the
[authorization guide](authorization.md) for the full PKCE flow.

Authorization URL builders now encode query values. Pass `redirectUri`, `state`, and `codeChallenge` as-is;
don't percent-encode them before calling the builder.

## Restoring access tokens

Raw `tokenString` values now have unknown expiry, not a fresh hour. If you save access tokens yourself, keep their
original expiration time and pass `Token.restore(accessToken, expiresAtMillis)` to the builder. When the expiry
is unknown, `expiresAtOrNull` returns `null`. The Android credential store retains the original expiry.
