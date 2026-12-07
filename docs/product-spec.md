# Product spec: 30-Day Reset (v1)

**One line:** help someone stop doomscrolling for 30 days, with a physical "key" hidden somewhere inconvenient, a letter from their day-1 self, and a few friends cheering them on.

**Platform:** Android first (target SDK 36). iOS maybe later.
**Launch:** 2027-01-12 (New Year resolution window). Closed test from ~2026-12-16.
**Tone:** encouraging, never shaming. A missed day gets support, not blame.

## v1 scope

### Onboarding (in order)
1. Welcome: what the 30 days look like.
2. **Pick apps to block.** Lists launchable apps (via `<queries>` for launcher intents, no `QUERY_ALL_PACKAGES`). Suggests common ones (TikTok, Instagram, YouTube, Reddit, X, Facebook, Snapchat) if installed. System apps, Settings, Play Store, dialer and this app are not selectable.
3. **Pair your key.** NFC phones: tap an NTAG213 sticker, then hide it somewhere inconvenient (copy suggests: garage, car, a friend's desk). No NFC (or user prefers): generate a QR code to print and hide. One key per user in v1.
4. **Write your day-1 letter** to your future self. Stored only on the phone, sealed until day 30. A few lines are picked to show on the block screen (user can choose or the app picks sentences).
5. **Blocking permission.** Prominent disclosure → explicit consent → system Accessibility settings (see `play-policy-checklist.md`). Declining is allowed. The app explains blocking won't work and offers to try again later.
6. **Notifications permission** (for check-in reminders), asked in context.
7. **Paywall** (see Payments). Shown after the letter, when the person is invested.
8. Optional: create or join a friend group.

### Daily use
- **Block screen:** opening a blocked app shows a calm full-screen page with a line from the letter, the current day/streak, and "Tap your sticker to unlock". Back/home always work.
- **Unlock:** tap the paired sticker (NFC reader mode on the block screen) or scan the QR → unlocked for a set time (default 15 min, user picks 5/15/30 at setup). Then it locks again, even if the app is still open.
- **Emergency unlock:** always available from the block screen. Starts a 24-hour wait with a gentle message. After 24 hours it unlocks (see open question Q2). Can be cancelled during the wait.
- **Daily check-in:** one tap ("How did today go?" with an optional mood). Keeps the streak. Local reminder at a time the user picks (WorkManager / inexact alarm, no server push).
- **Progress screen:** day X of 30, streak, calendar of check-ins, unlock count (local only).
- **Missed day:** supportive copy ("Welcome back. Day 12 is still yours."). Streak rule: see Q1.

### Friend groups
- 2–5 people. Create a group (name) → share an invite link `https://<host>/join/<CODE>` or the 6-character code.
- Each member sees every member's display name, current day, streak, and last check-in. Nothing else: never letters, app lists or unlock counts.
- A user can be in more than one group (cap: 3 groups, see Q6). Leave anytime.

### Day 30
- The letter unlocks with a small ceremony screen.
- **Shareable recap card** (image generated on device): days completed, streak, a line the user chooses to include (opt-in; the default card has no letter text). Shared through the Android share sheet.
- Offer: start another reset (and, later, the 3-month/1-year letters).

### Payments
- Free trial, then a **yearly subscription** via Google Play Billing. Hard paywall after the trial (see Q3 for trial mechanics).
- **Letters stay readable after a subscription ends.** Only writing new letters is paid.
- Paywall shows price, period, trial length, renewal and how to cancel (Play policy).
- v1 checks purchases on device (Billing Library `queryPurchasesAsync`). No server verification.

### Settings
- Change unlock duration, reminder time, re-pair key (requires the current key or the 24h emergency path), manage blocked apps (adding is instant, removing requires the key or the 24h path).
- **Delete my data:** leaves all groups, deletes server data and the anonymous account, wipes the local DB and Keystore key.
- Privacy policy, terms, subscription management link, app version.

## Later (not v1)
- 3-month and 1-year letters.
- Multiple stickers and schedules (e.g. work hours only).
- Sticker packs (physical product).
- "Link Google account" so groups survive a new phone (Firebase `linkWithCredential`; plan the uid model for it now).
- iOS.
- Server-side purchase verification and streak validation (would need Blaze plan / Cloud Functions).

## Non-goals
- Parental control or monitoring someone else's phone.
- Reading or analysing what people look at.
- Shaming, leaderboards ranking friends against each other, public profiles.

## Open questions (owner to decide; don't implement a guess)
| # | Question | Proposal |
|---|---|---|
| Q1 | What does a missed day do to the streak? | Streak resets but "day X of 30" keeps counting; one "grace day" per reset keeps the streak. |
| Q2 | What does the emergency unlock grant after 24h? | One unlock window of the normal length, not ending the reset. Separate "End my reset" in settings, also behind 24h. |
| Q3 | Trial mechanics: Play-managed free trial (payment method up front, auto-converts) or app-managed trial (no card, then hard paywall)? Length? | Play-managed 7-day trial on the yearly base plan. Simpler, and Play handles eligibility. |
| Q4 | What happens to an in-progress reset when access lapses (trial ends unpaid, subscription cancelled)? | Blocking and check-ins pause. Letter stays readable and still unlocks on day 30. |
| Q5 | Price and countries. | Owner. |
| Q6 | Max groups per user. | 3. |
| Q7 | Display name rules (real name vs nickname, length). | Nickname, 1–30 chars, chosen when creating/joining a group. |
| Q8 | Package name / applicationId (permanent once published). | `com.thirtydayreset.app` (placeholder in repo). |
| Q9 | Minimum age / target audience in Play Console. | 18+ (avoids Families policy). Revisit for 13+. |
| Q10 | **Day boundary**: when does a program day end? The design uses 4:00 a.m. (a 1 a.m. check-in counts for the evening before). This spec used midnight. | Undecided. Code uses the single constant `ProgramDay.DAY_BOUNDARY_HOUR` (currently 4, matching the approved copy). Changing it is one line. |

### Design vs. this spec (from `docs/design/screens.md`; owner to reconcile)
The approved design adds or changes these. Each needs a decision before it's built:
| # | Design says | Spec/backend today | Impact if adopted |
|---|---|---|---|
| D1 | FR-05 **Join preview**: a non-member sees group name, members and avatars before joining | Rules allow reads to members only | Needs a readable preview (e.g. a `get`-only rule for non-members, or a lookup doc). Rules + privacy change |
| D2 | FR-03/04 **Invite codes expire after 7 days**, "ask for a new code" | Code = group ID (ADR-0012), no expiry, can't rotate | Expiry is enforceable in rules. Issuing a new code needs the lookup-collection alternative in ADR-0012 |
| D3 | FR-07 **Send encouragement** (preset kind words, one per friend per day, received as a notification) | No messages on the server. No server push in v1 | New server data (sender, recipient, preset id, date) + rules. Delivery only when the recipient's app syncs (no FCM without a server) |
| D4 | FR-06 shows **"days kept"** (total), **"Missed yesterday"**, **"Paused"**, **"Day 30 done"** | Member doc has `currentDay`, `streak` (consecutive), `lastCheckIn` | Probably add `daysKept` and a `status` field. Rules + data model + Data safety change |
| D5 | FR-04 "**You're already in a group**": one group per user | Q6 proposed up to 3 | Settles Q6 at 1 if adopted |
| D6 | PW-01 paywall has a **close X → letters-only mode** | "Hard paywall after trial" | Settles Q3/Q4: lapsed users keep letters, blocking pauses |
| D7 | EM: after 24 h, apps open **for 24 h** | Q2 proposed one normal unlock window | Settles Q2 if adopted |
| D8 | ON-04 daily time, "time back" estimate, **home-screen widgets** (Glance), quick-settings tile, splash screen | Not in v1 scope above | Scope: decide which ship by Jan 12 |
| D9 | Group name 30 chars, display name 20 chars | Rules allow 40 / 30 | Tighten rules to match (no privacy impact) |

