# Migration guide: 4.1.3

This page describes the stable **4.1.3** release and the confirmed Spotify changes that affect migration beyond it. 4.1.3 was published on 2024-04-30. It predates Spotify's 2026 Development Mode updates, so do not infer current endpoint availability from this version alone.

## Upgrading from 4.1.2 to 4.1.3

Set the artifact version to `4.1.3`:

```kotlin
dependencies {
    implementation("com.adamratzman:spotify-api-kotlin-core:4.1.3")
}
```

The release changes `httpResponseSubscriber` timing:

- It is no longer called for intermediate attempts before a successful response is obtained.
- It runs after response transformations and cache processing.

If your subscriber counted raw network attempts, expected pre-cache data, or drove retry behavior, retest it. Treat it as a successful-response observation hook, not a transport interceptor. See the [4.1.3 release notes](https://github.com/adamint/spotify-web-api-kotlin/releases/tag/v4.1.3).

## Earlier versions

When upgrading an older 4.x version, compare your use of API signatures and platform-specific setup against the [4.1.3 Dokka reference](../reference.md), then run the relevant platform sample. The release page is the canonical change record; this guide does not invent a complete list of historical changes.

## Spotify's February 2026 Web API changes

These changes apply to Development Mode apps; Spotify states Extended Quota apps retain the legacy behavior. The upcoming SDK update uses the current routes and keeps deprecated source-level aliases, with no undocumented fallbacks. The exact Kotlin names and release version are not yet available, so use the matching release notes rather than guessing signatures.

| Development Mode change | Migration action |
| --- | --- |
| Playlist `/tracks` operations move to `/items`; playlist response fields change from `tracks` to `items`. | Update playlist operations and response handling; use the SDK update's documented names. |
| Playlist creation moves from `/users/{id}/playlists` to `/me/playlists`. | Create playlists for the authenticated user. |
| Per-type library save, remove, and contains calls move to `/me/library` and use Spotify URIs. | Pass URIs, not bare IDs, and send at most 40 URIs per request. |
| Arbitrary-user playlist listing is removed. | Use `GET /me/playlists` for the current user; it is not a replacement for arbitrary users. |
| Search defaults to 5 results and permits a maximum of 10. | Set limits accordingly and update pagination assumptions. |
| Development Mode has a limited endpoint set and shared per-developer quota. | Check access mode and endpoint availability; 4.1.3 retries all 429s by default and does not distinguish exhausted quota. |

For current authoritative platform guidance, read [Spotify's February 2026 migration guide](https://developer.spotify.com/documentation/web-api/tutorials/february-2026-migration-guide), [February changelog](https://developer.spotify.com/documentation/web-api/references/changes/february-2026), and [quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes). These sources describe Spotify's Web API; they do not by themselves promise that a released Kotlin wrapper exposes the new shapes.

## Refresh-token expiry

The upcoming SDK update exposes `RefreshTokenExpiredException` when a refresh token expires after six months, so the app can start a new user authorization. Refreshing an access token does not extend the six-month lifetime. This behavior is not present in the 4.1.3 release. Store credentials securely, handle refresh failure explicitly, and do not silently present a logged-in state after refresh is rejected. See [Spotify's refresh-token documentation](https://developer.spotify.com/documentation/web-api/tutorials/refreshing-tokens).

The upcoming retry handling distinguishes quota exhaustion (`QUOTA_EXCEEDED`, fail explicitly without endless retry) from a short-window 429 (`Retry-After`, with capped retries). Until that update is released, follow the 4.1.3 guidance in [Rate limits and quota](rate-limits.md).

## Migration checklist

1. Upgrade the dependency and compile each target you ship.
2. Test `httpResponseSubscriber` against the 4.1.3 timing described above.
3. Re-check the app's scopes, callback URI, Dashboard allowlist, and mode.
4. Update affected routes, fields, library URI batches, and search limits; obtain exact Kotlin names from the SDK release notes.
5. Test token refresh, revoked credentials, and reauthorization using a throwaway Spotify app before deployment.
