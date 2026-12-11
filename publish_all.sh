#!/usr/bin/env bash
set -euo pipefail

: "${SPOTIFY_API_PUBLISH_VERSION:?Set the release version, for example 5.0.0}"
: "${CENTRAL_PORTAL_USERNAME:?Set the Central Portal username}"
: "${CENTRAL_PORTAL_PASSWORD:?Set the Central Portal password}"
: "${ORG_GRADLE_PROJECT_SIGNING_KEY:?Set the in-memory signing key}"
: "${ORG_GRADLE_PROJECT_SIGNING_PASSWORD:?Set the signing key password}"

if [[ ! "$SPOTIFY_API_PUBLISH_VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+([.-][0-9A-Za-z.-]+)?$ ]]; then
    echo "SPOTIFY_API_PUBLISH_VERSION must be a semantic release version." >&2
    exit 1
fi

./gradlew --no-daemon publishAggregationToCentralPortal
echo "Deployment uploaded as USER_MANAGED; release it in the Central Portal."
