# Data model and security rules design

Two stores with a hard wall between them: an **encrypted on-device DB** (`:core:data`) for everything personal, and **Firestore** (`:core:remote`) for the tiny amount of group data. The modules can't depend on each other (enforced by `scripts/check-privacy.sh`). `:app` maps local state to `MemberStatus` when syncing.

## On-device (Room + SQLCipher). Never leaves the phone
Entities as implemented in `ResetDatabase` (version 2). `GroupMembershipCache` is a later milestone.
| Entity | Fields (draft) |
|---|---|
| `ResetPlan` | id (auto; the newest row is the current plan), startDate (LocalDate), lengthDays (30), unlockMinutes (5/15/30), status (ACTIVE/PAUSED/COMPLETED/ENDED/KEPT_BLOCKING, stored as text; COMPLETED = "Take a break", KEPT_BLOCKING = "Keep blocking, no counting"), endedAt (epoch ms) |
| `EndRequest` | id (always 1), requestedAt, requestedElapsedRealtime, requestedBootCount. Raw state of the "end my reset" wait; cleared on cancel, on completing or ending the plan, and on starting a new plan |
| `BlockedApp` | packageName, label, addedAt |
| `PairedKey` | kind (NFC_TAG/QR_CODE), fingerprintSha256, pairedAt, locationLabel (nullable, up to 30 characters, where the key is hidden; shown on the block screen) |
| `Letter` | id, kind (DAY1; later 3M/1Y; one letter per reset, the newest of a kind is the current one), body, createdAt, unlockOn (LocalDate), openedAt, blockScreenLines (JSON array of strings, written by a small built-in encoder because kotlinx.serialization is not a dependency of this module) |
| `CheckIn` | date (LocalDate, PK), checkedInAt, mood (KEPT/MOSTLY/MISSED, never null), note (nullable) |
| `UnlockEvent` | startedAt, endsAt, source (KEY/EMERGENCY). Local stats only |
| `EmergencyRequest` | id (auto), requestedAt, requestedElapsedRealtime, requestedBootCount, readyAt, cancelledAt, consumedAt. Raw fields only; readiness maths lives elsewhere. A new request cancels one still open |
| `GroupMembershipCache` | groupId, name, joinedAt, displayName. Local mirror for offline UI. Not implemented yet |

- Deviations from the first draft: `CheckIn.mood` is required and `CheckIn.note` was added (the check-in sheet has an optional note); `EmergencyRequest.requestedBootCount` and the `EndRequest` table were added so the 24-hour waits survive reboots and clock changes; `ResetPlan`, `Letter`, `UnlockEvent` and `EmergencyRequest` have auto ids; dates are stored as ISO strings; `PairedKey` is a single row.
- DB key: random 32 bytes, wrapped by an AES-GCM Keystore key (`DatabasePassphrase`). Backups are disabled, so a new phone starts fresh. This is the intended trade-off.
- Schema exported to `core/data/schemas/`. Every change needs a migration + test.

## Firestore. The whole server-side model
> Updated 2026-12-07 for the owner's decisions (product-spec D1–D4, Q6, Q7). `firebase/firestore.rules` and its tests implement this model (54 emulator tests).

```
invites/{code}                    # lookup + join preview. code: ^[A-HJKMNP-Z2-9]{6}$ (no I, L, O, 0, 1)
  groupId:     string             # random Firestore id of the group
  groupName:   string (1–30)      # copy of the group name, for the preview
  memberCount: int 1–5            # kept equal to size(memberIds) by the join/leave batches
  createdAt:   timestamp (== request.time on create)
  expiresAt:   timestamp (client-chosen, between request.time + 6 and + 8 days)

groups/{groupId}                  # random id, never shown to users
  name:       string (1–30)
  inviteCode: string              # the current code; older codes are deleted when a new one is made
  createdAt:  timestamp
  memberIds:  array<string uid>, 1–5 entries

groups/{groupId}/members/{uid}
  displayName: string (1–20)
  startDate:   string "YYYY-MM-DD"
  currentDay:  int 0–400
  daysKept:    int 0–currentDay
  lastCheckIn: timestamp | null
  status:      "active" | "paused" | "done"   # paused = letters-only mode or blocking off; "missed yesterday" is derived from lastCheckIn

groups/{groupId}/cheers/{YYYY-MM-DD}_{fromUid}_{toUid}
  from:     uid (== caller)
  to:       uid (a member)
  presetId: int 0–3               # index into the fixed list in strings.xml; never free text
  sentAt:   timestamp (== request.time)

users/{uid}
  groupIds: array<string>, 0–3   # enforces "up to 3 groups"; readable and writable only by its owner
```
Nothing else. No profiles, no letters, no app lists, no unlock counts, no device info.

