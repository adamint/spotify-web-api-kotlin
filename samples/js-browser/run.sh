#!/usr/bin/env bash
set -euo pipefail

sample="$(cd "$(dirname "$0")" && pwd)"
cd "$sample/build"
trap 'playwright-cli -s=spotify-staged-js close >/dev/null 2>&1 || true' EXIT
playwright-cli -s=spotify-staged-js open --browser=chrome http://127.0.0.1:8765/
playwright-cli -s=spotify-staged-js --raw run-code --filename="$sample/../browser-auth/verify-fixture.js" | grep -Fx true
playwright-cli -s=spotify-staged-js --raw run-code --filename="$sample/../browser-auth/verify.js" | grep -Fx true
