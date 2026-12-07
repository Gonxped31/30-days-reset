# ADR-0012: The invite code is the group document ID

- Status: Superseded by ADR-0013 (2026-12-07)
- Date: 2026-12-06

## Context
Joining by a typed 6-character code needs code → group lookup. Rules allow reads only to members, so a non-member can't query `groups where inviteCode == X`. There are no Cloud Functions. The brief's flat model has no lookup collection.

## Decision
`groupId == inviteCode` (31-symbol alphabet without I/L/O/0/1, 6 chars, as in the design's FR-04 helper text). A non-member joins by writing to `groups/{code}` directly (rules allow adding exactly themselves, max 5). The `inviteCode` field is kept and must equal the ID.

## Alternatives
- `inviteCodes/{code} → groupId` lookup collection readable by any signed-in user via `get` only. Allows code rotation, adds a collection and a two-step join.
- Random group ID in the link + code. Doesn't support the code-only fallback.

## Consequences
- Codes can't be rotated. If a code leaks, the group can be recreated.
- Wrong code and full group look the same to a joiner ("check the code with your friend").
- Guessing is bounded by ~888 million codes + App Check.
