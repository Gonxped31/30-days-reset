#!/usr/bin/env bash
# Static guards for the privacy rules in CONTRIBUTING.md and docs/privacy.md. Runs in CI and in scripts/check.sh.
# If a check fails, fix the code. Changing this script needs owner review.
set -euo pipefail
cd "$(dirname "$0")/.."

fail=0
err() { echo "PRIVACY CHECK FAILED: $*" >&2; fail=1; }

# Strip comment lines so KDoc that names forbidden APIs doesn't trip the checks.
code_matches() { # <pattern> <path...>
  local pattern=$1; shift
  grep -rnE --include='*.kt' --include='*.java' "$pattern" "$@" 2>/dev/null \
    | grep -vE '^[^:]+:[0-9]+:[[:space:]]*(\*|//|/\*)' || true
}

# 1. Accessibility service: foreground package only.
forbidden='rootInActiveWindow|getRootInActiveWindow|\.source\b|getSource\(|AccessibilityNodeInfo|getWindows\(|\bwindows\b|\.text\b|getText\(|contentDescription|performGlobalAction|dispatchGesture|takeScreenshot|softKeyboardController'
hits=$(code_matches "$forbidden" blocking/accessibility/src)
[[ -n "$hits" ]] && err "accessibility module touches screen content or actions:"$'\n'"$hits"

cfg=blocking/accessibility/src/main/res/xml/blocking_accessibility_service.xml
grep -q 'android:canRetrieveWindowContent="false"' "$cfg" || err "$cfg must set canRetrieveWindowContent=\"false\""
grep -q 'android:accessibilityEventTypes="typeWindowStateChanged"' "$cfg" || err "$cfg must only request typeWindowStateChanged"
grep -qE 'flagRetrieveInteractiveWindows|flagRequestFilterKeyEvents|flagReportViewIds|flagRequestTouchExploration' "$cfg" \
  && err "$cfg requests flags beyond flagDefault"

# 2. Only :core:remote may use Firebase.
for f in $(find . -name 'build.gradle.kts' -not -path './core/remote/*' -not -path '*/build/*' -not -path './build.gradle.kts'); do
  grep -qE 'libs\.firebase' "$f" && err "$f depends on Firebase; only :core:remote may"
done
hits=$(code_matches 'import com\.google\.firebase' app core/data core/designsystem blocking unlock)
[[ -n "$hits" ]] && err "Firebase imported outside :core:remote:"$'\n'"$hits"

# 3. On-device data and the network layer never meet.
grep -q 'project(":core:remote")' core/data/build.gradle.kts && err ":core:data must not depend on :core:remote"
grep -q 'project(":core:data")' core/remote/build.gradle.kts && err ":core:remote must not depend on :core:data"

# 4. Manifest hygiene.
grep -rq --include=AndroidManifest.xml --exclude-dir=node_modules --exclude-dir=build \
  'android:name="android.permission.QUERY_ALL_PACKAGES"' . && err "QUERY_ALL_PACKAGES is not allowed (use <queries> for launcher apps)"
grep -q 'android:allowBackup="false"' app/src/main/AndroidManifest.xml || err "app must keep android:allowBackup=\"false\""

# 5. No analytics / crash / ads SDKs without an ADR + privacy doc update.
grep -qiE 'analytics|crashlytics|sentry|admob|play-services-ads|facebook' gradle/libs.versions.toml \
  && err "analytics/crash/ads SDK found in libs.versions.toml; needs an ADR and docs/privacy.md update first"

if [[ $fail -ne 0 ]]; then exit 1; fi
echo "Privacy checks passed."
