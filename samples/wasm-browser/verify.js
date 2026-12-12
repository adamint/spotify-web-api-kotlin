async page => {
    const query = page.getByLabel("Artist name");
    const search = page.getByRole("button", { name: "Search" });
    async function check(value, status, message) {
        await query.fill(value);
        await search.click();
        await page.locator(`[role="status"][data-status="${status}"]`)
            .filter({ hasText: message }).waitFor({ timeout: 15_000 });
    }
    await check("sample", "passed", "Offline Sample Artist, Offline Second Artist. Genres: sample");
    await check("no results", "empty", "No artists found.");
    await check("unavailable", "failed", "Could not load catalog");
    await check("sample", "passed", "Offline Second Artist");
    const responses = await page.evaluate(() => performance.getEntriesByType("resource")
        .map(({ name, responseStatus }) => ({ name, responseStatus })));
    for (const pattern of [/\.wasm$/, /\/v1\/search\?.*offset=1/, /\/v1\/artists\/sample-artist$/]) {
        if (!responses.some(r => pattern.test(r.name) && r.responseStatus === 200)) {
            throw new Error(`Missing HTTP 200 response for ${pattern}: ${JSON.stringify(responses)}`);
        }
    }
    return true;
}
