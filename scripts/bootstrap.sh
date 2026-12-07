#!/usr/bin/env bash
# First-time setup for a fresh clone. Safe to re-run.
set -euo pipefail
cd "$(dirname "$0")/.."

# The google-services plugin needs a config file to build. The real one is owner-provided and
# git-ignored. Without it, use the fake CI config (builds and unit tests work; Firebase calls fail).
if [[ ! -f app/google-services.json ]]; then
  cp config/google-services.ci.json app/google-services.json
  echo "Using fake app/google-services.json (from config/google-services.ci.json)."
fi

if [[ ! -f local.properties && -n "${ANDROID_HOME:-}" ]]; then
  echo "sdk.dir=${ANDROID_HOME}" > local.properties
fi

npm --prefix firebase ci
echo "Bootstrap done. Next: ./scripts/check.sh"
