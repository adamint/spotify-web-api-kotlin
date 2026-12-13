async page => {
    const base = "http://127.0.0.1:8765";
    const cors = { "access-control-allow-origin": base };
    const authorize = /^https:\/\/accounts\.spotify\.com\/authorize\/?\?/;
    await page.route(authorize, route => route.fulfill({ body: "Authorization intercepted" }));
    let exchanges = 0;
    await page.route("https://accounts.spotify.com/api/token", route => {
        exchanges++;
        const body = new URLSearchParams(route.request().postData());
        if (body.get("code") !== "sample-code" || !/^[0-9a-f]{64}$/.test(body.get("code_verifier"))) {
            return route.fulfill({ status: 400, headers: cors, json: { error: "invalid_grant" } });
        }
        return route.fulfill({
            headers: cors,
            json: { access_token: "sample-access-token", token_type: "Bearer", expires_in: 3600, scope: "user-library-read" },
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
        scope: "user-library-read",
    })) {
        if (searchParams.get(name) !== expected) throw new Error(`Wrong ${name}: ${searchParams.get(name)}`);
    }
    if (!/^[0-9a-f]{64}$/.test(searchParams.get("state")) || !/^[A-Za-z0-9_-]{43}$/.test(searchParams.get("code_challenge"))) {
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
    await page.route(/^https:\/\/api\.spotify\.com\/v1\/me(?:\/tracks\?.*)?$/, route => {
        if (route.request().headers().authorization !== "Bearer sample-access-token") {
            throw new Error("SDK did not use the access token");
        }
        const { pathname, href } = new URL(route.request().url());
        return route.fulfill({
            headers: cors,
            json: pathname === "/v1/me" ? {
                id: "sample-listener", display_name: "Sample Listener", uri: "spotify:user:sample-listener",
                href: `${href}/sample-listener`, external_urls: {}, type: "user",
            } : { href, items: [], limit: 20, offset: 0, next: null, total: 0 },
        });
    });
    await page.goto(callback.href);
    const status = page.locator("#spotify-login-status");
    await status.filter({ hasText: "Signed in as Sample Listener" }).filter({ hasText: "No saved tracks." }).waitFor();
    if (exchanges !== 1) throw new Error("Expected one code exchange");
    await page.reload();
    await status.filter({ hasText: "Signed in as Sample Listener" }).waitFor();
    await page.getByRole("button", { name: "Sign out" }).click();
    await status.filter({ hasText: "Signed out." }).waitFor();
    await page.reload();
    await status.filter({ hasText: "Not signed in." }).waitFor();
    return true;
}
