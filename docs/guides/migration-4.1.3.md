# Migration guide: 4.1.3

This page describes the stable **4.1.3** release and marks later Spotify API/SDK changes as provisional. 4.1.3 was published on 2024-04-30. It predates Spotify's 2026 Development Mode updates, so do not infer current endpoint availability from this version alone.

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

## Spotify's February 2026 Web API changes — wrapper migration is provisional

**Do not update code to these proposed SDK names until the matching SDK release and live API support are confirmed.** Spotify's current migration material describes changes for Development Mode apps; the SDK team is validating the affected endpoint contracts.

| Spotify-side change described by current docs | Proposed SDK impact | Status in this guide |
| --- | --- | --- |
| Playlist `/tracks` operations move to `/items`; `tracks` response fields become `items`. | Wrapper method/property names and playlist contents model may change. | Provisional; use 4.1.3 names only with a 4.1.3-compatible app/API. |
| `/me/library` replaces type-specific save/follow calls for some supported entity types. | Common library operation and URI-based arguments may be added. | Provisional; endpoint support and SDK signatures pending validation. |
| `GET /users/{id}/playlists` no longer has a replacement for arbitrary user playlist lists; use `/me/playlists` for the current user where available. | Existing methods may be restricted or replaced by a current-user API. | Provisional; check visibility and access mode before migrating. |
| Development Mode has a limited supported endpoint set and new quota/access rules. Since July 2026, developers can create up to 25 Client IDs, while their Development Mode quotas are shared per developer account. | Runtime gating or clearer SDK errors may be added. 4.1.3 retries all 429s by default and does not distinguish an exhausted quota response. | Platform policy is current; SDK gating/behavior is provisional. |

For current authoritative platform guidance, read [Spotify's February 2026 migration guide](https://developer.spotify.com/documentation/web-api/tutorials/february-2026-migration-guide), [February changelog](https://developer.spotify.com/documentation/web-api/references/changes/february-2026), and [quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes). These sources describe Spotify's Web API; they do not by themselves promise that a released Kotlin wrapper exposes the new shapes.

## Refresh-token expiry — confirm the SDK release notes

**Provisional:** current SDK work adds handling for the six-month refresh-token expiry and reauthorization. Do not assume a 4.1.3 client automatically implements a future reauthorization flow. Store credentials securely, handle refresh failure explicitly, return the user to sign-in when required, and avoid silently presenting a logged-in state after the server rejects refresh.

## Migration checklist

1. Upgrade the dependency and compile each target you ship.
2. Test `httpResponseSubscriber` against the 4.1.3 timing described above.
3. Re-check the app's scopes, callback URI, Dashboard allowlist, and mode.
4. Treat the February 2026 endpoint/model names and limited-quota gating as provisional until a tagged SDK release documents them.
5. Test token refresh, revoked credentials, and reauthorization using a throwaway Spotify app before deployment.
