# Spotify API availability

Spotify doesn't serve every endpoint to every app. Check **Web API tier** in your [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) to see whether your app is on the Personal or Business tier.

This page covers the [November 2024 restrictions](https://developer.spotify.com/blog/2024-11-27-changes-to-the-web-api), the [February 2026 changes](https://developer.spotify.com/personal/documentation/web-api/references/changes/february-2026), and the [December 2026 corrections](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026). See the [compatibility ledger](api-compatibility.md) for scopes and response fields.

## Personal tier

### Routes to use

| Old route | Replacement | What the SDK does |
|---|---|---|
| `PUT /me/following`, `PUT /playlists/{id}/followers` | `PUT /me/library` | `followUsers`, `followArtists`, and default `followPlaylist` send Spotify URIs in the `uris` query parameter. `followPublicly = false` still uses the legacy route for Business apps with access. |
| `DELETE /me/following`, `DELETE /playlists/{id}/followers` | `DELETE /me/library` | `unfollowUsers`, `unfollowArtists`, and `unfollowPlaylist` send the same URI types. |
| `GET /me/following/contains`, `GET /playlists/{id}/followers/contains` (current user) | `GET /me/library/contains` | Current-user `isFollowingUsers`, `isFollowingArtists`, and `isFollowingPlaylist` send URIs and return Spotify's booleans. |
| `PUT` or `DELETE /me/{tracks,albums,episodes,shows,audiobooks}` and `GET /me/{tracks,albums,episodes,shows,audiobooks}/contains` | `PUT` or `DELETE /me/library` and `GET /me/library/contains` | Library save, remove, and contains calls send Spotify URIs instead of IDs. |
| `POST /users/{user_id}/playlists` | `POST /me/playlists` | `createClientPlaylist` targets the authenticated user by default. Supplying `user` opts into the legacy route for Business apps with access. Personal apps should omit it. |

`GET /me/following` still works for listing the current user's followed artists. The library routes for following and unfollowing playlists require `playlist-modify-public`. Private follows require `playlist-modify-private` and access to the legacy route, which Personal apps don't have.

### Batch lookups fall back to single items

These batch routes are available again on the Personal tier as of December 2026. They're also available on the Business tier. The SDK tries the batch route first on both tiers. If a batch request returns `403` or `404`, the SDK fetches its IDs individually. Results stay in input order, including a `null` slot for each single-item `404`. Other errors aren't treated as missing items.

| Batch route | Fallback route | SDK method |
|---|---|---|
| `GET /tracks` | `GET /tracks/{id}` | `getTracks` |
| `GET /albums` | `GET /albums/{id}` | `getAlbums` |
| `GET /artists` | `GET /artists/{id}` | `getArtists` |
| `GET /episodes` | `GET /episodes/{id}` | `getEpisodes` |
| `GET /shows` | `GET /shows/{id}` | `getShows` |
| `GET /audiobooks` | `GET /audiobooks/{id}` | `getAudiobooks` |
| `GET /chapters` | `GET /chapters/{id}` | `getChapters` |

### Endpoints still unavailable

These endpoints are absent from the [Personal OpenAPI schema](https://developer.spotify.com/reference/web-api/open-api-schema-personal.yaml). The SDK methods warn at compile time but still send the original requests. Use the alternatives below where they fit.

| Unavailable on Personal since | Route | SDK method |
|---|---|---|
| February 2026 | `GET /artists/{id}/top-tracks` | `getArtistTopTracks` |
| February 2026 | `GET /markets` | `getAvailableMarkets` |
| February 2026 | `GET /browse/new-releases` | `getNewReleases` |
| February 2026 | `GET /browse/categories`, `GET /browse/categories/{id}` | `getCategoryList`, `getCategory` |
| February 2026 | `GET /users/{id}` | `users.getProfile` |
| February 2026 | `GET /users/{id}/playlists` | `getUserPlaylists`. If you only need the signed-in user's playlists, use `getClientPlaylists`. |
| February 2026 | `GET /playlists/{id}/followers/contains` | `areFollowingPlaylist` and `isFollowingPlaylist(playlistId, user)` use the legacy Business route. Use `ClientFollowingApi.isFollowingPlaylist(playlistId)` on either tier. |
| November 2024 | `GET /audio-features`, `GET /audio-features/{id}` | `getAudioFeatures` |
| November 2024 | `GET /audio-analysis/{id}` | `getAudioAnalysis` |
| November 2024 | `GET /recommendations`, `GET /recommendations/available-genre-seeds` | `getRecommendations`, `getTrackRecommendations`, `getAvailableGenreSeeds` |
| November 2024 | `GET /artists/{id}/related-artists` | `getRelatedArtists` |
| November 2024 | `GET /browse/featured-playlists`, `GET /browse/categories/{id}/playlists` | `getFeaturedPlaylists`, `getPlaylistsForCategory` |

## Business tier

The [Business OpenAPI schema](https://developer.spotify.com/reference/web-api/open-api-schema-business.yaml) still lists the February and November endpoints in the table above. Where Spotify grants your app access, the deprecated methods still call those routes. For playlist creation and following, the SDK defaults to the shared routes; pass `user` to `createClientPlaylist` or `followPublicly = false` to `followPlaylist` only when you need the corresponding legacy route.

## Both tiers: playlist items and search

`GET /playlists/{id}/items` is not restricted to playlists the current user owns or collaborates on. You can read accessible user-owned playlists, subject to playlist visibility and authorization.

Search defaults to 5 results per type on the Personal tier (max 10) and 20 on the Business tier (max 50). Leave `limit` unset to use Spotify's default. The SDK doesn't clamp an explicit limit to 10; Spotify applies the limit for your app.

Omit `language` from Search calls. Spotify does not document that parameter. The SDK deprecates the overloads that take it and does not send it.

Pass `bestMatch = true` to `search` or `searchAllTypes` to request at most one best match across all requested types. Read it from `result.bestMatch?.items`; the item's `type` identifies the content type. The normal per-type pages are still returned.
