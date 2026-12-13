async page => {
    const base = "http://127.0.0.1:8765";
    const cors = { "access-control-allow-origin": base };
    const scopes = ["user-library-read", "user-top-read", "playlist-read-private", "user-read-playback-state",
        "user-modify-playback-state", "user-read-currently-playing"];
    const authorize = /^https:\/\/accounts\.spotify\.com\/authorize\/?\?/;
    await page.route(authorize, route => route.fulfill({ body: "Authorization intercepted" }));
    let exchanges = 0;
    let refreshes = 0;
    let rejectRefresh = false;
    await page.route("https://accounts.spotify.com/api/token", route => {
        const body = new URLSearchParams(route.request().postData());
        if (body.get("grant_type") === "refresh_token") {
            refreshes++;
            if (rejectRefresh || body.get("refresh_token") !== "sample-refresh-token" ||
                body.get("client_id") !== "test-browser-client") {
                return route.fulfill({ status: 400, headers: cors, json: { error: "invalid_grant" } });
            }
            return route.fulfill({
                headers: cors, json: { access_token: "sample-refreshed-token", token_type: "Bearer", expires_in: 7200 },
            });
        }
        exchanges++;
        if (body.get("code") !== "sample-code" || !/^[A-Za-z0-9_-]{128}$/.test(body.get("code_verifier"))) {
            return route.fulfill({ status: 400, headers: cors, json: { error: "invalid_grant" } });
        }
        return route.fulfill({
            headers: cors,
            json: { access_token: "sample-access-token", refresh_token: "sample-refresh-token",
                token_type: "Bearer", expires_in: 3600, scope: scopes.join(" ") },
        });
    });
    await page.goto(`${base}/?clientId=test-browser-client`);
    const signIn = page.getByRole("button", { name: "Sign in with Spotify" });
    const request = page.waitForRequest(authorize);
    await signIn.click();
    const { searchParams } = new URL((await request).url());
    for (const [name, expected] of Object.entries({
        response_type: "code",
        code_challenge_method: "S256",
        redirect_uri: `${base}/callback`,
        client_id: "test-browser-client",
    })) {
        if (searchParams.get(name) !== expected) throw new Error(`Wrong ${name}: ${searchParams.get(name)}`);
    }
    if (searchParams.get("scope").split(" ").sort().join() !== scopes.sort().join()) {
        throw new Error("Wrong account scopes");
    }
    if (!/^[A-Za-z0-9_-]{43}$/.test(searchParams.get("state")) || !/^[A-Za-z0-9_-]{43}$/.test(searchParams.get("code_challenge"))) {
        throw new Error("Missing or malformed PKCE state/challenge");
    }
    await page.goto(`${base}/callback?code=x&state=WRONG`);
    await page.getByText(/state mismatch/).waitFor();
    await signIn.waitFor();
    if (exchanges !== 0) throw new Error("A mismatched callback was exchanged");
    if (new URL(page.url()).pathname !== "/" || new URL(page.url()).search) {
        throw new Error("Callback parameters were not cleared");
    }

    // Intercept the whole flow so neither CI nor local checks need a Spotify account.
    const nextRequest = page.waitForRequest(authorize);
    await signIn.click();
    const { searchParams: pending } = new URL((await nextRequest).url());
    const callback = new URL(`${base}/callback`);
    callback.search = new URLSearchParams({ code: "sample-code", state: pending.get("state") });
    const fixtureRequests = [];
    await page.route(`${base}/v1/**`, route => {
        fixtureRequests.push(route.request().url());
        return route.abort();
    });
    let searches = 0;
    await page.route("https://api.spotify.com/v1/**", route => {
        if (route.request().headers().authorization !== `Bearer sample-${refreshes ? "refreshed" : "access"}-token`) {
            throw new Error("SDK did not use the access token");
        }
        const { pathname, href } = new URL(route.request().url());
        const empty = { href, items: [], limit: 20, offset: 0, next: null, total: 0 };
        const responses = {
            "/v1/me": {
                id: "sample-listener", display_name: "Sample Listener", uri: "spotify:user:sample-listener",
                href: `${href}/sample-listener`, external_urls: {}, type: "user",
            },
            "/v1/me/tracks": empty,
            "/v1/me/playlists": empty,
            "/v1/me/top/artists": empty,
            "/v1/me/player/devices": { devices: [] },
            "/v1/search": { artists: empty, tracks: empty },
        };
        if (pathname === "/v1/search") searches++;
        if (pathname === "/v1/me/player/currently-playing") return route.fulfill({ headers: cors, status: 204 });
        if (pathname === "/v1/me/player/play") {
            return route.fulfill({
                headers: cors, status: 403,
                json: { error: { status: 403, message: "Premium required", reason: "PREMIUM_REQUIRED" } },
            });
        }
        return route.fulfill({ headers: cors, json: responses[pathname] });
    });
    await page.goto(callback.href);
    const status = page.locator("#spotify-login-status");
    const profile = page.locator("#profile-name").filter({ hasText: "Sample Listener" });
    await profile.waitFor();
    await page.locator("#fixture-mode").waitFor({ state: "hidden" });
    if (exchanges !== 1) throw new Error("Expected one code exchange");

    const liveTokenKey = "spotify-sample.live-token";
    const stateKey = "spotify-sample.state";
    const verifierKey = "spotify-sample.verifier";
    const expectedSession = await page.evaluate(({ liveTokenKey, stateKey, verifierKey }) => {
        sessionStorage.setItem(stateKey, "pending-state");
        sessionStorage.setItem(verifierKey, "a".repeat(64));
        return Object.fromEntries([liveTokenKey, stateKey, verifierKey].map(key => [key, sessionStorage.getItem(key)]));
    }, { liveTokenKey, stateKey, verifierKey });
    await page.goto(`${base}/callback?code=x&state=WRONG`);
    await status.filter({ hasText: "state mismatch" }).waitFor();
    const changedKeys = await page.evaluate(expected => Object.keys(expected)
        .filter(key => sessionStorage.getItem(key) !== expected[key]), expectedSession);
    if (changedKeys.length) throw new Error(`Mismatched callback mutated session storage: ${changedKeys.join(", ")}`);
    if (exchanges !== 1) throw new Error("A mismatched callback was exchanged");
    await profile.waitFor();
    await status.filter({ hasText: "state mismatch" }).waitFor();

    await page.getByRole("button", { name: "Search", exact: true }).click();
    await page.locator("#search-status").filter({ hasText: "No tracks or artists found." }).waitFor();
    if (searches !== 1 || fixtureRequests.length) throw new Error("Signed-in search did not use Spotify exclusively");
    await page.getByRole("button", { name: "Play", exact: true }).click();
    await page.locator("#player-status").filter({ hasText: "Playback controls require Spotify Premium." }).waitFor();
    await page.getByRole("button", { name: "Force token refresh" }).click();
    await page.locator("#refresh-status").filter({ hasText: "Token refreshed." }).waitFor();
    if (refreshes !== 1) throw new Error("Expected a PKCE refresh using the SDK");
    await page.reload();
    await profile.waitFor();
    const savedToken = await page.evaluate(key => JSON.parse(sessionStorage.getItem(key)), liveTokenKey);
    if (savedToken.refresh_token !== "sample-refresh-token" || savedToken.access_token !== "sample-refreshed-token") {
        throw new Error("Live token and refresh grant were not persisted");
    }
    await page.getByRole("button", { name: "Sign out" }).click();
    await status.filter({ hasText: "Signed out." }).waitFor();
    await page.reload();
    await status.filter({ hasText: "Not signed in." }).waitFor();

    // Restore an expired session with a rejected grant and exercise the SDK's re-authorization path.
    rejectRefresh = true;
    await page.evaluate(({ key, token }) => sessionStorage.setItem(key, JSON.stringify({ ...token, received_at_ms: 1 })),
        { key: liveTokenKey, token: savedToken });
    await page.reload();
    await status.filter({ hasText: "Spotify session needs authorization again." }).waitFor();
    if (await page.evaluate(key => sessionStorage.getItem(key), liveTokenKey) !== null) {
        throw new Error("Live session was not cleared after re-authorization was required");
    }
    return true;
}
