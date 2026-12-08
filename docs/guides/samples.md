# Sample walkthroughs

These are short guided paths through the companion sample projects. The sample source is being developed separately and is expected at `samples/js-browser`, `samples/kmp-mobile`, and `samples/desktop`. Those directories and READMEs are not present on this branch's `main` base yet, so exact sample run commands and sample-specific callbacks must be synchronized when the sample changes land; do not guess a task name or register a different URI.

## Browser JavaScript: PKCE catalog/profile sample

1. Create or select a Spotify app, copy only the Client ID, and register the browser sample's exact callback URI. For the documented local setup, use `http://127.0.0.1:5173/callback`.
2. Add the signed-in test user to the app allowlist when required. For current Development Mode rules, the app owner also needs Premium.
3. In `samples/js-browser`, install dependencies and start the dev server using the README's exact commands once the sample lands.
4. Open the local URL printed by the server, choose **Sign in with Spotify**, approve `user-read-private` and/or `user-read-currently-playing`, then wait for the redirect.
5. Expected result: the sample's page renders the profile or currently playing item. If the callback is rejected, compare scheme, host, port, path, and trailing slash with the dashboard entry and the sample config.

The browser flow uses PKCE; no app secret belongs in `.env`, a public build variable, or source control. For a production URL, use HTTPS and register the production callback separately.

## KMP mobile: Android/iOS shared API

1. Open `samples/kmp-mobile` using Android Studio or its documented Gradle wrapper once the sample lands.
2. Set the sample Client ID and add the callback configured in its platform manifest/project to the Spotify app. Keep the Android/iOS callback values aligned with the sample's redirect URI.
3. Run the Android target on an emulator/device or the iOS target on a simulator/device, using the sample README's run target.
4. Tap sign in, grant only the displayed scopes, and return to the app.
5. Expected result: the sample renders the requested user data. If Android/iOS stays in the browser, verify its deep-link/app-link configuration before changing the Spotify redirect.

The shared library uses PKCE and contains no client secret. Follow platform documentation for Keychain/Keystore storage before persisting tokens.

## Desktop: local loopback PKCE

1. In `samples/desktop`, follow its README to set `SPOTIFY_CLIENT_ID` and start the sample once the sample lands.
2. Register the exact loopback callback printed/configured in that sample. Use `127.0.0.1`, not `localhost`.
3. Choose sign-in in the app; the system browser opens Spotify. Approve access and return through the loopback callback.
4. Expected result: the sample prints or displays the requested profile. If it times out, check that the callback listener is bound only to loopback and that it was started before opening the browser.

Desktop PKCE does not require the Spotify client secret. For the supported targets and engine setup, use the sample project's Gradle configuration.

## Before sharing a sample

Keep examples to one user unless the app has the appropriate Spotify access. Ask for the minimum scopes, explain why the app requests them, use official Spotify login/consent, and comply with Spotify's [Developer Policy](https://developer.spotify.com/policy). The recipes in this guide are implementation sketches, not distribution approval.