### Why an invite lookup (ADR-0013, supersedes ADR-0012)
A non-member with a code may only `get` `invites/{code}` (no `list`), which shows the group name and member count and gives the group id. The group id is random, so knowing it means the person had a valid code. Codes expire after 7 days and any member can replace them.

## Rules summary (target)
| Operation | Allowed when |
|---|---|
| get invite | signed in; `list` denied |
| create invite | caller is a member of `groupId`; fields valid; `expiresAt` between `request.time + 6 days` and `+ 8 days` (a client can't add 7 days to a server timestamp); `groupName` and `memberCount` equal the group's after the batch; the group's `inviteCode` is set to this code in the same batch |
| delete invite | caller is a member of its group (used when making a new code or when the group is deleted) |
| update invite | only `memberCount` and `groupName`, each equal to the group's value after the batch (`getAfter`); caller is a member before (leaver) or after (joiner) the batch |
| read group | uid ∈ `memberIds` |
| create group | 20-character random id; the invite for `inviteCode` is created in the same batch and points at the group; exactly the 4 fields; `memberIds == [uid]`; caller's `users` doc gains the id in the same batch (max 3) |
| join group | only `memberIds` changes, adding exactly the caller; result ≤ 5; the invite for `inviteCode` exists and `expiresAt > request.time`; own member doc created in the same batch; caller's `users` doc gains the id (max 3) |
| new code | only `inviteCode` changes; caller is a member; the new invite exists after the batch and points at this group |
| leave group | only `memberIds` changes, removing exactly the caller; caller's `users` doc drops the id |
| rename group | only `name` changes; caller is a member |
| delete group | caller is the only member |
| member docs | read: members of the group. Write: own doc only, fields valid (`keys().hasOnly`) |
| cheers | create: sender and recipient are members, doc id matches `{date}_{from}_{to}` with the date between 2 days before and 1 day after server time (any time zone; stops inventing days), `presetId` 0–3, no update. Read and delete: the recipient |
| users/{uid} | read/write: owner only; `groupIds` size ≤ 3 |
| everything else | denied |

### Client operations
- **Create group:** batch { create `groups/{auto-id}`; create `invites/{code}`; set own member doc; add group id to `users/{uid}` }. Retry with a new code on collision (max 5).
- **Invite link:** `https://<host>/join/<CODE>?from=<display name>`. The name is read from the link for the preview label only; it is never written to Firestore.
- **Join:** `get invites/{code}` → show the preview → batch { add self to `memberIds`; set own member doc; update the invite's `memberCount`; add group id to `users/{uid}` }. Expired or missing code → "This code has expired" / "That code doesn't match a group".
- **New code:** batch { create `invites/{new}`; update `groups/{id}.inviteCode`; delete `invites/{old}` }.
- **Send encouragement:** create `cheers/{today}_{me}_{them}`; a second one the same day fails (doc exists) → the button shows "Sent today".
- **Receive:** on sync, read cheers addressed to me, show them (local notification if the app runs a periodic sync), then delete them.
- **Leave / Delete my data:** as before, plus update the invite's `memberCount` and `users/{uid}`; deleting the last member also deletes the invite and cheers.

### Accepted trade-offs
- A user can write any plausible progress for themselves (ADR-0014). Rules bound values but can't verify them.
- Codes can be guessed in theory (31^6 ≈ 888 million, 7-day lifetime, App Check). A guessed code reveals only a group name and a count.
- Encouragement arrives on the next sync, not instantly (no server push without Cloud Functions).

## Quotas (Spark plan)
50k reads / 20k writes / 20k deletes per day. Per active group member per day: ~1–4 writes (check-in, status, an occasional encouragement), reads = snapshot listener on ≤ 5 member docs. Roughly 2,000+ daily active group users fit comfortably. Watch usage in the Firebase console after launch. Moving to Blaze is an owner decision.
