# Spotify Web API compatibility

This ledger records the 5.0.0 wire contracts. Spotify's [December 2026 corrections](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026) supersede the February announcements where they conflict. See the [May 2026 changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/may-2026) for the `account_id` change.

See [Spotify API availability](api-availability.md) for migrated routes, batch fallbacks, and deprecations.

## Access tiers

In December 2026 Spotify renamed Development Mode to **Personal tier** and Extended Quota to **Business tier**. The token does not identify its tier, so the library does not guess or add a global tier/quota annotation.

| SDK API | Method and path | Personal | Business | Scope | Compatibility | Offline fixture |
|---|---|---|---|---|---|---|
| `getPlaylistItems` | `GET /playlists/{id}/items` | Yes. Accessible user-owned playlists; Spotify editorial playlists can return 404. | Yes. | Public playlists need no scope; private access depends on playlist authorization. | Current name and route. `getPlaylistTracks` forwards to it and is deprecated. | `playlistRequestsUseCurrentRoutesAndPayloadNames`, `playlistItemPagingFollowsCurrentItemsLinks` |
| Playlist add/reorder/replace/remove methods | `POST`, `PUT`, `DELETE /playlists/{id}/items` | Yes | Yes | `playlist-modify-public` or `playlist-modify-private` as applicable | The Business `/tracks` routes remain documented as deprecated. Requests use `/items`; remove bodies use `items`. | `playlistRequestsUseCurrentRoutesAndPayloadNames` |
| `getClientPlaylists` | `GET /me/playlists` | Yes | Yes | `playlist-read-private` for private playlists; `playlist-read-collaborative` for collaborative playlists | Current-user replacement for Personal's removed `GET /users/{id}/playlists`. | `playlistRequestsUseCurrentRoutesAndPayloadNames` |
| `createClientPlaylist` | `POST /me/playlists`; `POST /users/{id}/playlists` when `user` is supplied | Current-user route only | Both routes | `playlist-modify-public` or `playlist-modify-private` | Personal callers should omit `user`. Supplying it opts into the legacy Business route. | `playlistCreationDefaultsToCurrentUser`, `businessCompatibilityRoutesRemainAvailable` |
| `library.save` | `PUT /me/library?uris=...` | Yes | Yes | Media: `user-library-modify`; artist/user: `user-follow-modify`; playlist: `playlist-modify-public`. Mixed requests require every applicable scope. | Current URI-based operation, maximum 40 URIs per request. Typed `add` overloads forward here and are deprecated. | `genericLibraryOperationsUseUrisQueryAndFortyItemChunks`, `libraryOperationsRequireScopesBeforeSendingRequests` |
| `library.remove` | `DELETE /me/library?uris=...` | Yes | Yes | Same modify scopes as save | Current URI-based operation, maximum 40 URIs per request. Typed remove overloads forward here and are deprecated. | `genericLibraryOperationsUseUrisQueryAndFortyItemChunks` |
| `library.contains` | `GET /me/library/contains?uris=...` | Yes | Yes | Media: `user-library-read`; artist/user: `user-follow-read`; playlist: `playlist-read-private`. | Current URI-based operation, maximum 40 URIs per request. Typed contains overloads forward here and are deprecated. | `genericLibraryOperationsUseUrisQueryAndFortyItemChunks` |
| Follow/unfollow/check artist, user, or playlist | `/me/library` and `/me/library/contains`; private playlist follow uses `PUT /playlists/{id}/followers` | Generic routes | Generic and legacy routes | Follow or playlist scopes for the URI type | `followPublicly = false` opts into the legacy Business route and requires `playlist-modify-private`. Personal apps can't follow privately. | `followOperationsUseLibraryUris`, `businessCompatibilityRoutesRemainAvailable` |
| `search` and typed search helpers | `GET /search` | Default 5, maximum 10 per type | Default 20, maximum 50 per type | None | The SDK omits `limit` by default so Spotify applies the correct tier default. Explicit values are validated against the shared 1–50 range; Personal rejects values above 10. | `searchSupportsBestMatchAndPersonalFieldOmissions` |
| Search `language` | `GET /search` | Not documented | Not documented | None | The SDK deprecates the overloads that take `language` and ignores the argument. Omit it. | |
| Search `bestMatch` | `GET /search?best_match=true` | Yes | Yes | None | Returns `best_match.items` alongside normal per-type paging objects. The array contains at most one raw, typed item. | `searchSupportsBestMatchAndPersonalFieldOmissions` |
| `searchAudiobook`, `search` with `SearchType.Audiobook` | `GET /search?type=audiobook` | Yes; audiobook availability is limited to the US, UK, Canada, Ireland, New Zealand, and Australia | Yes; same market restriction | None | Returns pages of `SimpleAudiobook`. `SpotifySearchResult.audiobooks` is populated when the response includes that type. See [Personal Search](https://developer.spotify.com/personal/documentation/web-api/reference/search) and [Business Search](https://developer.spotify.com/business/documentation/web-api/reference/search). | `searchReturnsTypedAudiobooksFromGenericAndTypedHelpers` |
| Quota error | HTTP 429 with `error.reason=QUOTA_EXCEEDED` | Yes | Not documented as an account quota | None | Preserved as `BadRequestException.reason`; it is not treated as a normal short-term rate-limit retry. | `quotaErrorsPreserveSpotifyReason` |

## December-restored Personal multi-get endpoints

Spotify's December corrections restored these Personal endpoints after the February changelog marked them as removed. They remain available in Business.
The SDK uses the batch routes when available and [tries single-item requests on 403 or 404](api-availability.md#batch-lookups-fall-back-to-single-items).

| SDK API | Method and path | Personal | Business | Scope | Compatibility | Offline fixture | Sources |
|---|---|---|---|---|---|---|---|
| `getAlbums` | `GET /albums` | Yes; restored in December 2026 | Yes | None | Existing SDK API remains current. | `decemberRestoredPersonalMultiGetContractsHaveFixtures` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-multiple-albums), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-multiple-albums), [December changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026) |
| `getArtists` | `GET /artists` | Yes; restored in December 2026 | Yes | None | Existing SDK API remains current. | `decemberRestoredPersonalMultiGetContractsHaveFixtures` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-multiple-artists), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-multiple-artists), [December changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026) |
| `audiobooks.getAudiobooks` | `GET /audiobooks` | Yes; restored in December 2026 | Yes | None; see resume points below | Up to 50 IDs per request. Returns full `Audiobook` values in request order, retaining null slots. | `getAudiobooksPreservesNullSlotsAndRequestOrder` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-multiple-audiobooks), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-multiple-audiobooks), [December changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026.md) |
| `chapters.getChapters` | `GET /chapters` | Yes; restored in December 2026 | Yes | None; see resume points below | Up to 50 IDs per request. Returns full `Chapter` values in request order, retaining null slots. | `getChaptersPreservesNullSlotsAndRequestOrderUsingUserMarket` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-several-chapters), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-several-chapters), [December changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026.md) |
| `getEpisodes` | `GET /episodes` | Yes; restored in December 2026 | Yes | None | Existing SDK API remains current. | `decemberRestoredPersonalMultiGetContractsHaveFixtures` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-multiple-episodes), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-multiple-episodes), [December changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026) |
| `getShows` | `GET /shows` | Yes; restored in December 2026 | Yes | None | Existing SDK API remains current. | `decemberRestoredPersonalMultiGetContractsHaveFixtures` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-multiple-shows), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-multiple-shows), [December changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026) |
| `getTracks` | `GET /tracks` | Yes; restored in December 2026 | Yes | None | Existing SDK API remains current. | `decemberRestoredPersonalMultiGetContractsHaveFixtures` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-several-tracks), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-several-tracks), [December changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026) |

