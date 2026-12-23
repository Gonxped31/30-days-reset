# Product spec: 30-Day Reset (v1)

**One line:** help someone stop doomscrolling for 30 days, with a physical "key" hidden somewhere inconvenient, a letter from their day-1 self, and a few friends cheering them on.

**Platform:** Android first (target SDK 36). iOS maybe later.
**Launch:** 2027-01-12 (New Year resolution window). Closed test from ~2026-12-16. **Canada only** at launch (Play listing restricted to Canada, D12).
**Tone:** encouraging, never shaming. A missed day gets support, not blame.

## v1 scope

### Onboarding (in order)
1. Welcome: what the 30 days look like.
2. **Pick apps to block.** Lists launchable apps (via `<queries>` for launcher intents, no `QUERY_ALL_PACKAGES`). Suggests common ones (TikTok, Instagram, YouTube, Reddit, X, Facebook, Snapchat) if installed. System apps, Settings, Play Store, dialer and this app are not selectable.
3. **Pair your key.** NFC phones: tap an NTAG213 sticker, then hide it somewhere inconvenient (copy suggests: garage, car, a friend's desk). No NFC (or user prefers): generate a QR code to print and hide. One key per user in v1. The NFC sticker is core to onboarding and ships with every trial (D11, ADR-0016); fulfilment is in "Sticker fulfilment" below.
4. **Write your day-1 letter** to your future self. Stored only on the phone, sealed until day 30. The user picks one line from it to show on the block screen; the rest stays sealed.
5. **Blocking permission.** Prominent disclosure → explicit consent → system Accessibility settings (see `play-policy-checklist.md`). Declining is allowed. The app explains blocking won't work and offers to try again later.
6. **Notifications permission** (for check-in reminders), asked in context.
7. **Paywall** (see Payments). Shown after the permissions, when the person is invested. It has a close button: closing it leads to letters-only mode.
8. Optional: create or join a friend group.

### Daily use
- **Block screen:** opening a blocked app shows a calm full-screen page with a line from the letter, the current day and days kept, and "Tap your sticker to unlock". Back/home always work.
- **Unlock:** tap the paired sticker (NFC reader mode on the block screen) or scan the QR → unlocked for a set time (default 15 min, user picks 5/15/30 at setup). Then it locks again, even if the app is still open.
- **Emergency unlock:** always available from the block screen. Starts a 24-hour wait with a gentle message. After 24 hours it grants **one normal unlock window** (the user's unlock duration); the reset continues. Can be cancelled during the wait.
- **End my reset:** in Settings. Also starts a 24-hour wait, then stops blocking for good. Letters stay. Can be cancelled during the wait.
- **Daily check-in:** one tap ("How did today go?": Kept it / Mostly / Missed today, optional note). Local reminder at a time the user picks (WorkManager / inexact alarm, no server push).
- **Day boundary:** a program day ends at **4:00 a.m.** local time, so a 1 a.m. check-in counts for the evening before (`ProgramDay.DAY_BOUNDARY_HOUR`). Between midnight and 4:00 a.m. Today shows a notice that it is still the previous day for the reset (HM-01). Confirmed 2026-12-12 after the owner saw the app a day behind the phone.
- **Progress screen:** day X of 30, **days kept** (the main number), calendar of check-ins, unlock count (local only). No streak counter.
- **Missed day:** supportive copy. A missed day resets nothing: "day X of 30" keeps counting and "days kept" simply doesn't grow.

### Friend groups
- 2–5 people. Create a group (name, 1–30 characters) → share an invite link `https://<host>/join/<CODE>` or the 6-character code.
- **Invite codes expire after 7 days.** Any member can make a new code; the old one stops working.
- **Before joining**, someone with a code sees only the group name and the number of members. No member names. A shared invite link also shows who sent it (the inviter's display name is part of the link).
- Each member sees every member's display name (1–20 characters), current day, days kept, last check-in and status (checked in, not yet, missed yesterday, paused, day 30 done). Nothing else: never letters, app lists or unlock counts.
- **Encouragement:** members can send another member one preset kind word per day, from a fixed list. No free text, no conversations. It shows up when the recipient's app next syncs (no server push in v1).
- A user can be in **up to 3 groups**. Leave anytime.

### Day 30
- The letter unlocks with a small ceremony screen.
- **Shareable recap card** (image generated on device): days kept out of 30 and the 30-day calendar. No letter text. Shared through the Android share sheet.
- Offer: start another reset (and, later, the 3-month/1-year letters).

### Payments
- One subscription product with two base plans, sold through Google Play Billing:
  - **Yearly: $29.99 USD**, with a Play-managed 7-day free trial (offer on this base plan only). Preselected on the paywall.
  - **Monthly: $7.99 USD**, no free trial.
  - No lifetime purchase at launch (may be added later; it can't be withdrawn once sold).
  - Prices are set in USD; Play converts them for other countries. Review the converted prices before launch and adjust any that look odd. Launch is Canada only (D12), so the CAD price is the one that matters first.
- **Letters-only mode** when someone closes the paywall without starting the trial, or when access lapses: blocking and sticker unlock pause; the Friends tab stays usable and friends see "Paused"; check-ins and letters keep working, and the letter still opens on day 30.
- **Letters stay readable after a subscription ends.** Only writing new letters is paid.
- Paywall shows price, period, trial length, renewal and how to cancel for the selected plan (Play policy). Prices always come from Play Billing, never hard-coded.
- v1 checks purchases on device (Billing Library `queryPurchasesAsync`). No server verification.

### Settings
- Change unlock duration, reminder time, re-pair key (requires the current key or the 24h emergency path), manage blocked apps (adding is instant, removing requires the key or the 24h path).
- **Delete my data:** leaves all groups, deletes server data and the anonymous account, wipes the local DB and Keystore key.
- Privacy policy, terms, subscription management link, app version.

### Sticker fulfilment (decided 2026-12-16, D11 to D13; ADR-0016)
- The sticker ships with every trial. People will not print a QR code or buy a tag themselves.
- Launch market: Canada only. The Play listing is restricted to Canada.
- Self-ship by Canada Post Lettermail (about CAD 1.44; estimated about USD 1.84 per order all-in), in twice-weekly batches.
- Hardware: NTAG213 25 mm sticker on a printed card, pre-encoded. Buy 500 to 1,000 at a time and check each batch with TagInfo.
- Collecting the shipping address is the one stated exception to "nothing leaves the device" (see `docs/privacy.md`).
- Unresolved details (trial length, price, address form, supplier, abuse limits, retention wording) are in "Still open" (Q16 to Q21).

## Later (not v1)
- Daily-time question in onboarding and the "hours back" estimate on the recap.
- Home-screen widgets and the "Lock now" quick settings tile (designs are in `docs/design/` under "Not in v1").
- 3-month and 1-year letters.
- **Letter backup** (planned for the first update after launch): an optional backup file encrypted with a passphrase the user picks, saved wherever they choose (e.g. their own Google Drive) through the system file picker. Restoring on a new phone needs the file and the passphrase. Nothing is sent to our server. Needs an ADR and a `docs/privacy.md` update before it's built.
- Multiple stickers and schedules (e.g. work hours only).
- Selling extra stickers or sticker packs separately (the first sticker ships with the trial, D11).
- "Link Google account" so groups survive a new phone (Firebase `linkWithCredential`; plan the uid model for it now).
- iOS.
- Server-side purchase verification and progress validation (would need Blaze plan / Cloud Functions).

## Non-goals
- Parental control or monitoring someone else's phone.
- Reading or analysing what people look at.
- Shaming, leaderboards ranking friends against each other, public profiles.

## Decisions (2026-12-07)
| # | Topic | Decision |
|---|---|---|
| Q1 | Missed day | Resets nothing. "Days kept" is the main number. No streak counter anywhere. |
| Q2 | Emergency unlock | After the 24-hour wait: one normal unlock window. Separate "End my reset" in Settings, also behind 24 hours. |
| Q3 | Trial | Play-managed 7-day free trial on the yearly base plan. |
| Q4 | Access lapses | Letters-only mode (see Payments). |
| Q6 | Groups per user | Up to 3. |
| Q7 | Names | Group name 1–30 characters, display name (nickname) 1–20, chosen per group. |
| Q9 | Audience | 18+. |
| Q10 | Day boundary | 4:00 a.m. local time. |
| D1 | Join preview | Group name and member count only. |
| D2 | Invite codes | Expire after 7 days; any member can make a new one. Replaces "code = group ID" (ADR-0013 supersedes ADR-0012). |
| D3 | Encouragement | Kept, as preset messages only, one per sender per recipient per day. |
| D4 | Member fields | Add `daysKept` and `status`. |
| D6 | Paywall | Closable, leading to letters-only mode. |
| D8 | Scope | Daily time, hours back, widgets and quick settings tile move to Later. The system splash (app icon on the background color) stays. |
| D9 | Lengths | Rules match the design: 30 / 20 characters. |
| Q12 | Inviter name | Invite links carry the inviter's display name for that group (`https://<host>/join/<CODE>?from=<name>`), so the preview can say "{name} invited you". It lives only in the link the member shares; it isn't stored on the server. Typed codes carry no name. |
| Q5 | Price | Yearly $29.99 USD with the 7-day trial; monthly $7.99 USD with no trial; no lifetime at launch. USD prices with Play's automatic conversion, reviewed per country before launch. |
| Q14 | Letter backup | Yes, as an optional passphrase-encrypted file the user keeps (see Later). Not in the launch build. |
| Q15 | Icon and color | Icon direction (paper calendar + sticker) approved. Dynamic color stays off. |
| Q8 | applicationId | `com.thirtydayreset.app` (2026-12-13). Permanent once published (ADR-0015). It does not have to match the store name, so Q11 can still change the app name freely. |
| D10 | Unlock notifications | (2026-12-13) While unlocked: an ongoing "Unlocked until {time}" notification with a live countdown and a "Lock now" action. One minute before the window ends: "One minute left" / "Your apps lock at {time}." (an unlock covers every blocked app, so it names none). |
| Q13 | Ending early | After "End my reset", the sealed letter still opens on its original day-30 date. It was written to the person on day 30, and it gives a reason to come back. |
| D11 | Sticker | (2026-12-16) The NFC sticker is core to onboarding and ships with every trial. People will not print a QR code or buy a tag. ADR-0016. |
| D12 | Launch market | (2026-12-16) Canada only. The Play listing is restricted to Canada. ADR-0016. |
| D13 | Fulfilment | (2026-12-16) Self-ship by Canada Post Lettermail (about CAD 1.44; est. about USD 1.84 per order all-in), twice-weekly batches. NTAG213 25 mm sticker on a printed card, pre-encoded. Buy 500 to 1,000 at a time and check each batch with TagInfo. The shipping address is the one stated exception to "nothing leaves the device" (`docs/privacy.md`). ADR-0016. |
| D14 | Letters-only mode | (2026-12-22) Without a subscription the Friends tab stays usable and the person shows as "Paused" to their groups. Emergency unlock is hidden while blocking is off; a 24-hour wait already running is kept. |
| D15 | After day 30 | (2026-12-23) "Keep blocking, no counting" keeps blocking on, hides the calendar, and friends see "Day 30 done". |

## Still open
| # | Question | Notes |
|---|---|---|
| Q11 | App and store name | Working candidate "Thirty Evenings" (subtitle "Stop Doomscrolling"), pending a Play Store search and trademark check. "30-Day Reset" is used until then. |
| Q16 | Trial length | 14 days, or the clock starts at the first sticker tap? Mail takes 3 to 6 days. Lean, not decided: start the clock at the first sticker tap. (Q3 sets a 7-day trial; this question may change it.) |
| Q17 | Price | Break-even trial-to-paid conversion is about 18% at USD 5 and about 11% at USD 8, given the fulfilment cost. Not decided (Q5 stands until this is). |
| Q18 | Address form | External web page, or inside the app? In-app collection must be declared in Play Data safety. Lean, not decided: external web page. |
| Q19 | Sticker supplier | Pilot 100 tags on several phones before choosing. Not decided. |
| Q20 | Abuse limits | One sticker per Google account and address; claim only with an active trial. Lean, not decided. |
| Q21 | Retention wording | Lawyer check of the address retention and privacy wording against Quebec Law 25 and PIPEDA. Not decided. |
