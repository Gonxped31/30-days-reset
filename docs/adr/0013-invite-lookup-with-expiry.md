# ADR-0013: Invite codes are lookup documents that expire

- Status: Accepted
- Date: 2026-12-07
- Supersedes: ADR-0012

## Context
The owner decided that invite codes expire after 7 days, that any member can make a new one, and that someone with a code sees the group name and member count (no names) before joining. With "code = group ID" (ADR-0012) a code can't be replaced, and a non-member can't read anything before joining.

## Decision
- Groups get random Firestore ids.
- `invites/{code}` holds `groupId`, `groupName`, `memberCount`, `createdAt` and `expiresAt` (7 days). Any signed-in user may `get` it, never `list` it.
- Joining requires the group's current invite to be unexpired. The random group id is only learned through a valid code.
- Making a new code creates a new invite, points the group at it and deletes the old invite, in one batch.
- `users/{uid}.groupIds` (max 3) enforces the 3-groups limit in rules.

## Consequences
- One extra read before joining, and `memberCount` must be updated in every join/leave batch (rules check it with `getAfter`).
- A guessed code reveals only a group name and a count, for at most 7 days.
- The Firestore rules, their emulator tests, `InviteCode` usage and the join page change together.
