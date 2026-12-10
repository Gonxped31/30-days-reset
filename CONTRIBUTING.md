# Contributing

Thanks for working on 30-Day Reset. This page covers what you need day to day. Background is in `docs/`. Read the product spec and architecture first if you're new.

| Read | For |
|---|---|
| `docs/product-spec.md` | What v1 does, what's later, open questions |
| `docs/architecture.md` | Modules, data flow, testing strategy |
| `docs/data-model.md` | Firestore model + security rules design |
| `docs/privacy.md` | Data inventory and privacy rules in full |
| `docs/blocking.md` | Rules and device checklist for anything that touches blocking |
| `docs/design/` | **UI source of truth**: design system, screens and copy, mockups, icons |
| `docs/play-policy-checklist.md` | Google Play policy items |
| `docs/release.md` | Versioning, changelog, release and promotion workflows |
| `docs/setup.md` | One-time project, Firebase, Play and GitHub setup |
| `docs/adr/` | Decisions and their reasons. Don't reverse one silently. Propose a new ADR |

## Setup
JDK 21, Android SDK (platform 37), Node 22+.
```bash
./scripts/bootstrap.sh     # fake google-services.json if you don't have the real one, npm deps for firebase/
./scripts/check.sh         # everything CI runs
```

## Commands
| Task | Command |
|---|---|
| Everything CI runs | `./scripts/check.sh` (`--no-rules` to skip the emulator tests) |
| Debug build | `./gradlew :app:assembleDebug` |
| Debug build, fallback blocking engine | `./gradlew :app:assembleDebug -Preset.blocking=usagestats` |
| Install + launch | `./gradlew :app:installDebug && adb shell am start -n com.thirtydayreset.app.debug/com.thirtydayreset.app.MainActivity` |
| All unit tests | `./gradlew testDebugUnitTest` |
| One test class | `./gradlew :blocking:api:testDebugUnitTest --tests '*BlockDeciderTest*'` |
| Format / check format | `./gradlew spotlessApply` / `./gradlew spotlessCheck` |
| Android lint | `./gradlew lintDebug` |
| Instrumented tests (device) | `./gradlew connectedDebugAndroidTest` |
| Firestore rules tests | `npm --prefix firebase test` (starts the emulator. Java 21+) |
| Local Firebase emulators | `npm --prefix firebase run emulators`, then `./gradlew :app:installDebug -Preset.useFirebaseEmulator=true` |
| Privacy guards | `./scripts/check-privacy.sh` |

## Privacy rules (non-negotiable)
1. **Letters, blocked-app lists, sticker/QR pairing, check-in history and usage data stay on the device.** They live only in `:core:data`'s encrypted database. Never send them to Firebase, never log them, never include them in backups (`allowBackup="false"`), analytics or crash reports.
2. **The server holds only** `invites/{code}`, `groups/{id}` (name, inviteCode, createdAt, memberIds), `groups/{id}/members/{uid}` (displayName, startDate, currentDay, daysKept, lastCheckIn, status), `groups/{id}/cheers/*` (preset ids only) and `users/{uid}` (groupIds). Details: `docs/data-model.md`. A new server field needs the rules process below, a privacy doc update and owner approval.
3. **The Accessibility service reads only `event.packageName` from `TYPE_WINDOW_STATE_CHANGED`.** No screen content, no node info, no window lists, no global actions. See `docs/blocking.md`.
4. **Never trap the user.** Never block Settings, the Play Store, the phone/dialer or this app. Never interfere with uninstalling or turning off the service. The 24-hour emergency unlock always works.
5. No new permission, SDK or network call without updating `docs/play-policy-checklist.md` and `docs/privacy.md`.
6. Release builds don't log package names, letter text, tag IDs or uids.

`scripts/check-privacy.sh` enforces part of this in CI. You're responsible for all of it.

