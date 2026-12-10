# ADR-0014: Clients write their own progress (days kept) to Firestore

- Status: Accepted
- Date: 2026-12-10
- Supersedes: ADR-0009

## Context
On 2026-12-07 the owner decided a missed day resets nothing and there is no streak counter anywhere (product-spec Q1). Groups still show each member's progress.

## Decision
The app writes `currentDay`, `daysKept`, `lastCheckIn` and `status` (`active`, `paused`, `done`) to the user's own member doc. Rules check types and bounds (`0 <= daysKept <= currentDay <= 400`) but cannot verify truth. Progress is computed on device from local check-ins, which never leave the phone.

## Consequences
- A determined user can fake their own progress. Fine for friends-only groups of 5 or fewer, with no leaderboard or reward to game.
- "Missed yesterday" is derived from `lastCheckIn`, not stored.
- Server-side verification would need Cloud Functions (Blaze plan), which is out of v1 (ADR-0005).
