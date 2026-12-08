# Choose an authorization flow

Choose from the data your app needs and where its code runs. Never choose a flow just to bypass user consent or app access policy.

| Flow | Who authenticates | Can call user endpoints? | Secret allowed? | Good fit |
| --- | --- | --- | --- | --- |
| Client Credentials | The app | No; public/catalog data only | Yes, server-side only | Backend metadata service or trusted script |
| Authorization Code with PKCE | A Spotify user | Yes, for granted scopes | No | Browser, mobile, desktop, or another public client |
| Authorization Code | A Spotify user | Yes, for granted scopes | Yes, in a protected backend | Server-rendered web app with a secure server |

Spotify's current authorization docs recommend PKCE when a client secret cannot be kept confidential. The old Implicit Grant is deprecated; use PKCE instead.

## Client Credentials

Use this only when no user identity is needed. The client secret and token request belong on a trusted server; the resulting `SpotifyAppApi` provides public/catalog endpoints, not `/me`, private playlists, playback, or user profile data.

```kotlin
import com.adamratzman.spotify.spotifyAppApi

val api = spotifyAppApi(
    clientId = System.getenv("SPOTIFY_CLIENT_ID")!!,
    clientSecret = System.getenv("SPOTIFY_CLIENT_SECRET")!!
).build()

val results = api.search.searchTrack("ambient electronic", limit = 5)
```

Never put this snippet in browser, mobile, or downloadable desktop code.

## Authorization Code with PKCE

Use PKCE for browser, mobile, and desktop clients. Create a verifier and S256 challenge, include `state`, redirect the user to Spotify, validate `state` on return, and exchange the one-time authorization code using the original verifier. No client secret is needed.

The SDK can exchange the callback code and verifier:

```kotlin
val api = spotifyClientPkceApi(
    clientId = clientId,
    redirectUri = registeredRedirectUri,
    authorizationCode = callbackCode,
    pkceCodeVerifier = originalVerifier
).build()
```

Set the callback in the dashboard and request scopes in the authorization request. Do not store a secret in the app to use standard Authorization Code instead.

## Authorization Code (confidential client)

Use the standard Authorization Code flow only in a server-side app that can protect its client secret. The backend creates an authorization URL with a random `state`, validates the callback, exchanges the code server-to-server, and stores tokens securely. Do not send the client secret to a user's browser.

## Scopes

Request the narrowest set needed for the screen:

| Feature | Scope examples |
| --- | --- |
| Read a user's private profile | `user-read-private` |
| Read current playback | `user-read-currently-playing` or `user-read-playback-state` |
| Read private playlists | `playlist-read-private` |
| Modify public playlists | `playlist-modify-public` |
| Modify private playlists | `playlist-modify-private` |

Scopes are consent, not endpoint entitlements: access mode, user account, endpoint availability, and Spotify policy still apply. Read [Spotify's scope list](https://developer.spotify.com/documentation/web-api/concepts/scopes) and [authorization overview](https://developer.spotify.com/documentation/web-api/concepts/authorization) before release.

## Redirect URI rules

- HTTPS is required for public callbacks; loopback IP literals such as `http://127.0.0.1:8080/callback` are valid for local development.
- Do not use `localhost` for a loopback URI.
- Native apps may use a unique custom URL scheme, for example `com.example.app://callback`; register and configure the same scheme on the platform.
- Redirect URI strings must match the dashboard entry exactly. Validate and consume `state`; reject errors and mismatches.

See Spotify's [redirect URI documentation](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri) for the current full rules.
