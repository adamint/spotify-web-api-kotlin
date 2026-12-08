# Owner smoke test: a fresh Personal app

**Goal:** in one fresh Spotify Developer app, verify a browser PKCE read or create one private test playlist through the desktop sample. No Business/Extended Quota application, deployment, or client secret is needed.

## Before you start

- Use a Spotify account eligible to own a Development Mode app (current quota guidance requires the owner to have Premium).
- Have the repo checked out with the sample tree. Keep the Client ID in a local environment variable; do not put it in a public commit.
- Choose a sample and register its exact callback: desktop `http://127.0.0.1:8888/callback`, browser `http://127.0.0.1:8080/`, or mobile `spotify-sample://callback`.

## Create the app

1. In the Spotify Developer Dashboard, create a new app and copy its Client ID.
2. Add the chosen exact callback URI to the redirect URI allowlist. Save the settings.
3. If the app has a user allowlist, add the owner account used for testing. The current Development Mode limit is five authorized users per app; new apps are also subject to the current endpoint restrictions.
4. For browser, copy the sample config and run `./gradlew -p samples/js-browser jsBrowserDevelopmentRun`. For desktop, set `SPOTIFY_CLIENT_ID` and `SPOTIFY_ACCESS_TOKEN`, then run `./gradlew -p samples/desktop runJvm`. Do not add a client secret.

## Run and verify

1. For the browser, open `http://127.0.0.1:8080/`, choose **Sign in with Spotify**, and approve `user-read-currently-playing`. It validates `state` and displays the current track/artist or “Nothing is playing right now.”
2. For desktop, request `user-top-read` and `playlist-modify-private`, perform a PKCE authorization, and supply the resulting short-lived token as `SPOTIFY_ACCESS_TOKEN`. The sample prints a private playlist URL.
3. Close the sample. Confirm the Client ID wasn't accidentally committed and tokens/verifiers were not printed in logs.

## If it fails

- **Redirect error:** compare the URI character-for-character, including port/path and trailing slash.
- **User not allowed:** verify the test account's email in the app allowlist and current mode.
- **Scope/401:** repeat consent with the required scope; do not paste a token into source.
- **403:** check if the endpoint is available to this app mode; extra scopes cannot override mode restrictions.
- **429:** honor `Retry-After`; if the body says `QUOTA_EXCEEDED`, stop and check the Dashboard/quota docs.
- **Refresh fails:** start a new user authorization instead of retrying an expired/revoked refresh token forever.

The current Spotify policy, mode limits, and endpoint availability can change; this is a smoke test for one owner's personal use, not a promise of general app access. See the [Spotify quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes), [redirect URI rules](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri), and [access-mode guide](guides/access-modes.md).
