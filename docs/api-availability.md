# Spotify API availability

Spotify doesn't serve every endpoint to every app. Development Mode is now called **Personal**, and Extended Quota is now called **Business**. A deprecated SDK method still makes its original request, so it can work if Spotify grants your app access.

This page covers the [February 2026 changes](https://developer.spotify.com/documentation/web-api/references/changes/february-2026) and the [November 2024 restrictions](https://developer.spotify.com/blog/2024-11-27-changes-to-the-web-api). See the [compatibility ledger](api-compatibility.md) for current access and response details, including changes Spotify made after February.

## Routes the SDK moved

| Old route | Replacement | What the SDK does |
|---|---|---|
| `PUT /me/following`, `PUT /playlists/{id}/followers` | `PUT /me/library` | `followUsers`, `followArtists`, and default `followPlaylist` send Spotify URIs in the `uris` query parameter. `followPublicly = false` still uses the legacy route for Business apps with access. |
| `DELETE /me/following`, `DELETE /playlists/{id}/followers` | `DELETE /me/library` | `unfollowUsers`, `unfollowArtists`, and `unfollowPlaylist` send the same URI types. |
| `GET /me/following/contains`, `GET /playlists/{id}/followers/contains` (current user) | `GET /me/library/contains` | Current-user `isFollowingUsers`, `isFollowingArtists`, and `isFollowingPlaylist` send URIs and return Spotify's booleans. |
| `PUT` or `DELETE /me/{tracks,albums,episodes,shows,audiobooks}` and `GET /me/{tracks,albums,episodes,shows,audiobooks}/contains` | `PUT` or `DELETE /me/library` and `GET /me/library/contains` | Library save, remove, and contains calls send Spotify URIs instead of IDs. |
| `POST /users/{user_id}/playlists` | `POST /me/playlists` | `createClientPlaylist` targets the authenticated user by default. Supplying `user` opts into the legacy route for Business apps with access. Personal apps should omit it. |

`GET /me/following` still works for listing the current user's followed artists. The library routes for following and unfollowing playlists require `playlist-modify-public`. Private follows require `playlist-modify-private` and access to the legacy route, which Personal apps don't have.

## Batch lookups fall back to single items

Spotify removed these batch routes in February and restored them to Personal in December. The SDK still tries the batch route first. If a batch request returns `403` or `404`, the SDK fetches its IDs individually. Results stay in input order, including a `null` slot for each single-item `404`. Other errors aren't treated as missing items.

| Batch route | Fallback route | SDK method |
|---|---|---|
| `GET /tracks` | `GET /tracks/{id}` | `getTracks` |
| `GET /albums` | `GET /albums/{id}` | `getAlbums` |
| `GET /artists` | `GET /artists/{id}` | `getArtists` |
| `GET /episodes` | `GET /episodes/{id}` | `getEpisodes` |
| `GET /shows` | `GET /shows/{id}` | `getShows` |
| `GET /audiobooks` | `GET /audiobooks/{id}` | `getAudiobooks` |
| `GET /chapters` | `GET /chapters/{id}` | `getChapters` |

## Deprecated methods

These SDK methods warn at compile time. None has a drop-in replacement.

| Removed for Development Mode | Route | SDK method |
|---|---|---|
| February 2026 | `GET /artists/{id}/top-tracks` | `getArtistTopTracks` |
| February 2026 | `GET /markets` | `getAvailableMarkets` |
| February 2026 | `GET /browse/new-releases` | `getNewReleases` |
| February 2026 | `GET /browse/categories`, `GET /browse/categories/{id}` | `getCategoryList`, `getCategory` |
| February 2026 | `GET /users/{id}` | `users.getProfile` |
| February 2026 | `GET /users/{id}/playlists` | `getUserPlaylists`. If you only need the signed-in user's playlists, use `getClientPlaylists`. |
| February 2026 | `GET /playlists/{id}/followers/contains` (other users) | `areFollowingPlaylist`, `isFollowingPlaylist(playlist, user)`. You can still check the signed-in user with `isFollowingPlaylist(playlistId)`. |
| November 2024 | `GET /audio-features`, `GET /audio-features/{id}` | `getAudioFeatures` |
| November 2024 | `GET /audio-analysis/{id}` | `getAudioAnalysis` |
| November 2024 | `GET /recommendations`, `GET /recommendations/available-genre-seeds` | `getRecommendations`, `getTrackRecommendations`, `getAvailableGenreSeeds` |
| November 2024 | `GET /artists/{id}/related-artists` | `getRelatedArtists` |
| November 2024 | `GET /browse/featured-playlists`, `GET /browse/categories/{id}/playlists` | `getFeaturedPlaylists`, `getPlaylistsForCategory` |

## Search limits

Personal apps default to 5 results per type and accept at most 10. Business apps default to 20 and accept up to 50. Leave `limit` unset to use Spotify's default. The SDK doesn't clamp an explicit limit to 10; Spotify applies the limit for your app.
