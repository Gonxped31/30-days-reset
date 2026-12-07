#!/usr/bin/env bash
# Derives versionName and versionCode from a semver version ("1.2.3" or "v1.2.3").
#   versionCode = MAJOR*1_000_000 + MINOR*10_000 + PATCH*100 + (ATTEMPT-1)
# ATTEMPT is the GitHub run attempt (re-running a failed release gets a fresh code).
# MINOR and PATCH must be < 100, ATTEMPT <= 100. Codes always grow with the version.
# Usage: version-from-tag.sh <version> [attempt]   -> prints "versionName=… versionCode=…"
set -euo pipefail
raw=${1:?usage: version-from-tag.sh <version> [attempt]}
attempt=${2:-1}
v=${raw#v}
if [[ ! "$v" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
  echo "error: '$raw' is not a version like 1.2.3 or v1.2.3" >&2; exit 1
fi
major=$((10#${BASH_REMATCH[1]})); minor=$((10#${BASH_REMATCH[2]})); patch=$((10#${BASH_REMATCH[3]}))
if (( minor > 99 || patch > 99 )); then echo "error: minor and patch must be < 100" >&2; exit 1; fi
if (( attempt < 1 || attempt > 100 )); then echo "error: attempt must be 1..100" >&2; exit 1; fi
code=$(( major * 1000000 + minor * 10000 + patch * 100 + attempt - 1 ))
if (( code < 1 || code > 2100000000 )); then echo "error: versionCode $code out of Play's range" >&2; exit 1; fi
echo "versionName=$v"
echo "versionCode=$code"
