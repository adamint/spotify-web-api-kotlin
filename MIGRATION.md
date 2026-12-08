# Migration notes: 4.1.3 to the next release

The next release keeps the existing Maven coordinates (`com.adamratzman:spotify-api-kotlin`). Use the version published for that release in place of `4.1.3`; this branch's snapshot version is not a published artifact.

## Spotify API changes

- Playlist objects now expose `items`, matching Spotify's current playlist response field and `/items` endpoints. The existing `tracks` property remains available but is deprecated; migrate reads and writes to `items`. Deserialization accepts both `items` and the legacy `tracks` response key.
- Playlist creation now targets `/me/playlists`. Spotify creates playlists only for the authenticated user; omit the deprecated `user` argument. Supplying a user ID now fails instead of calling the removed user-scoped route.
- Saved-library writes and contains checks use Spotify URIs with `/me/library` endpoints and are sent in batches of at most 40 URIs. Existing ID inputs remain accepted and are converted to URIs.
- Search defaults to 5 results and accepts limits from 1 through 10, matching Spotify's current development-mode constraints. Requests outside this range fail locally.
- Playback queue and currently-playing calls now require their corresponding Spotify scopes. Reauthorize users if their existing grant lacks them.

## Authentication and request handling

- Token expiration is measured from token issuance and includes a 30-second refresh safety margin. Refresh responses that omit a refresh token or granted scopes retain those values from the previous token.
- PKCE refresh requests do not send a client secret; OAuth form values and authorization URL parameters are encoded. Applications should continue to store the original PKCE verifier securely and supply it when completing authorization.
- A rejected refresh token (`invalid_grant`) now raises `RefreshTokenRejectedException`; prompt the user to authorize again rather than retrying the same refresh token.
- A 401 response triggers at most one automatic refresh and replay. Applications that disable automatic refresh must handle authentication failures themselves.
- Short-window 429 responses are retried at most twice when `Retry-After` is present and no longer than 30 seconds. Missing or longer retry windows fail with `SpotifyRatelimitedException`. `QUOTA_EXCEEDED` fails immediately with `SpotifyQuotaExceededException`; it is not a transient rate limit.

## Build and verification

The build now uses the updated Kotlin, Gradle, Android Gradle Plugin, Ktor, and Dokka versions declared in `gradle.properties` and the wrapper properties. Run `./gradlew --no-daemon -PfastJvm=true fastTest` for the credential-free JVM regression suite without configuring Android; the complete target matrix remains a separate CI workflow.

Android remains on AGP 8 with the existing `com.android.library` target. Migration to the Android-KMP plugin and AGP 9 is a separate follow-up; Android builds must be verified with access to Google Maven.
