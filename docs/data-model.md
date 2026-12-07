# Data model and security rules design

Two stores with a hard wall between them: an **encrypted on-device DB** (`:core:data`) for everything personal, and **Firestore** (`:core:remote`) for the tiny amount of group data. The modules can't depend on each other (enforced by `scripts/check-privacy.sh`). `:app` maps local state to `MemberStatus` when syncing.

## On-device (Room + SQLCipher). Never leaves the phone
Draft entities, to be finalised in M1:
| Entity | Fields (draft) |
|---|---|
| `ResetPlan` | id, startDate (LocalDate), lengthDays (30), unlockMinutes, status (active/paused/completed/ended), endedAt |
| `BlockedApp` | packageName, label, addedAt |
| `PairedKey` | kind (NFC_TAG/QR_CODE), fingerprintSha256, pairedAt |
| `Letter` | id, kind (DAY1; later 3M/1Y), body, createdAt, unlockOn (LocalDate), openedAt, blockScreenLines (JSON list) |
| `CheckIn` | date (LocalDate, PK), checkedInAt, mood (nullable) |
| `UnlockEvent` | startedAt, endsAt, source (KEY/EMERGENCY). Local stats only |
| `EmergencyRequest` | requestedAt, requestedElapsedRealtime, readyAt, cancelledAt, consumedAt |
| `GroupMembershipCache` | groupId, name, joinedAt, displayName. Local mirror for offline UI |

- DB key: random 32 bytes, wrapped by an AES-GCM Keystore key (`DatabasePassphrase`). Backups are disabled, so a new phone starts fresh. This is the intended trade-off.
- Schema exported to `core/data/schemas/`. Every change needs a migration + test.

## Firestore. The whole server-side model
```
groups/{groupId}                  # groupId == inviteCode, e.g. "K7M2QX"
  name:       string (1–40)
  inviteCode: string == groupId, ^[A-HJKMNP-Z2-9]{6}$ (no I, L, O, 0, 1)
  createdAt:  timestamp (== request.time on create)
  memberIds:  array<string uid>, 1–5 entries

groups/{groupId}/members/{uid}
  displayName: string (1–30)
  startDate:   string "YYYY-MM-DD" (local date the reset began)
  currentDay:  int 0–400
  streak:      int 0–currentDay
  lastCheckIn: timestamp | null
```
Nothing else. No user profile collection, no letters, no app lists, no unlock counts, no device info.

### Why groupId == inviteCode (ADR-0012)
The 6-character code fallback needs code → group lookup. Without Cloud Functions or a second lookup collection, a non-member can't query groups (members-only reads). Using the code as the document ID means "knowing the code" is the proof needed to join: the joiner writes directly to `groups/{code}`. Codes have 31^6 ≈ 888 million values. App Check limits scripted guessing. Trade-off: a code can't be rotated without moving the group.

## Rules summary (`firebase/firestore.rules`)
| Operation | Allowed when |
|---|---|
| read group (get/list) | signed in and uid ∈ `memberIds`. List queries must filter `memberIds array-contains uid` |
| create group | id is a valid code, `inviteCode == id`, exactly the 4 fields, `memberIds == [uid]`, `createdAt == request.time` |
| update group: join | only `memberIds` changes. Adds exactly the caller. Caller wasn't a member. Result ≤ 5 |
| update group: leave | only `memberIds` changes. Removes exactly the caller. At least 1 member remains |
| update group: rename | only `name` changes. Caller is a member |
| delete group | caller is the only member |
| read member docs | caller is a member of the group |
| create own member doc | doc id == uid. Caller is a member **after** this request (`getAfter`, works with the join batch). Fields valid |
| update own member doc | doc id == uid. Caller is a member. Fields valid |
| delete own member doc | doc id == uid (also after leaving, for cleanup) |
| everything else | denied |

`validMember` uses `keys().hasOnly([...])`. That's the server-side privacy guard against client bugs.

### Client operations (must match rules exactly)
- **Create group:** generate code → batch { set `groups/{code}` with `createdAt: serverTimestamp()`, `memberIds: [uid]`; set own member doc } → on `PERMISSION_DENIED` (collision with an existing group) retry with a new code (max 5).
- **Join:** normalise code → batch { update `groups/{code}` `memberIds: arrayUnion(uid)`; set own member doc } → `PERMISSION_DENIED`/`NOT_FOUND` → "That code didn't work. Check it with your friend." (wrong code and full group look the same to a non-member).
- **Update status:** set own member doc (full doc, all fields).
- **Leave:** if last member → batch { delete member doc; delete group } else batch { update `memberIds: arrayRemove(uid)`; delete member doc }.
- **Delete my data:** leave every group as above → `FirebaseAuth.currentUser.delete()` → sign out.

### Accepted trade-offs
- A user can write any plausible streak for themselves (ADR-0009). Rules bound values but can't verify them.
- Brute-forcing codes is possible in theory. Mitigated by code space + App Check. Revisit if groups ever hold anything sensitive (they don't).
- Members' uids are visible to each other in `memberIds`. They're random and meaningless outside Firebase.

## Quotas (Spark plan)
50k reads / 20k writes / 20k deletes per day. Per active group member per day: ~1–3 writes (check-in + status), reads = snapshot listener on ≤ 5 member docs. Roughly 2,000+ daily active group users fit comfortably. Watch usage in the Firebase console after launch. Moving to Blaze is an owner decision.
