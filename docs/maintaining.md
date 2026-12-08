# Maintaining the documentation

The human-authored site is versioned in this repository under `docs/`. Its navigation and theme are in `mkdocs.yml`. The existing `adamint/spotify-web-api-kotlin-docs` Pages repository contains generated Dokka HTML, assets, and package pages, not an independent Markdown source tree; no authored Markdown was found to import. The related-repository inventory found no other Spotify documentation repository under `adamint`.

## Local preview

From the repository root:

```sh
python3 -m venv /tmp/spotify-web-api-kotlin-docs-venv
source /tmp/spotify-web-api-kotlin-docs-venv/bin/activate
python -m pip install -r requirements-docs.txt
mkdocs serve
```

For a static build run `mkdocs build --strict`; it writes to `build/docs-site/`. Generate the API reference separately with `./gradlew dokkaGeneratePublicationHtml`, which writes to `build/dokka/`. The SDK upgrade branch uses JDK 17, Gradle 8.14.8, Kotlin 2.4.21, AGP 8.13.2, Dokka 2.2.0, and Ktor 3.6.2. The independent sample projects currently pin older Kotlin/Ktor versions in their own build files; reconcile those pins before combining the sample and SDK-upgrade branches.

## Future Pages publication

The manually dispatched **Build and publish documentation** workflow builds the guides and Dokka reference without publishing by default. To enable a later publication:

1. A repository administrator must create the `docs-publish` environment and configure required reviewers, so the publish job requires the owner's approval.
2. Provide `DOCS_DEPLOY_TOKEN` as an environment secret with write access to `adamint/spotify-web-api-kotlin-docs`; the default build-only run needs no deploy token.
3. After the owner approves publication, manually dispatch the workflow with `publish` enabled and approve the protected environment job.

The workflow overlays the new site on a checkout of the existing Pages repository **without deleting existing files**. The guides become the site root; the generated Dokka index is also available as `/api-reference.html`, while package and class paths remain under `/spotify-api-kotlin/...`. The existing `navigation.html`, `styles`, `scripts`, and `images` paths remain available for old links. Before approving a publish, inspect the build artifact and verify representative legacy class URLs; generated content may supersede files at the same path.

The release workflow no longer pushes documentation automatically. Preparing this workflow does not publish or modify the Pages repository.
