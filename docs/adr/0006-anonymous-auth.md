# ADR-0006: Firebase Anonymous Auth, lazily, with Google account linking later

- Status: Accepted
- Date: 2026-12-06

## Context
Groups need a stable identity for rules. Asking for sign-up adds friction and collects more data than needed.

## Decision
- One silent anonymous sign-in the first time the user opens Groups (not at app start). The SDK persists the uid.
- Later: "Link Google account" via `linkWithCredential` so the same uid follows the user to a new phone. All server data is keyed by uid, so linking needs no data migration.

## Consequences
- Reinstalling or a new phone without linking = new uid. The user rejoins with the code. The old uid keeps a slot in `memberIds` (and its member doc) until the group is deleted, because rules only let a user remove themselves. Acceptable for v1. Mitigations: show members with an old `lastCheckIn` as "inactive". If it becomes a problem, add a rule that lets members remove a member inactive for 14+ days.
- Account deletion = delete the anonymous user after cleaning up their docs.
