# API reference

The generated Dokka API reference is available at the established Pages route:

**[Browse the current Spotify API package reference](https://adamint.github.io/spotify-web-api-kotlin-docs/spotify-api-kotlin/com.adamratzman.spotify/index.html).**

The current site root is Dokka's package index; package and class pages live under `/spotify-api-kotlin/...`. The prepared manual publication workflow retains those paths and places the generated Dokka index at `/api-reference.html` when the guides eventually become the site root. See [Maintaining the documentation](maintaining.md) for the approval and legacy URL preservation process.

## Build locally

From the repository root, generate the Kotlin API reference:

```sh
./gradlew dokkaHtml
```

Output is written to `build/dokka/` so it does not overwrite the versioned Markdown source under `docs/`. This source tree is the canonical source for the new human-authored guides; the Pages repository is not changed or published by this task.

For exact current signatures, use the generated reference and the matching release tag. The upcoming SDK update will support the confirmed Spotify 2026 changes; its exact Kotlin names and release version are not yet available.
