# Troubleshooting

| Symptom | Likely cause | What to check |
| --- | --- | --- |
| `INVALID_CLIENT` / token exchange fails | Wrong Client ID, secret in the wrong flow, or code/verifier mismatch | Use the Client ID from the same app; PKCE must exchange with the original verifier; client secret only on a confidential backend. |
| `INVALID_GRANT` | Reused/expired authorization code, redirect mismatch, or invalidated refresh token | Auth codes are one-use; match the redirect URI exactly; start a fresh PKCE authorization. The current platform may require user reauthorization when refresh credentials expire. |
| Redirect URI mismatch | Scheme, host, port, path, or slash differs | Compare the exact encoded URI used in authorize and token requests with the Dashboard value. For loopback, use `127.0.0.1`, not `localhost`; use an HTTPS callback in production. |
| `403` on a user endpoint | Missing scope, user/app access restriction, or endpoint unavailable in the app's mode | Reauthorize with the minimum required scope, verify the user allowlist, and check the current quota-mode endpoint list. A broader scope cannot override app-mode policy. |
| `401` after token expiry or `RefreshTokenExpiredException` | Token not refreshed, refresh token expired/revoked, or wrong authorization context | Refresh tokens expire after six months. The upcoming SDK update exposes `RefreshTokenExpiredException`; restart user authorization, securely replace stored credentials, and never log tokens. Version 4.1.3 does not provide that exception. |
| `429` | Rate window or exhausted development quota | Honor `Retry-After` for short-term limits; if the body says `QUOTA_EXCEEDED`, stop retrying. The upcoming SDK update caps short-window retries and fails explicitly for exhausted quota; see [Rate limits and quota](rate-limits.md) for the 4.1.3 caveat. |
| Private playlist is missing | The request is unauthenticated or lacks playlist access | Use a user-authorized client API with the needed playlist-read scope; confirm the signed-in user and playlist ownership/collaboration. |
| Playback endpoint says no active device | No Spotify Connect device is active, or playback is unavailable | Open Spotify on a supported device, select it as active, and retry once. Check Premium/endpoint eligibility and the required playback scope. |
| `ClassNotFound` / missing Ktor engine | Target does not have a supported engine on the runtime classpath | Add the Ktor engine for the app's JVM/Android/Native target; see the platform sample. |

## Safe debugging

Log the HTTP status, endpoint path, request ID if available, and redacted response metadata. Never log OAuth authorization codes, state-verifier pairs, access/refresh tokens, or the client secret. Check [Spotify's authorization docs](https://developer.spotify.com/documentation/web-api/concepts/authorization) and the [Dokka reference](../reference.md) before assuming a wrapper method has the same requirements as an old endpoint.
