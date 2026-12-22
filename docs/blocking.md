# Blocking: rules and device checklist

Blocking is the riskiest part of the app for Play review and for user trust. Background: `docs/adr/0002-blocking-accessibility-with-fallback.md`. Any PR that touches `blocking/`, `BlockActivity`, unlock windows or emergency unlock follows this page.

## Invariants
1. Engines learn **only the foreground package name**. Accessibility: `TYPE_WINDOW_STATE_CHANGED` → `event.packageName`. UsageStats: the package of the latest `ACTIVITY_RESUMED` event. Nothing else is read, stored, logged or sent.
2. `blocking_accessibility_service.xml` keeps `canRetrieveWindowContent="false"`, `isAccessibilityTool="false"`, event type `typeWindowStateChanged`, `flagDefault`. Changing it needs owner approval in the PR.
3. No global actions (back/home), gestures, key filtering or screenshots. We show our own screen. We never drive the user's phone.
4. Never block this app, Settings, Play Store, phone/dialer, emergency or system UI (`BlockDecider.alwaysAllowed`). Never interfere with uninstalling or turning off the service.
5. Decisions live in `BlockDecider` (pure, JVM-tested). Engines only feed it `(foregroundPackage, BlockConfig, now)` and call `BlockingHost.blockScreenLauncher`.
6. Both engines keep compiling and behave the same from the user's view. `:app` uses only `BlockingEngine` and `BlockingEngineFactory`, never engine-specific classes. CI builds both.
7. `onAccessibilityEvent` returns quickly (main thread, every window change). No I/O there.

`scripts/check-privacy.sh` enforces 1–2 and part of 4 in CI.

## Letters-only mode
Without a subscription that grants access, blocking and the sticker unlock pause (`docs/product-spec.md`, Payments). This applies only to builds with `PLAY_BILLING_ENABLED`; others always have access.
- One value decides: `AppGraph.access`. `BlockConfig.resetActive` is false without it, so engines need nothing extra.
- The database does not change. The reset stays active and its days keep counting, and blocking resumes by itself when access returns.
- No sticker, QR or emergency unlock opens a window meanwhile. A block screen that is already up closes.
- A failed or offline Play query keeps the last known state, so it never pauses blocking by itself.

## Making a change
- Logic (unlock windows, relock, emergency timing, day boundaries) goes in `:blocking:api` or `:core:data` with unit tests using an injected clock. Cover window boundaries (exactly at expiry), clock and time-zone changes, reboot (state restored from the DB), reset not active.
- Keep services thin. No business logic in the service classes.

## Device checklist (say in the PR which items you ran)
```bash
./gradlew :app:installDebug
adb shell settings get secure enabled_accessibility_services   # our service listed after enabling
adb logcat -s ResetBlocking                                     # debug-only log tag
```
- [ ] Opening a blocked app shows the block screen within ~1 s. Back/home leave it.
- [ ] Sticker tap unlocks for the configured minutes. The app relocks after expiry, also while it's still open.
- [ ] Settings, Play Store and the dialer are never blocked, even if added to the list.
- [ ] Turning the service off stops blocking. The app shows the gentle "Blocking is paused" banner (`screens.md`, global states).
- [ ] Reboot → blocking resumes (Accessibility re-binds. The fallback restarts its foreground service).
- [ ] Battery-restricted OEM devices: the "Your phone stopped blocking in the background" banner appears.
- [ ] Repeat with `-Preset.blocking=usagestats` if the fallback is touched.

## If Play rejects the Accessibility declaration
1. Set `reset.blocking=usagestats` in `gradle.properties` and finish any `TODO(fallback)`.
2. Replace PERM-01 with a Usage-access + overlay disclosure (design open question 1 in `docs/design/screens.md`).
3. Re-walk `docs/play-policy-checklist.md` sections 2–3 (special-use foreground service declaration + video).
