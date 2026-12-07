#!/usr/bin/env bash
# Everything CI runs, in the same order. Run before opening a PR.
#   ./scripts/check.sh            full run
#   ./scripts/check.sh --no-rules skip Firestore emulator tests (e.g. no Java 21)
set -euo pipefail
cd "$(dirname "$0")/.."

run_rules=1
[[ "${1:-}" == "--no-rules" ]] && run_rules=0

echo "==> Privacy guards";              ./scripts/check-privacy.sh
echo "==> Format, lint, unit tests, debug build (accessibility engine)"
./gradlew spotlessCheck lintDebug testDebugUnitTest :app:assembleDebug
echo "==> Debug build with fallback engine"
./gradlew :app:assembleDebug -Preset.blocking=usagestats
if [[ $run_rules -eq 1 ]]; then
  echo "==> Firestore rules tests";     npm --prefix firebase test
fi
echo "All checks passed."