## Audiobooks, chapters, and show items

| SDK API | Method and path | Personal | Business | Scope | Compatibility | Offline fixture | Sources |
|---|---|---|---|---|---|---|---|
| `audiobooks.getAudiobook` | `GET /audiobooks/{id}` | Yes | Yes | None; see resume points below | Full audiobook, including a page of simplified chapters. | `getAudiobookParsesCatalogFieldsAndFollowsEmbeddedChapters` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-an-audiobook), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-an-audiobook) |
| `audiobooks.getAudiobookChapters` | `GET /audiobooks/{id}/chapters` | Yes | Yes | None; see resume points below | Pages of `SimpleChapter` with limit, offset, and Spotify's paging links. | `getAudiobookChaptersUsesPagingLinksAndUserMarket` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-audiobook-chapters), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-audiobook-chapters) |
| `chapters.getChapter` | `GET /chapters/{id}` | Yes | Yes | None; see resume points below | Full chapter, including its `SimpleAudiobook`. | `getChapterUsesChapterRouteAndParsesEmbeddedAudiobook` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-a-chapter), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-a-chapter) |
| `library.getSavedAudiobooks` | `GET /me/audiobooks` | Yes | Yes | `user-library-read` | Pages contain `SimpleAudiobook` values directly, without a saved-at wrapper. | `getSavedAudiobooksReturnsSimplifiedBooksInLibraryOrder`, `audiobookLibraryRequiresReadAndModifyScopesBeforeSendingRequests` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-users-saved-audiobooks), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-users-saved-audiobooks) |
| Audiobook library save, remove, contains | `PUT`, `DELETE /me/library`; `GET /me/library/contains` | Yes | Yes | `user-library-modify` for save and remove; `user-library-read` for contains | Send `spotify:audiobook:{id}` via `uris`. `LibraryType.Audiobook` uses the same generic routes. The February removal of audiobook-specific writes and contains still applies to Personal. | `audiobookLibraryOperationsUseGenericUriRoutes`, `audiobookLibraryRequiresReadAndModifyScopesBeforeSendingRequests` | [Personal library save](https://developer.spotify.com/personal/documentation/web-api/reference/save-library-items), [February changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/february-2026.md) |
| `shows.getShowItems`, deprecated `shows.getShowEpisodes` | `GET /shows/{id}/episodes` | Yes | Yes | None; see resume points below | `getShowItems` returns `SimpleEpisode` and `SimpleChapter` in Spotify's order, based on `type`. `getShowEpisodes` keeps its existing return type and filters out chapters on every page. Links and counts still describe Spotify's unfiltered page. | `getShowItemsPreservesEpisodeAndChapterTypesAndOrder`, `getShowEpisodesFiltersChaptersFromEveryPage` | [Personal](https://developer.spotify.com/personal/documentation/web-api/reference/get-a-shows-episodes), [Business](https://developer.spotify.com/business/documentation/web-api/reference/get-a-shows-episodes) |

Chapter and episode resume points are optional. Spotify includes them with a user token that has `user-read-playback-position`.
Catalog calls use an explicit market for app clients; user clients can omit it and use their account country.
Show-item chapter responses can omit `chapter_number`; use the chapter catalog endpoint if you need it.
Chapters use `spotify:episode:{id}` on the wire. The SDK reads them as `ChapterUri` in chapter models, but generic URI
parsing still returns `EpisodeUri` for that scheme. Generic parsing recognizes `spotify:audiobook:{id}` as `AudiobookUri`.

## Response fields

| Wire field | Personal | Business | Library behavior |
|---|---|---|---|
| Playlist `items` | Current, but omitted from Spotify-owned editorial playlist detail responses | Current | Deserializes into nullable `Playlist.items` and serializes with the current name. The `tracks` compatibility property reads the same nullable data. This is a source-level API correction: callers must null-check full-playlist contents because omission is distinct from an empty playlist. See [Personal playlist behavior](https://developer.spotify.com/personal/documentation/web-api/concepts/playlists). |
| Playlist entry `item` | Current | Current | Deserializes into `PlaylistTrack.item` and serializes with the current name. The source-compatible `track` property reads the same data. |
| Playlist `tracks` / entry `track` | Deprecated response aliases | Deprecated response aliases | Still accepted for sanitized older fixtures and responses. |
| Album and track `external_ids` | Available; March reverted February's removal | Available | Retained. |
| Album `album_group`, `available_markets`, `label` | Restored in December where documented | Available | Retained; omitted full-album `label` uses an empty compatibility value. |
| Track `available_markets` | Restored in December | Available | Retained. |
| Audiobook `available_markets`, `publisher`; chapter `available_markets` | Restored in December | Available | Audiobook and chapter models retain these fields. `availableMarkets` is empty when Spotify omits it, including on market-filtered responses. |
| Show `available_markets` and `publisher` | Restored in December | Available | Existing models retain these fields. |
| Track/album/artist `popularity`; artist `followers`; track `linked_from` | Still omitted from Personal responses | Available | Models keep Business data. Missing popularity uses `-1.0`, missing followers uses an unknown total, and missing `linked_from` remains `null`. |
| User `country`, `email`, `explicit_content`, `followers`, `product` | Still omitted under the February Personal contract | Available where authorized in Business | Existing nullable/default model fields continue to deserialize both tiers. |

## Changelog audit

The weekly/manual `Spotify changelog triage` workflow compares Spotify's official Markdown pages with
`.github/spotify-api-changelog-state.json`, including the current and previous month. It opens one triage issue per
changed page while an existing issue is open; it never edits SDK code or accepts a new baseline automatically.
Review the source changes, reconcile this ledger and its fixtures, then update the corresponding hash in a reviewed PR.
Fetch failures other than an absent new month fail the workflow rather than silently accepting missing evidence.

- [February 2026 changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/february-2026): introduced `/items`, `/me/library`, `/me/playlists`, Personal Search limits, endpoint removals, and field removals.
- [March 2026 changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/march-2026): restored album and track `external_ids`.
- [July 2026 changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/july-2026): raised the app limit, made Personal quota accounting developer-wide, and added `QUOTA_EXCEEDED`.
- [December 2026 changelog](https://developer.spotify.com/personal/documentation/web-api/references/changes/december-2026.md): introduced Personal/Business naming and `best_match`, corrected playlist access, and restored selected Personal endpoints and fields, including audiobook and chapter multi-get, `available_markets`, and audiobook `publisher`.

## Current official references

- [Access tiers](https://developer.spotify.com/personal/documentation/web-api/concepts/access-tiers)
- [Personal API reference](https://developer.spotify.com/personal/documentation/web-api/reference)
- [Business API reference](https://developer.spotify.com/business/documentation/web-api/reference)
- [Personal: Get Playlist Items](https://developer.spotify.com/personal/documentation/web-api/reference/get-playlists-items)
- [Business: Get Playlist Items](https://developer.spotify.com/business/documentation/web-api/reference/get-playlists-items)
- [Personal: Create Playlist](https://developer.spotify.com/personal/documentation/web-api/reference/create-playlist)
- [Business: Create Playlist](https://developer.spotify.com/business/documentation/web-api/reference/create-playlist)
- [Personal: Save Items to Library](https://developer.spotify.com/personal/documentation/web-api/reference/save-library-items)
- [Personal: Remove Items from Library](https://developer.spotify.com/personal/documentation/web-api/reference/remove-library-items)
- [Personal: Check User's Saved Items](https://developer.spotify.com/personal/documentation/web-api/reference/check-library-contains)
- [Business: Save Items to Library](https://developer.spotify.com/business/documentation/web-api/reference/save-library-items)
- [Business: Remove Items from Library](https://developer.spotify.com/business/documentation/web-api/reference/remove-library-items)
- [Business: Check User's Saved Items](https://developer.spotify.com/business/documentation/web-api/reference/check-library-contains)
- [Personal: Search](https://developer.spotify.com/personal/documentation/web-api/reference/search)
- [Business: Search](https://developer.spotify.com/business/documentation/web-api/reference/search)
- [Personal quotas and rate limits](https://developer.spotify.com/personal/documentation/web-api/concepts/rate-limits-personal)
