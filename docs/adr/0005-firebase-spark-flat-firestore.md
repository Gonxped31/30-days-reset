# ADR-0005: Firebase on the Spark plan, flat Firestore model, rules-only enforcement

- Status: Accepted
- Date: 2026-12-06

## Context
Friend groups need a small shared backend. Solo developer, no budget for v1, no wish to run servers.

## Decision
- Firebase Spark (free) plan. **No Cloud Functions.**
- Firestore, two document types only: `groups/{groupId}` and `groups/{groupId}/members/{uid}` (see `docs/data-model.md`).
- All integrity via security rules, tested on the emulator in CI. App Check with Play Integrity.
- Firestore location: a North American location chosen at setup (owner). **Chosen: _TBD (owner records here)_.**

## Consequences
- Zero cost at launch scale. Quotas are ample for friend groups.
- Anything needing trusted server logic (purchase verification, streak validation, push notifications) is out of v1. Adding it means the Blaze plan.
- Location is permanent once chosen.
