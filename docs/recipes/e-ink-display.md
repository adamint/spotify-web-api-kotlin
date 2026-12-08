# Recipe: e-ink now-playing display

Show the title and artist on a low-power e-ink panel. Keep the device read-only and poll slowly; a screen that is asleep does not need a playback request.

## Setup

- Use PKCE for the user sign-in and store refresh credentials in the device's secure storage.
- Request `user-read-currently-playing`; add `user-read-playback-state` only if the display also needs device/playback context.
- Render a “Nothing currently playing” state when Spotify returns no item.

## Reusable polling snippet

```kotlin
import com.adamratzman.spotify.SpotifyClientApi

suspend fun nowPlayingLabel(api: SpotifyClientApi): String {
    val playing = api.player.getCurrentlyPlaying() ?: return "Nothing playing"
    val track = playing.item?.asTrack ?: return "Non-track audio"
    return "${track.name} — ${track.artists.joinToString { it.name }}"
}
```

Run this only while the display is active, with a conservative interval (for example 30 seconds) and backoff on errors. Skip refreshes when the label is unchanged, and honor Spotify's `Retry-After` if the request is rate-limited.

## Practical guardrails

- E-ink updates are slow; coalesce multiple state changes into one refresh.
- Avoid showing private listening activity to people who can see the screen without the user's knowledge.
- If refresh fails because consent expired or was revoked, ask for a new sign-in rather than looping.
- Do not use Client Credentials for `/me/player/currently-playing`.

Spotify access-mode rules and endpoint availability can change; see [Personal and Business access](../guides/access-modes.md).
