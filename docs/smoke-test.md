# Owner smoke test: a fresh Personal app

**Goal:** in one fresh Spotify Developer app, complete PKCE login and make one read-only request as the owner. No Business/Extended Quota application, deployment, or client secret is needed.

## Before you start

- Use a Spotify account eligible to own a Development Mode app (current quota guidance requires the owner to have Premium).
- Have the repo checked out with the matching sample tree (currently being developed). Keep the Client ID in a local environment variable; do not put it in a public commit.
- Choose one sample and use that sample's exact callback, host, and port. For the desktop sample, register `http://127.0.0.1:8080/callback`; never substitute `localhost`. For the browser sample use its configured callback (`http://127.0.0.1:5173/callback` in this guide).

## Create the app

1. In the Spotify Developer Dashboard, create a new app and copy its Client ID.
2. Add the chosen exact callback URI to the redirect URI allowlist. Save the settings.
3. If the app has a user allowlist, add the owner account used for testing. The current Development Mode limit is five authorized users per app; new apps are also subject to the current endpoint restrictions.
4. Run `cd samples/desktop` (or `cd samples/js-browser`) and follow that directory's README for its exact install/start command. Set the Client ID using the documented local configuration method. Do not add a client secret.

## Sign in and verify

1. Start the sample and choose **Sign in with Spotify**.
2. Approve only `user-read-private` for the desktop profile walkthrough; the browser now-playing walkthrough also uses `user-read-currently-playing`.
3. Confirm Spotify returns to the registered callback and that the sample validates the OAuth `state`.
4. Expected result: the desktop sample prints the signed-in profile display name; the browser sample renders the profile/currently-playing data it requested.
5. Close the sample. Confirm the Client ID wasn't accidentally committed and tokens/verifiers were not printed in logs.

## If it fails

- **Redirect error:** compare the URI character-for-character, including port/path and trailing slash.
- **User not allowed:** verify the test account's email in the app allowlist and current mode.
- **Scope/401:** repeat consent with the required scope; do not paste a token into source.
- **403:** check if the endpoint is available to this app mode; extra scopes cannot override mode restrictions.
- **429:** honor `Retry-After`; if the body says `QUOTA_EXCEEDED`, stop and check the Dashboard/quota docs.
- **Refresh fails:** start a new user authorization instead of retrying an expired/revoked refresh token forever.

The current Spotify policy, mode limits, and endpoint availability can change; this is a smoke test for one owner's personal use, not a promise of general app access. See the [Spotify quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes), [redirect URI rules](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri), and [access-mode guide](guides/access-modes.md).