## Conventions
- **Kotlin + Compose only.** Screen = stateless `XxxScreen(state, onEvent, modifier)` with `@Preview`s for each state (loading/content/empty/error, day and night), plus a `XxxRoute` that collects `XxxViewModel`'s `StateFlow<XxxUiState>`. Screens live in `app/.../feature/<feature>/`.
- **UI follows `docs/design/`.** Use tokens and components from `:core:designsystem` (`ResetTheme.colors`, `ResetTheme.spacing`, `ResetTheme.text`, …). No hard-coded colors, sizes or fonts in `:app`. If a component is missing, add it to `:core:designsystem` first, named as in `design-system.md`.
- **Copy** comes from `docs/design/screens.md`, goes in `strings.xml` prefixed with the screen ID (`bl01_title`), and is encouraging, never shaming. A missed day gets support, not blame.
- **Accessibility:** TalkBack labels from `screens.md`, touch targets ≥ 48dp, works at 200% font scale, reduced motion respected (`ResetTheme.reducedMotion`). Edge-to-edge and predictive back (mandatory at API 36).
- **DI:** manual, through `AppGraph` (ADR-0011). Constructor injection elsewhere. ViewModels via `viewModelFactory { initializer { … } }`.
- **Coroutines + Flow.** No `GlobalScope`, no `runBlocking` outside tests. Inject clocks/time zones.
- **Which day is it?** Always `ProgramDay.dateOf(instant, zone)` (`:core:data`). Never `LocalDate.now()` for program logic. The day boundary hour is the single constant `ProgramDay.DAY_BOUNDARY_HOUR` (open question Q10).
- **Firestore** documents are mapped by hand in `:core:remote` (no reflection). Field names match `firebase/firestore.rules` exactly.
- **Dependencies** only through `gradle/libs.versions.toml`. Say why in the PR.
- **Room schema changes:** bump the version, add a migration + migration test, commit `core/data/schemas/`.
- Prefer fakes over mocking libraries.

## Changing Firestore rules
1. Check the change against `docs/privacy.md`. No Cloud Functions (Spark plan). The model stays flat.
2. Write the failing tests first in `firebase/tests/firestore.rules.test.mjs`. For every new `allow`, add an `assertSucceeds` and an `assertFails` for the closest abuse (non-member, someone else's doc, extra field, out-of-range value, 6th member). Use `writeBatch` exactly as the app does.
3. Change `firebase/firestore.rules`. Keep `keys().hasOnly(...)` on every write. Mind rule limits (≤ 10 `get()` per single-doc request, 20 per batch).
4. `npm --prefix firebase test` must pass. Never weaken a test to make a change pass.
5. Update `:core:remote` mapping + tests, `docs/data-model.md`, and `docs/privacy.md` / the Data safety answers if collected data changed.
6. Merging to `main` triggers the **Firebase deploy** workflow, which waits for owner approval.

## Definition of done
- [ ] `./scripts/check.sh` passes (CI runs the same checks)
- [ ] New logic has unit tests. Rules changes have emulator tests. UI has previews for each state
- [ ] Privacy rules hold. Policy/privacy docs updated if permissions, SDKs or server data changed
- [ ] Copy matches `docs/design/screens.md`, lives in `strings.xml`, and follows the tone rule
- [ ] Docs/ADRs updated if behaviour or a decision changed
- [ ] `CHANGELOG.md` → `[Unreleased]` updated for user-visible changes
- [ ] PR template filled in, including what you couldn't verify

## Branches, commits and pull requests
- `main` is protected: changes land through PRs with green CI (required checks in `docs/setup.md`).
- Branch from `main`: `feat/…`, `fix/…`, `chore/…`, `docs/…`.
- [Conventional Commits](https://www.conventionalcommits.org/): `feat(blocking): relock when the unlock window ends`.
- Keep PRs small (aim < 400 changed lines) and focused on one change. Tests come with the change. A bug fix starts with a failing test.
- Squash-merge. The PR title becomes the commit message.
- Owner-only: release signing, `keystore.properties`, `google-services.json`, Play Console, production Firebase, approving the `play-*` and `firebase-production` environments.
- Open product questions are in `docs/product-spec.md`. If something isn't answered there, ask, and don't implement a guess.
