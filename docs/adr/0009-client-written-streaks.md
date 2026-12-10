# ADR-0009: Clients write their own streak to Firestore

- Status: Superseded by ADR-0014 (wording: streak became days kept)
- Date: 2026-12-06

## Context
Streaks are computed on device from local check-ins. Verifying them server-side would need trusted logic (Functions) and would mean uploading check-in history, which we don't want.

## Decision
The app writes `currentDay`, `streak`, `lastCheckIn` to the user's own member doc. Rules check types and bounds (`0 ≤ streak ≤ currentDay ≤ 400`) but cannot verify truth.

## Consequences
- A determined user can fake their own streak. Fine for friends-only groups of ≤ 5. There's no public leaderboard or reward to game.
- Keeps check-in history on the device.
