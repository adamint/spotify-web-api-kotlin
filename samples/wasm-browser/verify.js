async page => {
    await page.getByText("PASS: Wasm SDK HTTP; Offline Sample Artist", { exact: true })
        .waitFor({ timeout: 15_000 });
    const responses = await page.evaluate(() => performance.getEntriesByType("resource")
        .map(({ name, responseStatus }) => ({ name, responseStatus })));
    for (const suffix of [".wasm", "/v1/artists/sample-artist"]) {
        if (!responses.some(r => r.name.endsWith(suffix) && r.responseStatus === 200)) {
            throw new Error(`Missing HTTP 200 response for ${suffix}: ${JSON.stringify(responses)}`);
        }
    }
    return true;
}
