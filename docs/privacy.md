# Privacy and data handling

**Principle:** the app works for someone who never wants anything to leave their phone. Friend groups are the only feature that uses a server, and they share only progress numbers and a nickname.

**One stated exception (owner decision 2026-12-16, ADR-0016):** the NFC sticker ships with every trial, so a shipping address has to leave the device so we can mail it. It is used only to mail the sticker. Where it is stored, how long it is kept, and whether it is collected in the app or on an external web page are open (product-spec Q18, Q21). Until they are decided and the policy is updated, nothing here may collect an address.

## Data inventory
| Data | Where | Leaves device? | Who can see it | Deleted by |
|---|---|---|---|---|
| Letters (day-1, later 3M/1Y) | Encrypted Room DB | **Never** | Only the user (sealed until unlock date) | Delete my data / uninstall |
| Blocked app list | Encrypted DB | **Never** | User | same |
| NFC tag / QR pairing | Encrypted DB (SHA-256 fingerprint only) | **Never** | — | same |
| Check-in history, mood, unlock events, emergency requests | Encrypted DB | **Never** | User | same |
| Foreground app package (blocking) | Memory only, not stored | **Never** | — | — |
| Anonymous Firebase uid | Firebase Auth + device | Yes (if groups used) | Group members see it in `memberIds` | Delete my data |
| Display name, startDate, currentDay, daysKept, lastCheckIn, status | Firestore member doc | Yes (if groups used) | Members of that group | Leave group / Delete my data |
| Group name, current invite code, member uids | Firestore group doc | Yes (if groups used) | Members of that group | Last member leaving |
| Invite preview: group name, member count, expiry | Firestore invite doc | Yes (if groups used) | Anyone who has the code, for 7 days | New code / expiry cleanup / last member leaving |
| Inviter's display name in a shared invite link | The link text only (not stored by us) | Only when a member shares a link | Whoever receives the link | n/a |
| Encouragement: sender uid, recipient uid, preset number, date | Firestore cheer doc | Yes (if used) | The recipient | Recipient after reading / leaving |
| List of the user's group ids (max 3) | Firestore users doc | Yes (if groups used) | Only the user | Delete my data |
| Shipping address (name and postal address) for the sticker | Not decided: external web page or in-app (Q18); storage and retention not decided (Q21) | Yes, by design (the one exception) | Owner only (to be confirmed) | To be decided (Q21) |
| Purchase state | Google Play (on-device query) | Handled by Google | — | Google Play |
| Last known subscription state (state, plan, purchase time, trial end; no purchase token or order ID) | App preferences on the device | **Never** | — | Delete my data / uninstall |
| Held invite (the link's code and inviter's name, or only that a code will be typed) | App preferences on the device | **Never** | — | Opening the join screen / Delete my data / uninstall |
| App Check / Play Integrity tokens | Google | Device integrity signal, no user content | — | — |

## Rules for code (summarised in CONTRIBUTING.md)
1. Personal content stays in `:core:data`. `:core:remote` can't see it (no module dependency) and Firestore rules reject unknown fields.
2. Accessibility: read `event.packageName` only. Don't store or log it beyond the current decision. See `docs/blocking.md`.
3. No analytics, crash reporting, ads or attribution SDKs in v1. Play Console vitals covers crashes/ANRs. Adding one needs an ADR + this doc + Data safety update.
4. Release builds don't log user content, package names, tag IDs or uids. Use a debug-only logger.
5. Backups off (`allowBackup="false"` + `data_extraction_rules.xml` excludes all). The DB key is non-exportable from the Keystore anyway.
6. Recap card: generated on device. It never includes letter text.
7. Bug reports and GitHub issues must not contain letter text or app lists (issue template says so).

## Delete my data (in-app, required by Play)
1. For each group: leave (or delete if last member) and delete own member doc. Batched per group.
2. Delete the Firebase anonymous user (`currentUser.delete()`).
3. Stop blocking, close the DB, delete the DB file and `db.passphrase.enc`, delete the Keystore alias, clear DataStore.
4. Cancel reminders/WorkManager jobs. Return to the welcome screen.
If offline: do local wipe immediately, keep a "pending server deletion" flag in plain prefs (only the uid) and retry on next launch. Show the user it's pending.
Web fallback: `firebase/hosting/public/delete-account/` (email request, owner handles manually within 30 days).

## Data safety form (draft answers. Owner confirms in Play Console)
- **Data collected:** Personal info → Name (display name; optional, only for groups). App activity → Other actions (current day, days kept, status, check-in time, preset encouragements; optional, only for groups). App info and performance → none. Device or other IDs → Firebase uid (treat as "Device or other IDs" / user IDs; confirm against current Play definitions).
- **Purpose:** App functionality (friend groups). Not for analytics, ads or personalisation.
- **Shared with third parties:** No (Google Firebase is a service provider processing on our behalf).
- **Encrypted in transit:** Yes (Firebase uses TLS).
- **Deletion:** Users can request deletion. In-app + web page.
- **Optional:** Yes. Groups are optional, so all collected data is optional.
- **Shipping address (pending, ADR-0016):** Personal info → Name, Address. Purpose: App functionality (mailing the sticker). Optional/required and sharing with a carrier or fulfilment service: confirm when decided. If the address is collected inside the app it **must** be declared here; if collected on an external web page, the privacy policy still has to cover it and the Play listing must not imply nothing is collected. Wording for Quebec Law 25 and PIPEDA needs a lawyer check (Q21).
- Data processed only on device (letters, app list, usage) is **not "collected"** under Play's definition, but describe it in the privacy policy.

## Privacy policy
Draft at `firebase/hosting/public/privacy/index.html`, deployed with Firebase Hosting. Owner fills in entity, contact, effective date and audience before the first closed-test upload. Before any address is collected it must also say what the address is for, who receives it, how long it is kept and how to ask for deletion (it currently says nothing about shipping).
