# ADR-0010: Eight Gradle modules, split only where a boundary pays off

- Status: Accepted
- Date: 2026-12-06

## Context
Solo developer, tight timeline. Too many modules slow builds and add ceremony. Too few let privacy boundaries erode and make the blocking fallback hard to swap.

## Decision
| Module | Why it is separate |
|---|---|
| `:app` | Screens, ViewModels, navigation, DI, billing, reminders. Features are packages, not modules |
| `:core:designsystem` | The design pass lands in one place. Screens can't drift from tokens. Previews compile fast |
| `:core:data` | **Privacy boundary.** Personal data lives here and the module can't see Firebase |
| `:core:remote` | **Privacy boundary.** The only Firebase user. It can't see letters/app lists (no dependency on `:core:data`) |
| `:blocking:api` | Interface + pure `BlockDecider` shared by both engines. JVM-testable |
| `:blocking:accessibility` / `:blocking:usagestats` | Swap engines with a Gradle property. The unused engine's manifest entries (service, permissions) are absent from the APK |
| `:unlock` | NFC + QR hardware behind one interface. Isolates code-scanner/zxing deps. Easy to fake |

No `build-logic` convention plugins yet: eight short build files are easier to read than a convention-plugin layer. Add them if modules exceed ~10. Billing stays in `:app` (one consumer, small).

## Consequences
- Boundaries are checked by Gradle and `scripts/check-privacy.sh`, not by convention alone.
- Some duplicated `android {}` boilerplate in module build files (SDK levels come from the version catalog).
