# Recipe: desk / Stream Deck remote

Build a small button surface for a Spotify Connect session you control: next, previous, pause, and resume. This is a hobbyist recipe, not a full app.

## Setup

- Use a local desktop service or a private server; never expose tokens or a client secret in a public button URL.
- Use Authorization Code with PKCE and a callback appropriate for the host, for example `http://127.0.0.1:8080/callback` for a local desktop helper.
- Request `user-modify-playback-state` and `user-read-playback-state`. Use `user-read-currently-playing` only if a button label displays the current item.
- Ensure a Spotify Connect device is active. The Web API controls an existing playback device; it is not an audio player.

## Reusable command pattern

```kotlin
import com.adamratzman.spotify.SpotifyClientApi

suspend fun next(api: SpotifyClientApi) {
    api.player.skipForward()
}

suspend fun pause(api: SpotifyClientApi) {
    api.player.pause()
}
```

Bind a hardware button to a local action that calls one of these methods. Add a debounce so a long press doesn't issue repeated requests; show success or the HTTP failure on the desk UI.

## Practical guardrails

- Keep the control endpoint on loopback or behind authenticated local networking.
- Don't forward the OAuth token to the Stream Deck client or put it in a URL/query string.
- Report “no active device” clearly; don't retry it as a 429.
- Request no extra scopes, and respect current Spotify rules for playback control.

The method names above describe the current 4.1.3 API; check Dokka and the [provisional migration guide](../guides/migration-4.1.3.md) before upgrading.
