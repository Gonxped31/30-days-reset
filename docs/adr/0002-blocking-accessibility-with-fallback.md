# ADR-0002: Block apps with an AccessibilityService, with a UsageStats + overlay fallback behind an interface

- Status: Accepted
- Date: 2026-12-06

## Context
We must know when a blocked app comes to the foreground and show our block screen immediately. Options: AccessibilityService (instant, reliable, exempt from background-activity-launch limits, but a Play-restricted API needing a declaration), UsageStatsManager polling + overlay (no Accessibility, but polling latency, battery, a special-use foreground service and overlay permission, also Play-declared), or VPN/device-admin approaches (worse fit, more invasive).

## Decision
- Default engine `:blocking:accessibility`: listens only for `TYPE_WINDOW_STATE_CHANGED`, reads only `event.packageName`, `canRetrieveWindowContent="false"`, `isAccessibilityTool="false"`.
- Fallback engine `:blocking:usagestats`: polls `UsageStatsManager` events from a `specialUse` foreground service and shows an overlay + block activity.
- Both implement `BlockingEngine` from `:blocking:api` and share `BlockDecider`. `:app` bundles exactly one via `-Preset.blocking=accessibility|usagestats`. Both expose `com.thirtydayreset.blocking.impl.BlockingEngineFactory`, so app code is identical.
- CI builds both on every PR.

## Consequences
- If Google rejects the Accessibility declaration, switching is a one-line Gradle property change, and the Accessibility service disappears from the merged manifest entirely (no `tools:node="remove"` tricks).
- Two engines to keep working. Mitigated by shared decision logic and CI.
- Privacy invariants are guarded by `scripts/check-privacy.sh`.
