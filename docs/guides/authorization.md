# Choose an authorization flow

Choose the flow based on whether the app needs a Spotify user's data and whether it can protect a client secret.

| App | Flow | Library API |
|---|---|---|
| Trusted backend, public catalog only | Client Credentials | `SpotifyAppApi` |
| Backend that can protect its client secret and needs user data | Authorization Code | `SpotifyClientApi` |
| Browser, Android, desktop, or other public client that needs user data | Authorization Code with PKCE | `SpotifyClientApi` |

Client Credentials does not provide user-specific data or use user scopes. Never put a client secret in browser,
mobile, desktop, or other distributed application code. Request only the scopes the application needs.
Spotify [refresh tokens expire six months after authorization](https://developer.spotify.com/personal/documentation/web-api/concepts/refresh-tokens).
Refreshing the access token does not extend that window. If Spotify returns `400 invalid_grant`, the SDK throws
`ReAuthenticationNeededException`. Discard the stored grant and start a new authorization flow.

To resume a session from a stored refresh token alone, pass it as `refreshTokenString`. `build()` exchanges it
for a new access token right away, so a rejected grant fails there instead of on the first request:

```kotlin
val api = spotifyClientApi(clientId, clientSecret, redirectUri, SpotifyUserAuthorization(refreshTokenString = stored)).build()
// PKCE clients: spotifyClientPkceApi(clientId, redirectUri, SpotifyUserAuthorization(refreshTokenString = stored))
```

Spotify [removed Implicit Grant on November 27, 2025](https://developer.spotify.com/blog/2025-10-14-reminder-oauth-migration-27-nov-2025).
If your app still requests `response_type=token` or reads `access_token` from the callback fragment, switch to PKCE.

## Redirect URIs

Register the redirect URI in the Spotify dashboard. Use HTTPS or a custom scheme such as `myapp://callback`.
HTTP is allowed only for loopback IP literals, such as `http://127.0.0.1:8888/callback` or
`http://[::1]:8888/callback`. Spotify rejects `localhost`.

## Authorization Code with PKCE

Generate a new code verifier and state for each login, and keep both until the callback.
`getSpotifyPkceCodeVerifier()` and `getSpotifyAuthorizationState()` use a secure random source on every platform:

```kotlin
val codeVerifier = getSpotifyPkceCodeVerifier()
val state = getSpotifyAuthorizationState()
val redirectUri = "http://127.0.0.1:8888/callback"
val authorizationUrl = getSpotifyPkceAuthorizationUrl(
    SpotifyScope.UserReadPrivate,
    clientId = clientId,
    redirectUri = redirectUri,
    codeChallenge = getSpotifyPkceCodeChallenge(codeVerifier),
    state = state
)
```

Open `authorizationUrl` in the browser. Read `code` and `state` from the callback query string, not the fragment.
Reject the callback if the state doesn't match. In a coroutine, exchange the code using the original verifier:

```kotlin
val api = spotifyClientPkceApi(clientId, redirectUri, code, codeVerifier).build()
```

On Android, `AbstractSpotifyPkceLoginActivity` handles this flow. See the
[Android setup guide](kotlin-development.md#android-pkce).

See Spotify's [authorization guide](https://developer.spotify.com/documentation/web-api/concepts/authorization) and
[PKCE flow](https://developer.spotify.com/personal/documentation/web-api/concepts/authorization-code-pkce-flow).
For SDK changes, see [Moving off Implicit Grant](migration.md#moving-off-implicit-grant-in-500).
Personal and Business endpoint availability is tracked in the [API compatibility ledger](../api-compatibility.md).
