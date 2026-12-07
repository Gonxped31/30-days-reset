# ADR-0001: Native Kotlin + Jetpack Compose, Android first, target SDK 36

- Status: Accepted
- Date: 2026-12-06

## Context
The core features (AccessibilityService, UsageStats, NFC reader mode, overlays, Play Billing) are deep Android platform APIs. iOS is "maybe later" and would need a completely different blocking approach (Screen Time API) anyway. The owner has no Mac/iPhone today.

## Decision
Native Kotlin with Jetpack Compose. `targetSdk = 36` (Android 16), `compileSdk` = latest the toolchain needs (37), `minSdk = 26`. No cross-platform framework.

## Consequences
- Full access to platform APIs, best Play policy fit, one language.
- Edge-to-edge and predictive back are mandatory at 36. Screens must handle insets.
- An iOS version would be a separate app. Only the Firestore model and rules carry over.
