# Rate limits and quota

Spotify can return **HTTP 429 Too Many Requests** for either a short-term rate limit or a Development Mode quota limit. The causes are different; a retry after a few seconds is correct only when the response indicates a retryable rate limit.

## Short-window rate limit

Spotify calculates the Web API rate limit over a rolling **30-second** window. The threshold varies by access mode and is not a fixed published request count. A 429 normally includes `Retry-After`, in seconds:

1. Honor `Retry-After`; do not immediately retry or fan out more requests.
2. Back off and add jitter when many clients may retry together.
3. Cache stable responses, avoid polling unchanged state, batch supported endpoints, and paginate only as needed.
4. Keep retry bounds and surface a useful error when the delay is too long.

`SpotifyApiOptions.retryWhenRateLimited` is enabled by default in 4.1.3. That version retries on any 429 after waiting for `Retry-After`; it does not inspect the response body for `QUOTA_EXCEEDED`, so it can keep retrying an exhausted development quota. Setting `retryWhenRateLimited = false` avoids that retry loop when the header is present and throws `SpotifyRatelimitedException`, but 4.1.3 does not expose the quota reason through that exception and assumes the header is present. Upgrade to the SDK version with quota-aware handling when available; do not wrap 4.1.3 calls in another unbounded retry loop.

The upcoming SDK update treats `QUOTA_EXCEEDED` as a terminal quota error and caps retries for short-window 429s while honoring `Retry-After`. Check the SDK release notes for availability and exact error types.

```kotlin
val api = spotifyClientPkceApi(
    clientId,
    redirectUri,
    authorizationCode,
    codeVerifier
) {
    retryWhenRateLimited = false
}.build()
```

## Development Mode quota limit

The development quota is an app/developer access limit, separate from the rolling window. Spotify's quota-mode docs identify an exhausted development quota with a 429 body containing `reason: "QUOTA_EXCEEDED"`. A short sleep will not restore this quota. Stop retrying, reduce usage, confirm the app's mode and current dashboard status, and request eligible access if the app genuinely qualifies.

Because Spotify may change policy and quota response details, inspect the current [quota-mode page](https://developer.spotify.com/documentation/web-api/concepts/quota-modes) when diagnosing a production incident.

## Example response handling

```text
HTTP 429
Retry-After: 3
```

Wait at least three seconds before retrying this short-window case. A body with `reason: "QUOTA_EXCEEDED"` is not fixed by that delay; surface it to the owner/operator and stop the retry loop.

## Keep request volume small

- Cache catalog responses and use the SDK cache unless freshness requires otherwise.
- Poll playback conservatively; request current playback only while a display is active.
- Prefer one bulk call where the endpoint supports it instead of repeated single-item calls.
- Avoid duplicate requests from UI recomposition or concurrent timers.
- Read [Spotify rate limits](https://developer.spotify.com/documentation/web-api/concepts/rate-limits) and [quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes).
