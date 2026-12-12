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
See the [Android guide](https://github.com/adamint/spotify-web-api-kotlin/blob/main/README_ANDROID.md#pkce-auth).

Spotify is deprecating Implicit Grant. New browser, Android, desktop, and other public clients should use PKCE.
See the [authorization guide](authorization.md) and [API compatibility ledger](../api-compatibility.md) for details.
