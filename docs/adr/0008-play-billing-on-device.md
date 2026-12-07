# ADR-0008: Google Play Billing with an on-device purchase check

- Status: Accepted
- Date: 2026-12-06 (updated 2026-12-07: two base plans, closable paywall)

## Context
One subscription with two base plans: yearly ($29.99 USD, 7-day free trial) and monthly ($7.99 USD, no trial). The paywall can be closed; without an active subscription the app runs in letters-only mode (product spec, Payments). No server (ADR-0005).

## Decision
- Play Billing Library 9.x (`billing-ktx`), `enableAutoServiceReconnection()`, `queryPurchasesAsync` on start/resume, acknowledge purchases on device.
- `EntitlementRepository` interface in `:app/billing` with a fake for debug/tests. Entitlement cached locally for offline use.
- One subscription product (e.g. `reset_premium`) with base plans `yearly` (with the free-trial offer) and `monthly`. Prices and offer eligibility come from `queryProductDetailsAsync`; nothing is hard-coded. Switching plans is left to Google Play's subscription center.
- Without entitlement (letters-only mode): blocking, sticker unlock and friend groups pause; check-ins continue; letters stay readable and the sealed letter still opens on day 30. Writing a new letter and starting a new reset are gated.

## Consequences
- A rooted/modified device could bypass the paywall. Accepted for v1.
- Server-side verification (Play Developer API + RTDN) would need Blaze + Functions. Revisit after launch.
