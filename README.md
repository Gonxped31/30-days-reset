# 30-Day Reset

An Android app that helps you stop doomscrolling for 30 days. Pick the apps that eat your time, hide a cheap NFC sticker somewhere inconvenient, and write a letter to your future self. Blocked apps show a line from your letter. Getting in means fetching the sticker. A few friends can follow along. On day 30, your letter opens.

**Status:** pre-release. Closed test from ~2026-12-16, launch target 2027-01-12.

## Stack
Kotlin · Jetpack Compose · target SDK 36 · Room + SQLCipher (on-device, Keystore-wrapped key) · Firebase Anonymous Auth + Firestore + App Check (Spark plan, friend groups only) · Google Play Billing · AccessibilityService blocking (UsageStats fallback) · NFC reader mode (QR fallback).

## Quick start
```bash
./scripts/bootstrap.sh        # fake Firebase config if none, npm deps for the rules tests
./scripts/check.sh            # format, lint, unit tests, both blocking-engine builds, rules tests, privacy guards
./gradlew :app:installDebug   # needs a device or emulator
```
How we work, commands and rules: [`CONTRIBUTING.md`](CONTRIBUTING.md). Project setup (Firebase, Play, GitHub secrets): [`docs/setup.md`](docs/setup.md). Releases: [`docs/release.md`](docs/release.md).

## Repository map
| Path | What |
|---|---|
| `app/` | Screens, ViewModels, navigation, DI (`AppGraph`), billing, reminders, launcher icon |
| `core/designsystem/` | `ResetTheme`: colors, type, shapes, spacing, motion, bundled fonts (from `docs/design/`) |
| `core/data/` | Encrypted on-device storage (letters, blocked apps, key pairing, check-ins), `ProgramDay` |
| `core/remote/` | Firebase: anonymous auth, groups, member status |
| `blocking/` | `api` (interface + decision logic), `accessibility` (default engine), `usagestats` (fallback) |
| `unlock/` | NFC sticker + QR key reading |
| `firebase/` | Firestore rules + emulator tests, Hosting (App Links, privacy policy, delete-account page) |
| `docs/` | Product spec, architecture, data model, privacy, blocking, Play policy checklist, release, setup, timeline, ADRs, design |
| `scripts/` | `bootstrap.sh`, `check.sh`, `check-privacy.sh`, `release/`, `play/` |
| `.github/` | CI, release, promote and Firebase deploy workflows, templates, Dependabot |

## Privacy in one paragraph
Letters, your blocked-app list, your sticker pairing and your check-in history never leave your phone. If you join a friend group, the server stores only a nickname, your start date, current day, days kept, last check-in and status, visible to that group. Details: [`docs/privacy.md`](docs/privacy.md).

## License
Proprietary. All rights reserved (owner to confirm). Bundled fonts are under the SIL Open Font License 1.1. See `core/designsystem/src/main/assets/licenses/`.
