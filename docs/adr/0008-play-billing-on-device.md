# ADR-0008: Google Play Billing with an on-device purchase check

- Status: Accepted
- Date: 2026-12-06

## Context
Yearly subscription with a free trial and a hard paywall after the trial. No server (ADR-0005).

## Decision
- Play Billing Library 9.x (`billing-ktx`), `enableAutoServiceReconnection()`, `queryPurchasesAsync` on start/resume, acknowledge purchases on device.
- `EntitlementRepository` interface in `:app/billing` with a fake for debug/tests. Entitlement cached locally for offline use.
- Letters stay readable regardless of entitlement. Only writing new letters (and starting a reset, per product decision) is gated.

## Consequences
- A rooted/modified device could bypass the paywall. Accepted for v1.
- Server-side verification (Play Developer API + RTDN) would need Blaze + Functions. Revisit after launch.
