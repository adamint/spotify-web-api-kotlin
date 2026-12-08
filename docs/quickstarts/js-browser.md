# JavaScript browser quickstart (PKCE)

Use the Authorization Code with PKCE flow in a browser. A browser bundle is public: a Spotify client secret must never appear in JavaScript, build-time environment variables, source maps, or browser storage.

## Gradle setup

In the Kotlin Multiplatform build, add this to `commonMain`:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.adamratzman:spotify-api-kotlin-core:4.1.3")
        }
    }
}
```

## Register an app and callback

1. Create a Spotify Developer app and copy its **Client ID** (not a client secret).
2. Register exactly `http://127.0.0.1:8080/` as a redirect URI for the local browser sample. Spotify requires an exact match; use `127.0.0.1`, not `localhost`.
3. Add the Spotify account that will test the app to its user allowlist if the Dashboard requires it.
4. Request `user-read-currently-playing` for the browser sample.

For production, use an HTTPS callback you control and register that exact URL. PKCE protects authorization-code exchange; it does not make arbitrary third-party JavaScript trustworthy.

## PKCE flow outline

Generate a cryptographically random verifier (43–128 allowed characters), hash it with SHA-256, base64url-encode the digest without padding, and send that challenge to Spotify. Keep the verifier in memory or session-scoped storage until the callback returns. Validate the OAuth `state` value before exchanging the code.

```javascript
const base64Url = (bytes) =>
  btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");

const verifierBytes = crypto.getRandomValues(new Uint8Array(32));
const codeVerifier = base64Url(verifierBytes);
const digest = await crypto.subtle.digest(
  "SHA-256",
  new TextEncoder().encode(codeVerifier)
);
const codeChallenge = base64Url(new Uint8Array(digest));

const state = crypto.randomUUID();
sessionStorage.setItem("spotify_pkce_verifier", codeVerifier);
sessionStorage.setItem("spotify_oauth_state", state);

const authorize = new URL("https://accounts.spotify.com/authorize");
authorize.search = new URLSearchParams({
  client_id: clientId,
  response_type: "code",
  redirect_uri: "http://127.0.0.1:8080/",
  scope: "user-read-currently-playing",
  code_challenge_method: "S256",
  code_challenge: codeChallenge,
  state,
});
window.location.assign(authorize);
```

`base64Url` above means standard Base64 converted to URL-safe Base64 (`+` → `-`, `/` → `_`) with trailing `=` removed. On callback, reject OAuth `error` responses and a missing or mismatched `state`; then pass the returned code and the saved verifier to the library:

```kotlin
val api = spotifyClientPkceApi(
    clientId = clientId,
    redirectUri = "http://127.0.0.1:8080/",
    authorizationCode = codeFromCallback,
    pkceCodeVerifier = verifierFromSession
).build()
```

Delete the verifier and state after exchange. The library exchanges the code and manages refresh for the PKCE client API. Reauthorize when Spotify invalidates a refresh token; the refresh-token lifecycle is subject to platform policy and may require renewed consent.

## Try the browser sample

Copy `samples/js-browser/src/jsMain/resources/config.example.js` to `samples/js-browser/src/jsMain/resources/config.js`, set `window.SPOTIFY_CLIENT_ID` in the ignored local file, then run from the repository root:

```sh
./gradlew -p samples/js-browser jsBrowserDevelopmentRun
```

Open `http://127.0.0.1:8080/`, choose **Sign in with Spotify**, approve access, and return to the page. It shows the current track and artist or “Nothing is playing right now.” The sample stores its short-lived user token in `sessionStorage` and contains no client secret. Its build dependencies are independently pinned in the sample project; see [Maintaining the documentation](../maintaining.md) for the main SDK toolchain.

## More

- [Authorization flow selection](../guides/authorization.md)
- [Spotify PKCE flow](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow)
- [Spotify redirect URI rules](https://developer.spotify.com/documentation/web-api/concepts/redirect_uri)
