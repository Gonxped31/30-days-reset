#!/usr/bin/env bash
# Prints the CHANGELOG.md section for a version (without its heading). Fails if it's missing or
# empty, so a release can't ship without notes.
# Usage: changelog-section.sh <version> [changelog-file]
set -euo pipefail
version=${1:?usage: changelog-section.sh <version> [file]}
version=${version#v}
file=${2:-CHANGELOG.md}
section=$(awk -v v="$version" '
  /<!--/ { incomment = 1 }
  incomment { if (/-->/) incomment = 0; next }
  /^## \[/ { if (found) exit; if (index($0, "## [" v "]") == 1) { found = 1; next } }
  found { print }
' "$file" | sed -e '/./,$!d' | sed -e ':a' -e '/^\n*$/{$d;N;ba' -e '}')
if [[ -z "${section//[[:space:]]/}" ]]; then
  echo "error: no notes for [$version] in $file. Add a '## [$version] - YYYY-MM-DD' section." >&2
  exit 1
fi
printf '%s\n' "$section"
