# Recipe: playlist cleanup tool

Create a confirmation-first tool that finds candidate duplicate or unwanted items in one of the signed-in user's playlists. Keep it small: preview first, then remove only after the user confirms.

## Setup

- Use PKCE for a local desktop utility or a confidential Authorization Code flow for a protected backend.
- Request `playlist-read-private` for private playlist listing and `playlist-modify-private` for private playlist edits. A public playlist edit may need `playlist-modify-public`.
- Select a playlist the signed-in user owns or can edit; playlist visibility alone does not grant edit permission.

## Reusable preview + mutation pattern

```kotlin
import com.adamratzman.spotify.SpotifyClientApi

suspend fun previewPlaylist(api: SpotifyClientApi, playlistId: String): List<String> {
    val page = api.playlists.getPlaylistTracks(playlistId, limit = 50)
    return page.items.mapNotNull { item ->
        item.track?.asTrack?.let { "${it.name} — ${it.artists.joinToString { artist -> artist.name }}" }
    }
}
```

Use the preview to show proposed changes and ask the user to confirm each batch. Use the SDK's playlist edit/removal methods for the confirmed item URIs; keep the original playlist URI and a before/after summary so an operator can detect an unintended edit.

## Before writing

- Handle pagination; a first page is not the whole playlist.
- Never infer duplicates from title alone; include artist and album or compare canonical Spotify URIs.
- Require an explicit confirmation before destructive edits.
- Re-read the playlist after each batch, and stop on permission errors, 429s, or a changed playlist snapshot.

**API note:** Spotify's February 2026 Development Mode changes rename playlist `tracks` operations and fields to `items`. This recipe uses the 4.1.3 surface, which predates those changes; see the [migration guide](../guides/migration-4.1.3.md) and the upcoming SDK release notes before using it with a Development Mode app.
