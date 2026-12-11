# Choose an authorization flow

Choose the flow based on whether the app needs a Spotify user's data and whether it can protect a client secret.

| App | Flow | Library API |
|---|---|---|
| Trusted backend, public catalog only | Client Credentials | `SpotifyAppApi` |
| Backend that can protect its client secret and needs user data | Authorization Code | `SpotifyClientApi` |
| Browser, Android, desktop, or other public client that needs user data | Authorization Code with PKCE | `SpotifyClientApi` |

Client Credentials does not provide user-specific data or use user scopes. Never put a client secret in browser,
mobile, desktop, or other distributed application code. Request only the scopes the application needs.
Spotify refresh tokens can expire; handle reauthorization when a refresh fails.

Spotify is deprecating the Implicit Grant. Do not use it for a new application; migrate existing integrations to PKCE.
The library retains `SpotifyImplicitGrantApi` for compatibility during that migration.

See Spotify's [authorization guide](https://developer.spotify.com/documentation/web-api/concepts/authorization),
[PKCE flow](https://developer.spotify.com/personal/documentation/web-api/concepts/authorization-code-pkce-flow), and
[Implicit Grant migration guide](https://developer.spotify.com/documentation/web-api/tutorials/migration-implicit-auth-code).
Personal and Business endpoint availability is tracked in the [API compatibility ledger](../api-compatibility.md).
