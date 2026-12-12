# Architecture

## Shape
Single-activity Compose app themed by `ResetTheme` (`:core:designsystem`, implementing `docs/design/`) (`MainActivity` + navigation) plus a separate `BlockActivity` launched over blocked apps. Manual DI through one `AppGraph` owned by `ResetApp`. Unidirectional data flow: Screen (stateless) ← `StateFlow<UiState>` ← ViewModel ← repositories.

```
                         ┌────────────────────────── :app ──────────────────────────┐
                         │ MainActivity → NavHost → feature/*/Screen + ViewModel     │
                         │ BlockActivity (block screen, NFC/QR unlock, emergency)    │
                         │ AppGraph (manual DI) · billing/ · reminders/              │
                         └───┬──────────────┬──────────────┬─────────────┬──────────┘
                             │              │              │             │
                 :core:designsystem    :core:data      :core:remote    :unlock
                 (theme, components)   (SQLCipher Room, (Firebase Auth, (NFC reader mode,
                                        Keystore key,    Firestore,      QR scan/generate)
                                        repositories)    App Check)
                             │
                       :blocking:api  ◄── :blocking:accessibility  (default)
                  (BlockingEngine,    ◄── :blocking:usagestats     (fallback)
                   BlockDecider,          exactly one is bundled into :app
                   BlockingHost)
```
Module reasons: `docs/adr/0010-module-split.md`.

## Key flows

### Blocking
1. Engine observes foreground changes (Accessibility `TYPE_WINDOW_STATE_CHANGED` → `event.packageName`, or UsageStats `ACTIVITY_RESUMED` polling).
2. Engine calls `BlockDecider.decide(pkg, ownPackage, host.blockConfig.value, now)`.
3. On `Block`, engine calls `BlockingHost.blockScreenLauncher.show(pkg, relocked)` → `:app` starts `BlockActivity`. `relocked` is true when an unlock window ran out while the app was in use (the "time's up" screen).
   - Accessibility services are exempt from background-activity-launch limits. The fallback relies on its overlay window + `SYSTEM_ALERT_WINDOW`.
4. `BlockConfig` is a `StateFlow` built in `:app` from `:core:data` (blocked packages, reset active, `unlockedUntil`). It's in memory so the decision needs no DB read on the main thread.
5. Relock: when `unlockedUntil` passes while a blocked app is in front, the engine re-checks (scheduled at the expiry time) and shows the block screen.

### Unlock
`BlockActivity` → `UnlockKeySource.read(activity)` (NFC reader mode or Google code scanner) → `KeyFingerprint` → compare with the paired fingerprint in `:core:data` → write `unlockedUntil = now + duration` → `BlockConfig` updates → finish. Raw tag IDs / QR secrets are never stored.

### Emergency unlock
Request stores `requestedAt` locally. Ready at `requestedAt + 24h` (monotonic-safe: also stores `elapsedRealtime` and treats wall-clock jumps conservatively). A notification fires when ready. Cancelling clears it.

### Check-in and days kept
Local first: check-in rows in the encrypted DB, keyed by **program day** (`ProgramDay.dateOf`, `:core:data`). The day boundary hour is one constant (`ProgramDay.DAY_BOUNDARY_HOUR`, 4:00 a.m.). Days kept and the current day are computed by a pure `ProgressCalculator` (unit-tested across DST, time-zone travel and the day boundary). After each check-in, if the user is in a group, `:app` maps the result to `MemberStatus` and calls `GroupRepository.updateMyStatus` for each group. Firestore's offline cache handles retries.

### Groups
Anonymous sign-in happens lazily the first time the user opens Groups (not at app start, so no network/auth for people who never use groups). Join = batched write (add self to `memberIds` + create own member doc). Details: `data-model.md`.

### Payments
`billing/` in `:app`: `EntitlementRepository` interface → `PlayBillingEntitlements` (Billing Library, `enableAutoServiceReconnection()`, `queryPurchasesAsync` on start and resume) and `FakeEntitlements` for debug/tests. The result is cached locally so the app works offline. Gate: writing letters, starting a reset (per Q3/Q4 in the product spec). Never gate reading letters.

### Reminders
WorkManager periodic work / inexact alarm at the user's chosen time → local notification. No `SCHEDULE_EXACT_ALARM`. Rescheduled on boot and time-zone change.

## Build, CI and releases
GitHub Actions: `ci.yml` (every PR), `release.yml` (tag → signed AAB → Play internal testing + GitHub Release), `promote.yml` (internal → closed → production, owner-approved), `firebase-deploy.yml` (rules + Hosting, owner-approved). Details: `docs/release.md`. Setup and secrets: `docs/setup.md`.

## Testing strategy
| Layer | Where | How |
|---|---|---|
| Pure logic (BlockDecider, ProgressCalculator, InviteCode, unlock windows, emergency timing) | module `src/test` | JUnit + kotlin.test, injected clock |
| ViewModels | `app/src/test` | fakes for repositories, coroutines-test, Turbine |
| Room + SQLCipher, Keystore | `core/data/src/androidTest` | device/emulator (`connectedDebugAndroidTest`) |
| Firestore rules | `firebase/tests` | emulator via `npm --prefix firebase test` |
| Compose UI (critical flows only) | `app/src/androidTest` | compose-ui-test |
| Blocking end-to-end | manual | device checklist in `docs/blocking.md` |

Fakes live next to the interface's module in `src/testFixtures` or a `fake` package in tests. Prefer fakes over mocking libraries.

## Things deliberately not here
- No Hilt (ADR-0011), no Cloud Functions (ADR-0005), no analytics/crash SDK (privacy; Play vitals covers crashes), no Firebase Dynamic Links (ADR-0007).
