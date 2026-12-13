#!/usr/bin/env bash
set -euo pipefail

sample="$(cd "$(dirname "$0")" && pwd)"
bundle="$sample/build/compileSync/wasmJs/main/developmentExecutable/kotlin"
base=http://127.0.0.1:8765
cp "$sample/index.html" "$bundle/index.html"

cd "$sample/build"
python3 -u "$sample/../serve.py" --directory "$bundle" &
server_pid=$!
trap 'playwright-cli -s=spotify-staged-wasm close >/dev/null 2>&1 || true; kill "$server_pid" 2>/dev/null || true' EXIT
curl --fail --silent --show-error --retry 10 --retry-connrefused --retry-delay 1 \
    "$base/spotify-wasm-browser.wasm" -o /dev/null
kill -0 "$server_pid"
test "$(curl --silent --show-error -w '%{http_code}' -o /dev/null "$base/v1/artists/sample-artist")" = 401
playwright-cli -s=spotify-staged-wasm open --browser=chrome "$base/"
playwright-cli -s=spotify-staged-wasm --raw run-code --filename="$sample/../browser-auth/verify-fixture.js" | grep -Fx true
playwright-cli -s=spotify-staged-wasm --raw run-code --filename="$sample/../browser-auth/verify.js" | grep -Fx true
