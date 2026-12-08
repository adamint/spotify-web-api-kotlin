# API reference

The generated Dokka API reference is available at the established Pages route:

**[Browse the current Spotify API package reference](https://adamint.github.io/spotify-web-api-kotlin-docs/spotify-api-kotlin/com.adamratzman.spotify/index.html).**

The current site root is Dokka's package index; package and class pages live under `/spotify-api-kotlin/...`. When the human-authored site is eventually published at the root, copy the old Dokka index to `/spotify-api-kotlin/index.html` and retain the generated `/spotify-api-kotlin/...` package/class paths. Add redirects for any paths that must move; do not remove the existing reference subtree.

## Build locally

From the repository root, generate the Kotlin API reference:

```sh
./gradlew dokkaHtml
```

Output is written to `build/dokka/` so it does not overwrite the versioned Markdown source under `docs/`. This source tree is the canonical source for the new human-authored guides; the Pages repository is not changed or published by this task.

For exact current signatures, use the generated reference and the matching release tag. The new Spotify 2026 endpoint names mentioned in the migration guide are provisional for the Kotlin SDK until a release confirms them.
