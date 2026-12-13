async page => {
    const base = "http://127.0.0.1:8765";
    const key = "spotify-sample.fixture-token";
    const readToken = () => page.evaluate(key => JSON.parse(sessionStorage.getItem(key)), key);
    const updateToken = fields => page.evaluate(({ key, fields }) => {
        sessionStorage.setItem(key, JSON.stringify({ ...JSON.parse(sessionStorage.getItem(key)), ...fields }));
    }, { key, fields });
    const text = (id, value) => page.locator(`#${id}`).filter({ hasText: value }).waitFor({ timeout: 15_000 });
    const click = name => page.getByRole("button", { name, exact: true }).click({ timeout: 15_000 });
    const response = (path, status, method = "GET") => page.waitForResponse(r =>
        r.url().startsWith(`${base}${path}`) && r.status() === status && r.request().method() === method,
        { timeout: 15_000 });
    async function clickAndCheck(name, path, status, method) {
        await Promise.all([response(path, status, method), click(name)]);
    }

    await page.goto(`${base}/`);
    await text("fixture-mode", "Uses a local HTTP fixture");
    await text("profile-name", "Offline Spotify Listener");
    await page.getByRole("img", { name: "Profile avatar" }).waitFor();
    await page.waitForFunction(() => document.querySelector("#profile-avatar").naturalWidth > 0);
    await text("saved-list", "Offline Sample Track");
    await text("top-list", "Offline Sample Artist");
    await text("playlist-list", "Offline Sample Playlist");
    await clickAndCheck("Load more saved tracks", "/v1/me/tracks?limit=1&offset=1", 200);
    await text("saved-list", "Offline Second Track");
    await clickAndCheck("Load more playlists", "/v1/me/playlists?limit=1&offset=1", 200);
    await text("playlist-list", "Offline Second Playlist");
    for (const id of ["saved-list", "playlist-list"]) {
        if (await page.locator(`#${id} li`).count() !== 2) throw new Error(`Wrong accumulated items for ${id}`);
    }

    const query = page.getByLabel("Track or artist name");
    await click("Search");
    await text("search-tracks", "Offline Sample Track");
    await text("search-artists", "Offline Sample Artist");
    await query.fill("no results");
    await click("Search");
    await text("search-status", "No tracks or artists found.");
    await query.fill("unavailable");
    await click("Search");
    await text("search-status", "HTTP 403");
    await query.fill("sample");
    await click("Search");
    await text("search-tracks", "Offline Sample Track");

    await text("player-status", "Playing: Offline Sample Track");
    for (const [name, action, method] of [["Play", "play", "PUT"], ["Pause", "pause", "PUT"], ["Next", "next", "POST"]]) {
        await clickAndCheck(name, `/v1/me/player/${action}`, 404, method);
        await text("player-status", "No active Spotify device");
    }
    await click("Check playback");
    await text("player-status", "Playing: Offline Sample Track");

    const initial = await readToken();
    const expire = token => token.received_at_ms + token.expires_in * 1000;
    await clickAndCheck("Force token refresh", "/fixture/token", 200, "POST");
    await text("refresh-status", "Token refreshed.");
    const refreshed = await readToken();
    if (refreshed.access_token !== "offline-refreshed-token" ||
        refreshed.refresh_token !== initial.refresh_token || !(expire(refreshed) > expire(initial))) {
        throw new Error("Refresh did not persist the replacement token, grant and later expiry");
    }
    await text("token-expiry", new Date(expire(refreshed)).toISOString().slice(0, 19));
    await page.reload();
    await text("profile-name", "Offline Spotify Listener");
    if (expire(await readToken()) !== expire(refreshed)) throw new Error("Reload changed the saved token expiry");

    await updateToken({ received_at_ms: 1 });
    await Promise.all([response("/fixture/token", 200, "POST"), page.reload()]);
    await text("profile-name", "Offline Spotify Listener");
    if (expire(await readToken()) <= Date.now()) throw new Error("SDK did not renew the expired token");

    await updateToken({ refresh_token: "fixture-invalid-grant" });
    await page.reload();
    await text("profile-name", "Offline Spotify Listener");
    await clickAndCheck("Force token refresh", "/fixture/token", 400, "POST");
    await text("spotify-login-status", "Sign in again.");
    await page.locator("#dashboard").waitFor({ state: "hidden" });
    if (await readToken() !== null) throw new Error("Rejected refresh grant was not cleared");
    await click("Restart fixture session");
    await text("profile-name", "Offline Spotify Listener");
    return true;
}
