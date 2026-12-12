# Build migration from 4.1.3

The Maven coordinates remain unchanged. The build now uses Kotlin 2.4.21,
Gradle 8.14.8, Ktor 3.6.2 and AGP 8.13.2; consumers should check compatibility
with their Kotlin and Android toolchains before upgrading.

## Spotify API changes

- Playlist item requests use `/playlists/{id}/items`; older `getPlaylistTracks` and `tracks` properties remain as
  deprecated compatibility aliases.
- Current-user playlist requests use `/me/playlists`. Business callers can still use the optional user-specific
  route when creating a playlist.
- Library save, remove, and contains operations use URI-based `/me/library` endpoints. Generic calls are limited to
  40 URIs per request; deprecated typed helpers preserve their former 50-item caller limit by sending 40-item chunks.
- `Playlist.items` is nullable because Spotify can omit full contents for editorial playlists. Check for `null`
  instead of treating an omitted field as an empty list.
- Search defaults are left to Spotify so Personal and Business receive their respective limits. The SDK accepts
  explicit limits from 1 to 50; Spotify enforces the active tier's limit.

See the [API compatibility ledger](docs/api-compatibility.md) for the Personal and Business contract and source links.

Recompile consumers when upgrading. Search signatures and generated data-class constructors have changed; the
deprecated source-level forwarders do not guarantee binary compatibility with previously compiled applications.

## Authorization

Use Client Credentials only for public catalog data from a trusted backend, Authorization Code for a backend that can
protect its client secret, and PKCE for browser, Android, desktop, and other public clients. Spotify is deprecating
Implicit Grant; `SpotifyImplicitGrantApi` remains for existing integrations during migration.

Android remains on `com.android.library`. An AGP 9 / Android-KMP plugin
migration is deferred and requires separate Android verification. The
credential-free JVM check is `./gradlew -PfastJvm=true fastTest`; it does not
validate Android or other multiplatform targets.

If your subclass of `AbstractSpotifyPkceLoginActivity` overrides
`onNewIntent(intent: Intent?)`, change the override to `onNewIntent(intent: Intent)`
to match the current AndroidX callback. Call `super.onNewIntent(intent)` so the
library sees the redirect. See the [Android guide](README_ANDROID.md#pkce-auth)
for the callback manifest and Gradle configuration.

Kotlin 2.5 rejects the existing macOS x64 target, so 2.4 is retained pending a
separate target migration.
