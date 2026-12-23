# 30-Day Reset: Screens, flows and copy (v1)

Companion to `design-system.md`. Every string here is final draft copy and matches `mockups.html` (each screen ID there has a night and a day frame); put it in `strings.xml` with the screen ID as a prefix (for example `bl01_title`). Placeholders: `{app}`, `{n}`, `{time}`, `{date}`, `{name}`, `{location}`, `{price}`.

Conventions used below:
- **Primary** = filled button, **Tonal** = tonal button, **Text** = text button.
- "TB:" = TalkBack label when it differs from the visible text.
- Times use the device's 12/24-hour setting. Dates use the device locale.
- "Day" boundary (decided): a program day runs until **4:00 a.m.** local time, so a check-in at 1 a.m. counts for the evening before.
- Audience (decided): adults, 18+.
- "Days kept" is the main number everywhere. A missed day never resets anything; there is no consecutive-run counter in v1.
- Items moved out of v1 are in the appendix "Later: not in v1" at the end of this file.

---

## 0. Flow map

```
First launch
  ON-01 Welcome ─► ON-02 How it works ─► ON-03 Pick apps
     ─► ON-05 Pair sticker ──(no NFC)──► ON-06 QR code
            │                               │
            ▼                               ▼
         ON-05b Where is it? ◄──────────────┘
     ─► ON-07 Write letter ─► ON-08 Pick your line ─► ON-09 Seal
     ─► PERM-01 Accessibility disclosure ──Agree──► PERM-02 System settings hand-off ─► (returns)
            │ Not now ─► PERM-01b "Blocking needs this" sheet ─► back to PERM-01 or Home (blocking off)
     ─► PERM-03 Notifications ─► PW-01 Paywall ──trial started──► HM-01 Today (day 1)
                                     └─ X ─► HM-01 in letters-only mode

Daily
  HM-01 Today ─► HM-02 Check-in sheet ─► HM-01 (checked in)
  Reminder notification ─► HM-02

Blocking
  open blocked app ─► BL-01 Block screen ─► sticker tap ─► BL-02 Unlocked ─► (timer ends) ─► BL-01
                          │ no NFC: Scan code ─► BL-03 QR scan ─► BL-02
                          │ Back to home screen ─► launcher
                          └ Emergency unlock ─► EM-01 ─► EM-02 Waiting (24 h) ─► EM-03 Ready ─► one unlock window (BL-02 timer)

Friends
  FR-01 Empty ─► FR-02 Create ─► FR-03 Invite ─► FR-06 Group
             └► FR-04 Join with code ─► FR-05 Preview ─► FR-06 Group
  FR-06 (in 1–2 groups) ─► "Start or join another group" ─► FR-09 ─► FR-02 or FR-04
  FR-06 chip row (2+ groups) switches between groups; up to 3 groups
  Invite link (app link) ─► FR-05 Preview ─► FR-06 (if no app: Play Store, then deferred link)

Day 30
  notification at 7:00 / first open on day 30 ─► D30-01 Arrival ─► D30-02 Letter ─► D30-03 Recap
  Today once the 30 days are over (day 31) ─► D30-04 What next

Settings
  ST-01 ─► ST-02 Unlock duration │ ST-03 Blocked apps │ ST-04 Sticker │ ST-05 Reminders
         │ ST-06 Subscription │ ST-07 Account & data ─► ST-08 Delete │ ST-09 Privacy policy │ ST-10 Appearance
         │ ST-11 End my reset ─► 24 h wait ─► reset ended (HM-01 "reset ended")
```

Global states that can appear on any main tab (HM, FR, LT, ST):
- **Offline banner** (only on screens that need the network: Friends, Paywall, Delete account): icon `cloud_off` + "You're offline. Friends will update when you're back." Blocking, check-ins and letters work fully offline.
- **Blocking is off banner** (Accessibility service disabled or killed): icon lock_open + "Blocking is paused because the permission was turned off." Action: "Turn it back on" → PERM-01 (disclosure shown again, then settings).
- **Battery restriction banner** (service stopped by the OEM): "Your phone stopped blocking in the background. Allow 30-Day Reset to run unrestricted." Action: "Show me how" → opens battery optimization settings.

---

## 1. Onboarding

### ON-01 Welcome
**Purpose:** set the tone in five seconds.
**Content:** cut-paper illustration (night: phone resting in an open drawer, lamp glow, coral sticker on the drawer front).
- Title (headlineLarge): "Thirty evenings, back"
- Body: "A small daily ritual to step away from endless scrolling. No shame, no streak police. Just you, a sticker and a letter."
- Age and terms line (bodySmall, above the button): "For people 18 and over. By continuing, you agree to the Terms and Privacy Policy." (links)
- Primary: "Begin"
- Text: "I have an invite code" (goes to FR-04 after onboarding finishes; code is held)
**States:** none. If the app was opened via an invite link, add a card above the button: "{name} invited you to {group}. You'll join after setup." The inviter's name appears only because it is part of the link (see FR-05).

### ON-02 How it works
**Purpose:** explain the three mechanics before asking for anything. This is a real sequence, so numbered.
- Title: "How it works"
- 1 (icon apps): "**Pick the apps that pull you in.** Opening one shows your own words instead."
- 2 (icon coral sticker): "**Unlock by walking to a sticker.** Put it in another room. The short walk gives you a moment to choose."
- 3 (icon mail): "**Write to yourself today.** Your letter opens on day 30."
- Footnote (bodySmall): "Stuck? An emergency unlock is always there, after a 24-hour wait."
- Primary: "Pick my apps"

### ON-03 Pick apps (Step 1 of 4)
**Purpose:** choose apps to block.
- Title: "Which apps pull you in?"
- Body: "Pick the ones you open without thinking. You can change this later."
- Search field: placeholder "Search apps"
- Section "Suggested" (installed apps from a known list of social/video apps), then "All apps" (alphabetical). Each row: app icon from PackageManager, label, checkbox (row is the touch target).
- Footer counter: "{n} apps picked" ; Primary: "Continue" (disabled at 0; TB when disabled: "Continue, pick at least one app").
**States:**
- Loading: 6 skeleton rows (shimmer off when reduced motion).
- Searching: keyboard open, list replaced by results with a count header ("2 results").
- Empty search: "No apps match “{query}”."
- None of the suggested apps installed: hide "Suggested".
- Picked 8+: inline note "That's a lot. Fewer apps often works better, but it's your call."
- System/critical apps (Phone, Settings, this app, launcher, emergency) are not listed.

### ON-05 Pair sticker (Step 2 of 4)
**Purpose:** register one NFC tag's UID as the unlock key.
- Title: "Pair your sticker"
- Body: "Hold the back of your phone flat against the coral sticker. Keep it there for a second."
- Status line (live region): see states.
- Tip card (pin icon): "**Put it somewhere you have to walk to.** A drawer in another room works well. The walk is the point."
- Text: "No NFC? Use a QR code instead"
- Text (small, below): "Don't have a sticker yet?" → sheet: "Any NFC sticker works (NTAG213 or similar, a few cents each). Until it arrives, you can use a printed QR code." Buttons: "Use a QR code for now", "Close".
**States:**
- Listening: "Ready. Waiting for your sticker" (pulsing mustard dot; static when reduced motion).
- Reading: "Hold still…"
- Success: sticker "press" animation + haptic, mustard check badge on the sticker; title "Paired", body "This sticker is now your key.", status "Paired. Continuing in a moment". Auto-continue after 1.2 s to ON-05b (or tap "Continue").
- Unsupported tag / read failed: error icon + "Couldn't read that. Hold the phone still against the sticker for a second." (stay listening).
- NFC off: static sticker, "NFC is turned off." Primary: "Turn on NFC" (opens NFC settings). Returns and resumes listening.
- No NFC hardware: skip directly to ON-06 with a one-line intro: "Your phone doesn't have NFC, so you'll use a printed code instead."

### ON-05b Where is it?
**Purpose:** save a location label, shown on the block screen.
- Title: "Where will your sticker live?"
- Chips: "Kitchen drawer", "Hallway", "Bookshelf", "Another room", "Somewhere else".
- Field: "Or describe it", placeholder "e.g. Top shelf, blue box", counter "0 / 30".
- Body small: "We'll remind you where it is when you need it."
- Primary: "Continue" · Text: "Skip"

### ON-06 QR code fallback
**Purpose:** same mechanic without NFC.
- Title: "Your unlock code"
- Body: "Print this code or save it to another device, and put it somewhere you have to walk to. Scanning it unlocks your apps."
- Large QR (unique per install; encodes a random secret, not personal data) on cream paper card with pine modules, caption "30-Day Reset unlock code". Footnote (lock icon): "A random code. It contains nothing about you."
- Primary: "Print or save as PDF" (Android print framework) · Tonal: "I've placed it, scan to test"
- Test scan → camera (CameraX + ML Kit barcode): title "Scan to test", body "Point the camera at the code you printed.", overlay "Looking for your code…", Text "Cancel". Success: frame turns mustard with a check, overlay "Code found", title "That's the one", body "Your code is paired. Scanning it will unlock your apps.", Primary "Continue".
**States:** camera permission denied: "To scan your code, allow camera access." Primary "Allow camera" / "Open settings" (if permanently denied). Wrong code: "That's a different code. Scan the one you printed from 30-Day Reset."

### ON-07 Write your letter (Step 3 of 4)
**Purpose:** the emotional anchor.
- Title: "Write to yourself, 30 days from now"
- Body: "Why are you doing this? How do you feel tonight? You'll read it again on day 30."
- Prompt chips (tap inserts a starter line; selected chip shows check): "Why I'm doing this", "How I feel right now", "What I want my evenings to feel like", "What I'm worried about"
- Letter sheet with today's date, Young Serif text field, ruled lines. Placeholder: "Dear me in {month}," (pre-filled as editable text).
- Footer: lock icon + "Stays on this phone, sealed until {date}" · counter "{n} / 2000"
- Primary: "Next: pick a line to carry" (enabled at ≥ 40 characters; TB when disabled: "Write at least a few sentences to continue").
**States:** draft auto-saved every 2 s and on background. Over 2000 chars: counter turns `error` with text "That's the limit. Keep the rest for the next letter."

### ON-08 Pick your line
**Purpose:** choose the one sentence shown on the block screen; the rest stays sealed.
- Title: "Pick one line to carry with you"
- Body: "You'll see it whenever you open a blocked app. The rest of your letter stays sealed."
- The letter split into sentences as selectable paper strips (radio behavior). Long sentences > 140 characters are offered trimmed with a "…edit" option.
- Text: "Write a different line" → single-line field (max 120 chars).
- Preview card (always night colors, like the block screen) updates live: label "Preview on your block screen", then "“{line}”"
- Primary: "Use this line"

### ON-09 Seal
**Purpose:** ritual moment; makes the lock-up feel real.
- Animation: sheet folds into the coral envelope, mustard seal stamps (900 ms; crossfade when reduced motion).
- Title: "Sealed until {date}"
- Body: "Only you can open it, on day 30. It's stored on this phone and never sent anywhere."
- Primary: "Continue"

---

## 2. Permissions

### PERM-01 Accessibility disclosure (Step 4 of 4)
**Purpose:** Google Play prominent disclosure + explicit consent, shown in-app before any system dialog/settings.
Requirements met: shown during normal use, not only in the privacy policy; states what data is accessed, how it's used, and that it isn't shared; consent is an affirmative tap; dismissing or navigating back is never treated as consent.
- Icon: shield in sage container.
- Title: "One permission, used for one thing"
- Body: "To lock the apps you picked, 30-Day Reset uses Android's Accessibility service."
- Card row 1 (check): "**What it does** Notices which app is open, so your block screen can appear when you open one you picked."
- Card row 2 (x): "**What it never does** Read, record or share what's on your screen. See your messages, passwords or typing. Send your app use anywhere."
- Body: "You can turn it off anytime in Settings > Accessibility. Blocking stops, and your letter and progress stay."
- Link: "Read the privacy policy" (opens ST-09)
- Primary: "Agree and continue" → PERM-02
- Text: "Not now" → PERM-01b
**States:** returning user with the service already on → screen is skipped.

### PERM-01b "Not now" sheet
- Title: "Blocking needs this permission"
- Body: "Without it, the app can't tell when you open a blocked app. You can still check in, use your calendar and read your letter."
- Primary: "Go back" (to PERM-01) · Text: "Continue without blocking" (Home shows the "Blocking is off" banner).

### PERM-02 System settings hand-off
**Purpose:** guide the user through Android's Accessibility settings, then detect return.
- Title: "Turn on 30-Day Reset in Accessibility"
- Steps (numbered, it's a sequence): "1. Tap **Open settings**" / "2. Find **Installed apps** or **Downloaded apps**, then **30-Day Reset**" / "3. Turn on **Use 30-Day Reset**, then confirm"
- Small illustration of the toggle (generic, not a screenshot).
- Primary: "Open settings" (`ACTION_ACCESSIBILITY_SETTINGS`)
**States:**
- On return, enabled: centered check, title "Blocking is on", body "Your picked apps will now show your block screen.", Primary "Continue" (auto-continues after 1.5 s) → PERM-03.
- On return, not enabled: "It's not on yet. The switch is under Installed apps > 30-Day Reset." Primary "Try again" · Text "Do this later".
- Android 13+ restricted setting for sideloaded builds: note for QA only (Play installs are not affected).

### PERM-03 Notifications (Android 13+)
- Title: "A gentle nudge each evening?"
- Body: "One reminder to check in, a heads-up before apps lock again, and a note when friends cheer you on. Never your letter."
- Primary: "Allow notifications" (system prompt) · Text: "Not now"
**States:** denied → Settings > Reminders shows "Notifications are off for 30-Day Reset" with "Open settings".

---

## 3. Paywall and subscription

### PW-01 Paywall
**Purpose:** start the free trial; satisfy Play's subscription disclosure rules. Shown after PERM-03 in onboarding, and from Settings > Subscription.
- Top bar: close (TB: "Close") · Text: "Restore purchase" (nothing found: snackbar "No purchase found on this Google account.")
- Title: "Try it free for 7 days"
- Body: "Everything included: blocking, your sticker, friends and your day-30 letter."
- Two plan cards (radio group; the selected card has a 2 dp primary border **and** a filled check mark, so selection never relies on color alone). TalkBack: "Yearly, {price} per year, 7 days free, selected, 1 of 2".
  - "Yearly" + badge "Best value" / "7 days free, then once a year" / "{price}" / "per year" — preselected.
  - "Monthly" / "Billed monthly. No free trial." / "{price}" / "per month".
- Timeline (yearly selected):
  - "Today" – "Full access starts. No charge."
  - "Day 5" – "We remind you the trial is ending."
  - "Day 7" – "{price} is charged. Renews every year until you cancel."
- Note line (mail icon): "Your letters stay readable, even if you cancel."
- Legal (bodyMedium, `onSurfaceVariant`, never smaller): "Cancel anytime in Google Play: Profile > Payments & subscriptions > Subscriptions. Cancel before the trial ends to avoid the charge." Links: "Terms", "Privacy"
- Primary: "Start 7-day free trial" → Play Billing sheet
**States:**
- Monthly selected: timeline replaced by "{price} per month, billed today. Renews every month until you cancel."; legal ends "You keep access until the end of the paid month."; Primary "Subscribe for {price}/month".
- Loading prices: both plan cards show a skeleton for the price; timeline says "Your yearly price is charged…"; Primary disabled with spinner "Loading prices…". Never show a hard-coded price.
- Not eligible for trial (used before): title "Continue with 30-Day Reset", yearly subtitle "Billed today, then once a year", timeline replaced by "{price} per year, billed today. Renews every year until you cancel.", legal ends "You keep access until the end of the paid period.", Primary "Subscribe for {price}/year" (or "/month" if monthly is selected).
- Offline / billing unavailable: error banner "Can't reach Google Play right now. Check your connection and try again." (replaces the intro line); each price shows "–" / "unavailable"; Primary "Try again" (refresh icon).
- Payment pending also replaces the intro line with its banner.
- Purchase pending (e.g. cash payment): warn banner "Your payment is pending. We'll unlock everything as soon as Google Play confirms it."; Primary becomes Tonal "Back to the app".
- User cancelled the billing sheet: stay on screen, no message.
- Success: snackbar-free transition to Home with a one-time card: "Your free week has started. We'll remind you on day 5."
- Closed with X: Home in **letters-only mode** (see PW-03).

### PW-02 Trial ending (notification + in-app card)
- Notification (day 5, 19:00): "Your free trial ends in 2 days" / "After that it's {price} per year. Manage or cancel in Google Play anytime." (Yearly only; monthly has no trial.)
- Home card: same text, actions "Manage subscription" (Play deep link) · "Keep it".

### PW-03 Subscription ended / letters-only mode
- Home banner, subscription ended: "Your subscription has ended. Blocking is paused. Your letters and calendar are still here."  Action: "Resubscribe".
- Home banner, never subscribed: "Blocking is off. Start your free trial to turn it on." Action: "Start 7-day free trial" (opens PW-01).
- Letters tab and past calendar stay fully usable. Check-ins continue (they're local). Blocking and sticker unlock are paused. The Friends tab stays usable; friends see "Paused".
- Emergency unlock is hidden (ST-04 row, Today). A 24-hour wait already running is kept and shows again when access returns.
- Grace period (blocking still on): banner "There's a problem with your payment. Update it in Google Play to keep blocking on." Action: "Fix payment".
- Account hold (blocking off): banner "There's a problem with your payment, so blocking is off. Update it in Google Play to turn it back on." Action: "Fix payment".

---

## 4. Home

### HM-01 Today
**Purpose:** where am I, what's today's one action.
- Date (bodyMedium): "{weekday}, {date}"
- Day notice (bodySmall, under the date, only between midnight and the 4:00 a.m. day change, while the reset day is still yesterday on the phone's calendar): "Still {weekday} for your reset, until {time}." The time follows the device's 12/24-hour setting.
- Title (displaySmall): "Day {n} of 30" (TB: "Day 18 of 30")
- Chip: "{kept} days kept" (check, mustard). No run/streak chip: a missed day doesn't reset anything.
- Check-in card: "How did today go?" / "One tap. Honest is better than perfect." / small Primary "Check in"
- Calendar card: "Your 30 days" / "{start} to {end}" / grid / legend "Kept", "Missed", "Today"
- Status card: lock icon "{n} apps locked" / "Your sticker is in the {location}" (or "Tap your sticker to unlock") + up to 3 friend avatars (taps to Friends)
- Below the fold: letter card (envelope): "Your letter opens in {n} days" (TB: "Sealed letter, opens January 30")
- Bottom nav: Today, Friends, Letters, Settings
**States:**
- **Checked in (kept):** card becomes one row with check: "Checked in. Sleep well." (after 18:00) / "Checked in. Nice." (before 18:00). Text action "Change".
- **Missed yesterday (first open of the day):** a calm card above check-in, moon icon: "Yesterday got away from you. That happens. Nothing resets: today is day {n}, and it counts just as much." Action: "Okay".
- **Day 1:** calendar shows one ring; chips replaced by "Day one. Welcome." Check-in copy: "Check in tonight to mark your first day."
- **Unlocked right now:** status card becomes open-lock icon (mustard) "Unlocked for {m} more minutes" / "Locks again at {time}" + Text "Lock now".
- **Emergency wait running:** status card: key icon "Emergency unlock in {h} h {m} min" / "Apps stay locked until then" → EM-02.
- **Blocking off:** banner (see Global).
- **Loading:** first frame from local DB, no spinner (data is local). Friend avatars load later; placeholder circles.
- **Error reading local data:** "Something went wrong loading your progress. Your data is safe." Primary "Try again".
- **After day 30:** title "30 days done", chips "{kept} days kept" + "of 30", calendar frozen; card "Read your letter again" / "Written {date}"; Tonal "Start another 30 days" (D30-04). Until a choice is made blocking stays on, so the status card and the blocking and subscription banners stay too.
- **Blocking kept, end wait running:** status card title "Blocking ends in {h} h {m} min"; after "Cancel", snackbar "Blocking stays on." In letters-only mode both keep the "Your reset …" texts.

### HM-02 Check-in sheet
- Title: "How did today go?" / subtitle "Day {n}, {weekday}, {date}"
- Options (64 dp cards): "Kept it" (check) / "Mostly" (half circle) / "Missed today" (moon)
- Optional field: label "Anything to remember? (only you see this)", placeholder "Optional", counter "0 / 140"
- Primary: "Check in"
- Responses (sheet closes, card updates):
  The sheet swaps to a confirmation (icon in a glowing circle, title, line, Primary "Done"; auto-closes after 1.5 s):
  - Kept it: "Day {n} kept" / "That's {kept} so far."
  - Mostly: "Counted as kept" / "Mostly is still a lot."
  - Missed today: "Thanks for being honest" / "A missed day is part of 30 days, not the end of them."
**States:** offline: fine (local). Friend sync queued.

### HM-03 Day detail sheet (tap a calendar cell)
- Day cell + "Day {n}" / "{weekday}, {date}"; status row with icon ("Kept" / "Checked in at {time}"); note row in Young Serif ("Your note").
- Today or yesterday: Outlined "Change check-in". Older: read-only. Text "Close".
- Future: "Day {n} is on {date}."

---

## 5. Block and unlock

### BL-01 Block screen
**Purpose:** interrupt autopilot with the user's own words. Full-screen activity launched over the blocked app; Back and Home both send the user to the launcher, never into the blocked app.
- Top row: blocked app's icon + "{app} is locked" + "Day {n} of 30"
- Label (tertiary): "You wrote on day 1"
- Quote: "“{line}”"
- Strip + "{kept} days kept so far."
- Sticker card: "Walk to your sticker" / "Tap it with the back of your phone. It's in the {location}." (without location: "Tap it with the back of your phone.")
- Tonal: "Back to home screen"
- Text (key icon): "Emergency unlock"
**States:**
- NFC listening is active while the screen is visible (foreground dispatch). Tap success → BL-02.
- Wrong tag: haptic reject + status line under the card: "That isn't your paired sticker. Yours is in the {location}."
- NFC off: card body "NFC is off. Turn it on to use your sticker." Small Tonal "Turn on NFC".
- QR users: card title "Walk to your code", body "Scan it with this phone. It's in the {location}." Small Tonal "Scan code" → BL-03.
- Repeated opens (3rd within 10 minutes): small card above the quote (heart icon): "Back again? That's okay. The sticker's still where you left it."
- Emergency wait running: Text changes to "Emergency unlock in {h} h {m} min".
- Subscription ended: block screen is never shown (blocking paused).
- Blocking kept after day 30: no "Day {n} of 30". "{kept} days kept so far." stays.

### BL-02 Unlock success
 Centered, lamp glow.
- Ring timer, number "{mm:ss}", caption "minutes left"
- Title: "Unlocked for {duration}" (e.g. "15 minutes")
- Body: "Locks again at {time}. We'll give you a heads-up one minute before."
- Chip: "Sticker tapped. Nice walk."
- Primary: "Open {app}" (if they came from a block screen; otherwise "Done")
- Text: "Lock again now"
- Persistent notification while unlocked: "Unlocked until {time}" / action "Lock now".
**States:** 1 minute left notification: "One minute left. {app} locks at {time}." On relock while the app is in front: BL-01 appears with a mustard chip "Time's up. Locked again." above the quote.

### BL-03 QR scan unlock
- Top bar (close) "Scan your code"; camera viewfinder; body "Point the camera at the code you printed. It's in the {location}."; Tonal "Back to home screen".
- States: success → BL-02; wrong code → "That's a different code."; camera denied → see ON-06.

---

## 6. Emergency unlock

### EM-01 Intro (bottom sheet from BL-01, also Settings > Sticker)
- Title: "Emergency unlock"
- Body: "Need your apps without the sticker? You can, after a 24-hour wait. The wait gives a hard evening time to pass."
- Bullets: "When the wait is over, you get one unlock without your sticker: {duration}, like a sticker tap." / "You can cancel anytime." / "Lost your sticker? Pairing a new one in Settings is quicker."
- Primary: "Start the 24-hour wait" · Text: "Not now"

### EM-02 Waiting

- Title bar: "Emergency unlock"
- Key icon + "Ready in" / "{h} h {m} min"
- Body: "Tomorrow at {time} you can unlock once for {duration}, without your sticker. Then your apps lock again as usual."
- Body (muted): "Lost the sticker? You can pair a new one anytime in Settings, and skip the wait."
- Card: "While you wait" / "If it's just a hard evening, that's normal around day {n}. Your sticker is still in the {location}."
- Blocking kept after day 30, the card says "If it's just a hard evening, that's normal. Your sticker is still in the {location}." (without a location: "If it's just a hard evening, that's normal.")
- Tonal: "Cancel the request" → confirm toast "Request cancelled. Blocking continues as normal." · Text: "Keep waiting"

### EM-03 Ready
- Notification: "Your emergency unlock is ready" / "Open the app to unlock once for {duration}." Action "Open".
- Screen: key icon, title "Your emergency unlock is ready", body "Unlock once for {duration}, without your sticker. After that, your apps lock again as usual.", note "It stays ready until you use it."
- Primary: "Unlock for {duration}" → BL-02 countdown with title "Emergency unlock: {duration}" and chip "Used your emergency unlock"; Primary there is "Done".
- Text: "Save it for later" (the ready unlock waits; using it later needs no new wait).
- The window starts only when the user taps, so a wait that ends at night isn't wasted. One emergency unlock per wait; another one needs a new 24-hour wait.
- A missed day isn't caused by using it; the day counts if the user checks in "Kept it" or "Mostly".

---

## 7. Friends

Privacy rule shown wherever relevant: "Friends see your day and days kept. Never your letter or apps."

### FR-01 Empty
- Illustration: two paper calendars side by side.
- Tab title: "Friends"; illustration; heading "Better with a friend"
- Body: "Invite up to 4 people. You'll each see each other's day and days kept, never letters or apps."
- Primary: "Start a group" · Tonal: "Join with a code"

### FR-02 Start a group
- Top bar: "Start a group". Title: "Name your group" / "Friends see this name when they join."
- Field: "Group name" (placeholder "The Night Owls", 30 chars)
- Field: "Your name in this group" (placeholder "First name or nickname", 20 chars)
- Primary: "Create group"
**States:** offline: Primary disabled, inline "You're offline. Connect to create a group." Error: "Couldn't create the group. Try again in a moment."

### FR-03 Invite
- Title: "Invite your people" / "Send the link, or read out the code. Up to 4 people can join {group}."
- Code card: "Invite code" / "Expires {date}" (clock icon) / "K7M 2QX", small Outlined "Copy code" + small Tonal "Share link", Text "Get a new code" (refresh icon). Copy → snackbar "Invite code copied". New code → snackbar "New code ready. The old one no longer works."
- Primary: "Share invite link" (system share sheet). Share text: "I'm doing a 30-day reset from doomscrolling. Join my group: {link} (code {code})"
- Notes (icons): "Codes work for 7 days. Anyone in the group can get a new one; the old code then stops working." / "Friends see your day and days kept. Never your letter or apps."
- Text: "Done"

### FR-04 Join with a code
- Top bar "Join a group". Title: "Enter your invite code" / "Six characters, from the friend who invited you."
- Helper: "Letters and numbers. No 0, O, 1, I or L."
- Six-box input (uppercase, auto-advance, paste-aware). TB per box: "Character 1 of 6".
- Primary: "Join" (enabled at 6 chars)
**States:** checking → button shows progress "Checking…"; invalid: "That code doesn't match a group. Check the letters and try again."; expired: "This code has expired. Ask {name} for a new one." (if name known) / "Ask for a new code."; group full: "This group is full (5 people)."; already in 3 groups: "You're in 3 groups already. Leave one to join another."; offline: banner "You're offline. Connect to join a group." and Join disabled. Error boxes turn `error`; invalid shows Primary "Try again", expired/full/already show Tonal "Back to Friends".

### FR-05 Join preview (from link or code)
A non-member sees only the group name and the number of members. No member names, no avatars, no days.
- Label (tertiary), **link only**: "{inviter} invited you". Invite links carry the inviter's display name in that group, because the inviter chose to share it. Codes carry nothing, so the label is dropped.
- Title: "Join {group}?"
- Line (people icon): "{n} people, each on their own 30 days"
- Field: "Your name in this group", helper "First name or nickname. Only this group sees it."
- Privacy line (eye icon): "They'll see your day and days kept. Never your letter or apps. You'll see who's in the group after you join."
- Primary: "Join group" · Text: "Not now"
**States:** same errors as FR-04 (expired, full, already in 3 groups, offline) when the link is opened.

### FR-06 Group
Users can be in **up to 3 groups**. Each group is separate: its members see only that group, and your display name can differ per group.
- Tab title: "Friends"; overflow menu "Group settings" (rename, leave this group) acts on the selected group.
- **Group switcher** (only when in 2+ groups): a row of chips under the title, one per group; the selected chip is tonal with a check icon (never color alone). TalkBack: tab list "Your groups, 2 of 3".
- Group line: "{group}. {n} people, each on their own 30 days." / "{group}. 5 people, the group is full." / "{group}. Just you so far."
- "Start or join another group" entry (plus icon, "{n} of 3") under the member list while in fewer than 3 groups → FR-09. Hidden at 3.
- Invite card (hidden when 5 members): "Invite more people" / code / "Expires {date}" / "Copy code" + "Share link" / Text "Get a new code"
- Member rows (you first, then by name):
  - Checked in: "{name}" / "Day {d}, {k} days kept" / badge "Checked in"
  - Not yet: badge "Not yet"
  - Missed yesterday: moon + "Missed yesterday. A kind word helps." + small Outlined "Send encouragement"
  - Finished: badge "Day 30 done" (mustard check)
  - Paused (sub ended / blocking off): badge "Paused"
  - Reset ended (ST-11): badge "Reset ended" (pause icon), no day shown
- Footer: eye icon + privacy rule
**States:** loading: skeleton rows from cached data first; offline: cached data + banner "You're offline. Showing the last update from {time}."; error: "Couldn't load your group. Pull down to try again."; you're the only member: subtitle "Just you so far", invite card enlarged: "Waiting for friends to join" / "Share the code or link. It works for 7 days." + big code + "Copy code" / "Share link".

### FR-07 Send encouragement (bottom sheet)
- Title: "Send {name} a kind word"
- Preset options (radio cards): "Thinking of you." / "Tomorrow's a fresh page." / "Proud of you for still being here." / "Walk to that drawer. You've got this."
- Primary: "Send" → snackbar "Sent to {name}"
- Footnote: "One kind word per friend per day." After sending, the button reads "Sent today" (disabled).
- Under Send: "{name} will see it next time they open the app." Delivery is not instant: kind words are stored and shown when the friend's app next syncs (on open, or the next background sync). The "{name} sent you a kind word" notification fires at that sync.
- Received notification: "{name} sent you a kind word" / "“Tomorrow's a fresh page.”"

### FR-08 Leave group (dialog)
- "Leave {group}?" / "Your friends will no longer see your progress. You can rejoin with a new code." / Text "Cancel" · Text (error color) "Leave group"

---

### FR-09 Start or join another group (bottom sheet)
- Title: "Start or join another group" / "You're in {n} of 3 groups."
- Options: "Start a group" / "Name it and invite up to 4 people." → FR-02; "Join with a code" / "Six characters from a friend." → FR-04
- Footnote (eye icon): "Each group sees only your day and days kept, under the name you choose for that group."
- Text: "Cancel"

### Home avatars across groups
The Today status card shows up to 3 friend avatars from **all** your groups: friends who checked in today first, then most recently active; a person in two of your groups appears once. Tapping opens Friends on the group of the first avatar.

## 8. Letters tab

### LT-01 Letters
- Title: "Letters"
- Sealed state: coral envelope with mustard seal, "Your day-1 letter" / "Opens on {date}, in {n} days". Tap → sheet: "Sealed until day 30. It'll be worth the wait." (no early open in v1)
- Your line card: "The line you carry" / "“{line}”" / Text "Change line" (opens a free-text field only, max 120 chars; it does not show the sealed letter again)
- After day 30: subtitle "Always readable, with or without a subscription."; letter preview card ("January 1, day-1 letter" + first lines on ruled paper); row "Your reply" / "Written January 30"; Tonal "Write a new letter".
- Change line sheet: "Change the line you carry" / "Your letter stays sealed, so write the line fresh." Field "Your line" (Young Serif, counter "/ 120"), Primary "Save line".
- Always available, including letters-only mode.
- Letters from earlier resets sit under the heading "Earlier letters", shown only when there are any.
- Tap a readable letter (current or earlier) → the whole letter, as on D30-02, headed "Written {date}.", with a back button. Read-only: no recap, "See your 30 days" or "You kept …" line. A sealed letter's text is never shown.
- Tap a sealed earlier letter → sheet: "Sealed until {date}. It'll be worth the wait."
- If someone starts a new 30 days before an earlier letter's date, that letter opens quietly in Letters on its date, with no notification.

---

## 9. Day 30

### D30-01 Arrival
- Notification at 07:00 on day 30 (or the first unlock of the day): "Day 30. Your letter is ready." / "Open it when you have a quiet minute."
- Screen: sealed envelope under a brightening lamp. Label "Day 30" (tertiary), title "Your letter is here", line "Thirty days ago, you wrote to today." Primary "Open your letter". Text "Later" (letter remains in Letters).

### D30-02 Letter
- Envelope opens (ritual animation), letter sheet rises.
- Letter header: "Written {date}. From you, 30 days ago."
- Full letter, scrollable, LetterCard.
- After scroll end: body "You kept {kept} of 30 days. Thirty days ago you wrote this. Today you get to answer it."
- Primary: "See your 30 days" · Text: "Write back" (opens a new letter, same editor, saved to Letters, not sealed)

### D30-03 Recap

- Title bar: "Your recap"
- Segmented control "Story" / "Square" above the card; square adds "Square fits feeds and messages."
- Card (9:16 or 1:1 preview, always night colors): "30-Day Reset" / "{start} to {end}" / "{kept} / 30" "days kept" / 30-cell calendar (kept filled, missed outlined) / cut-paper hills. No time estimate in v1.
- Primary: "Share" (share sheet with PNG) · Outlined: "Save image" (MediaStore; snackbar "Saved to Photos")
- Footnote: "Your letter is never on the card."
**States:** none beyond story/square.

### D30-04 What next
- Title: "What's next?" / "You kept {kept} of 30 days. Whatever you choose, it was worth it."
- Option cards, title and supporting text: "Start another 30 days" / "New letter, same sticker and apps" · "Keep blocking, no counting" / "Blocking stays on, calendar off" · "Take a break" / "Blocking off, letters stay"
- Primary: "Continue"
- Letters-only mode: "Keep blocking, no counting" is not offered, because there is no blocking to keep.
- Reached from Today once the 30 days are over (day 31), not from the recap on day 30, so day 30 counts in full.
- "Start another 30 days": ON-07 to ON-09, then Today. The new reset starts when the letter is sealed, with the same sticker, apps and unlock length.
- "Keep blocking, no counting": Today without the calendar or check-ins; no daily reminder; friends see "Day 30 done". "End my reset" stays available, and its 24-hour wait is the only way to turn blocking off; choosing this cancels a wait already running. "Start another 30 days" goes straight to the new letter.
- "Take a break": the reset is completed; friends see "Day 30 done".
- With no choice made, blocking stays on. "Reset ended" goes straight to the new letter.

---

## 10. Settings

### ST-01 Settings
Sections and rows (each row 56–72 dp, title + supporting text):
- **Your reset**: "Unlock duration" / "{15 minutes}" · "Blocked apps" / "{4} apps" · "Sticker" / "Paired. In the {location}" · "Reminders" / "Every day at {21:00}" · "End my reset" / "Stops blocking for good, after a 24-hour wait" (during the wait: "Ends in {h} h {m} min")
  - Letters-only mode: "End my reset" / "Ends your 30 days, after a 24-hour wait"; with blocking kept after day 30: "After a 24-hour wait".
- **Appearance**: "Theme" / "Match system" (Match system, Day, Night)
- **Subscription**: "Plan" / "Yearly, renews {date}" or "Free trial, ends {date}" or "Not subscribed" (active, but Google Play doesn't say yearly or monthly: "Subscribed")
- **Privacy**: "Privacy policy" · "Accessibility permission" / "On, used only to notice which app is open"
- **Account and data**: "Export my letters" · "Delete my data"
- **About**: "Help and contact" · "Version {x}"

### ST-02 Unlock duration
- Title: "How long should a sticker tap unlock for?"
- Options: "5 minutes", "10 minutes", "15 minutes" (default), "30 minutes", "1 hour"
- Body small: "Shorter is usually kinder to your evening."
- Banner (nfc icon): "Making it longer needs a sticker tap, so it can't be raised on impulse."
- Change takes effect on the next unlock. Changing it while within the 30 days to a longer value requires a sticker tap ("Tap your sticker to confirm"), so it can't be raised on impulse.

### ST-03 Blocked apps
- Same list as ON-03, sections "Blocked" / "Not blocked". Banner: "Adding apps takes effect right away. Removing one needs a sticker tap."
- Unchecking opens a sheet: sticker prompt, "Tap your sticker to remove {app}", "Removing an app needs a short walk, so it isn't done on impulse. Your sticker is in the {location}.", status "Ready. Waiting for your sticker", Text "Emergency unlock" (hidden while blocking is off: letters-only mode, a break or an ended reset), Text "Cancel".

### ST-04 Sticker
- Card: sticker illustration, "Paired on {date}", location label (edit).
- Rows: "Pair a new sticker" (ON-05 flow; replaces the old one and cancels any emergency wait), "Use a QR code instead", "Emergency unlock" (EM-01; hidden while blocking is off, also in the sticker prompt sheet).

### ST-05 Reminders
- Switch: "Daily check-in reminder" / time picker "Remind me at {21:00}"
- Switch: "Heads-up before apps lock again"
- Switch: "Friends' encouragement"
- Switch: "Someone joins your group" (off by default)
- Left out of v1: a "No reminders between" / "22:30 and 08:00" row. The daily reminder can be set inside those hours and the day-30 notification comes at 07:00.
- Notifications-off state: card (bell) "Notifications are off for 30-Day Reset" / "Reminders can't reach you until you allow them." small Tonal "Open settings"; rows shown disabled.

### ST-06 Subscription
- Plan card: plan (Yearly or Monthly), price, renewal date, status. Switching plans happens in Google Play ("Manage in Google Play"). When Google Play doesn't say yearly or monthly: "Subscribed".
- Payment problem: the PW-03 grace period or account hold text, with "Fix payment".
- Rows: "Manage in Google Play" (deep link to the subscription), "Restore purchase" (nothing found: snackbar "No purchase found on this Google account.").
- Body: "Cancel anytime in Google Play: Profile > Payments & subscriptions > Subscriptions. Your letters stay readable after you cancel."

### ST-07 Account and data
- Cards: "On this phone" / "Your letter, check-ins, notes and app list." and "On our server" / "Your group name, display name, day and days kept, so friends can see them."
- Rows: "Export my letters" (PDF/text via share sheet), "Your groups" / "{names} ({n} of 3)" (opens Friends; leave a group from its Group settings), "Delete my data".

### ST-08 Delete my data (confirm screen)
- Title: "Delete everything?"
- Body: "This permanently deletes your letters, check-ins, sticker pairing and your group membership, on this phone and on our server. It can't be undone. Your Google Play subscription isn't cancelled automatically."
- Checkbox: "I've exported anything I want to keep" (optional, not required)
- Primary (error-filled, trash icon): "Delete everything" → screen "Deleting…" / "Removing your letters, check-ins and group membership. This takes a few seconds." with an error-colored progress bar → app resets to ON-01 with snackbar "Your data has been deleted."
- Secondary: "Manage subscription in Google Play"
**States:** offline: warn banner on the confirm screen "You're offline. We'll delete your phone data now and finish on our server when you're back online."; local data deletes immediately, server deletion queued. Error: "Couldn't reach our server. Your phone data is deleted; we'll retry the rest automatically."
Also provide a web form for deletion (Play requirement): link in privacy policy and Play listing.

### ST-09 Privacy policy
Screen "Privacy, in plain words" with four cards (phone, server, never collected, Accessibility service: "Used only to notice which app is open, so your block screen can appear.") and Tonal "Read the full privacy policy", which opens the hosted policy in a Custom Tab. Card text: "What stays on your phone: your letter, check-ins, app list. What we store: your group name, display name, day number, days kept. What we never collect: screen content, typing, browsing, which apps you use."

### ST-10 Appearance
- Option cards with thumbnails: "Match system" / "Night after dark, day otherwise" (default), "Day" / "Cream paper, pine ink", "Night" / "Pine ground, cream ink". Footnote: "The block screen and your letter follow the same choice."

---

### ST-11 End my reset
**Purpose:** let someone stop for good, honestly, with the same 24-hour friction as an emergency unlock.
- Top bar: "End my reset". Icon tile (pause, tertiary container).
- Title: "End your reset?"
- Body: "After a 24-hour wait, blocking stops for good and your 30 days end here. Stopping is allowed. It just isn't instant."
- Points: "Blocking stays on during the wait. You can cancel anytime." / "Your letters stay readable. Your sealed letter still opens on {letter date}." / "Your calendar keeps every day you kept." / "Your groups see “Reset ended” instead of your day."
- Letters-only mode: the body is "Blocking is already off. After a 24-hour wait, your 30 days end here." and the first point is "You can cancel anytime."
- Blocking kept after day 30: the body is "After a 24-hour wait, blocking stops for good. Stopping is allowed. It just isn't instant." In letters-only mode too: "Blocking is already off. After a 24-hour wait, it stays off for good."
- From the letter's date on, the letter point is only "Your letters stay readable."
- Note: "Your Google Play subscription isn't cancelled. Manage it in Google Play."
- Primary: "Start the 24-hour wait" · Text: "Keep going"

**Waiting state**
- "Your reset ends in" / "{h} h {m} min"
- Body: "Tomorrow at {time} blocking stops for good. Until then, everything works as usual." / "Your letters and calendar stay, always."
- Card: "Changed your mind?" / "That's fine. Cancel and carry on from day {n}, as if nothing happened."
- Tonal: "Cancel and keep going" (snackbar "Your reset continues.") · Text: "Keep waiting"
- Letters-only mode: the waiting body is "Tomorrow at {time} your reset ends. Blocking is already off."
- Blocking kept after day 30: label "Blocking ends in"; card body "That's fine. Cancel and keep blocking, as if nothing happened."; snackbar "Blocking stays on."
- Both at once: the label and snackbar are the normal "Your reset ends in" and "Your reset continues.", and the card body is "That's fine. Cancel, as if nothing happened."
- Today status card meanwhile: hourglass "Your reset ends in {h} h {m} min" / "Blocking stays on until then" / Text "Cancel".

**After the wait (HM-01 "reset ended")**
- Title "Reset ended", chip "{kept} days kept", neutral banner "You ended your reset on {date}. Blocking is off. Your letters and calendar are still here." Action "Start a new 30 days".
- Letter card: "Your letter opens on {date}" / "It stays sealed until then". The day-30 notification still comes on that date, unless a new 30 days has started by then: the letter then opens quietly in Letters.
- Friends see the badge "Reset ended" (pause icon). Check-in card is hidden.

## 11. Notifications (channel → copy)

| Channel | When | Title | Text | Action |
|---|---|---|---|---|
| Check-in reminder | Daily at chosen time, if not checked in | "How did today go?" | "One tap to check in." | "Check in" (opens HM-02) |
| Unlocked (ongoing) | While unlocked | "Unlocked until {time}" | Live countdown beside the title (no static text, so it never goes stale) | "Lock now" |
| Relock heads-up | 1 min before relock | "One minute left" | "Your apps lock at {time}." (one unlock covers every blocked app) | none |
| Missed day (morning after, max once) | 09:00, only if the user enabled reminders | "A new day" | "Yesterday got away from you. Nothing resets. Today is day {n}." | opens Home |
| Encouragement | When the app syncs and finds a new kind word (not instant) | "{name} sent you a kind word" | "“{message}”" | opens Friends |
| Friend joined | When someone joins | "{name} joined {group}" | "You're {n} now." | opens Friends |
| Emergency ready | After 24 h | "Your emergency unlock is ready" | "Open the app to unlock once for {duration}." | "Open" (EM-03) |
| Trial ending | Day 5 of trial | "Your free trial ends in 2 days" | "After that it's {price} per year. Cancel anytime in Google Play." | "Manage" |
| Day 30 | 07:00 day 30 | "Day 30. Your letter is ready." | "Open it when you have a quiet minute." | opens D30-01 |
| Blocking stopped | Service disabled | "Blocking is paused" | "The Accessibility permission was turned off." | "Turn back on" |

No notification ever contains letter text. Max one non-ongoing notification per hour from us, quiet hours 22:30–08:00 except relock heads-up.

---

## 12. App icon and splash

- Launcher label: "30-Day Reset" (fits under the icon at default size on 4- and 5-column grids).
- Icon and splash specs: `design-system.md` sections 12–13; files in `icons/`.
- The splash shows no text.

## 13. Play Store listing (draft)

- App name: "30-Day Reset: Stop Doomscrolling" (30 chars max; confirm)
- Short description (80 max): "Thirty evenings, back. Lock your scroll apps; unlock with a walk to a sticker."
- Screenshot captions: see `design-system.md` section 16.
- Data safety summary must match ST-09: letters, check-ins and app list stay on the device; group name, display name, day and days kept are stored on the server; no screen content is collected.

---

## 14. Open questions for the owner

Decided and removed from this list: paywall close (X → letters-only mode), missed days (days kept is the main number; nothing resets), the 4:00 a.m. day boundary, the Play-managed 7-day trial, age 18+, the emergency unlock outcome (one normal unlock window), up to 3 groups, the items moved to "Later", the inviter's name in invite links (allowed), the sealed letter after ending early (still opens on its original date), Accessibility service with a Usage-access fallback (ADR-0002), anonymous sign-in with a display name per group (ADR-0006), and the one-line split on ON-08.

Also decided: price (yearly $29.99 with the 7-day trial, monthly $7.99 with no trial; mockups show these USD list prices, the app always shows Play's localized price), the icon direction with dynamic color off, and an optional encrypted letter backup in the first update after launch (not designed yet).

Still open:
1. **Final app name.** "Thirty Evenings" is a candidate; the design keeps "30-Day Reset" everywhere until decided.
2. **Store listing name.** e.g. "30-Day Reset: Stop Doomscrolling"; needs a trademark check either way.

---

## Appendix: Later (not in v1)

Designed, then moved out of v1. Kept for a later release; none of it is in the v1 flows above. Mockups are in the "Later: not in v1" section at the end of `mockups.html`.

- **ON-04 Daily time** (was an optional question in step 1; step numbering is unchanged, still 1–4 of 4)
- **"Hours back" on the recap** (v1 recap shows days kept only)
- **Home-screen widgets** (Glance) and their SVGs in `widgets/`
- **Quick settings tile** "Lock now"

### ON-04 Daily time (later)
**Purpose:** baseline for the "time back" estimate on the recap.
- Title: "About how long do these apps take each day?"
- Choices (single select, large radio cards): "Under 1 hour", "1–2 hours", "2–3 hours", "3–4 hours", "More than 4 hours"
- Body small: "A rough guess is fine. It's only used for your day-30 recap and stays on this phone."
- Primary: "Continue" · Text: "Skip"
**States:** skipped → recap shows days kept only.
If brought back, it feeds a recap line "{hours} hours back, about" = (baseline midpoint − average unlocked time) × kept days, rounded down, shown only if ≥ 1.


### Home-screen widgets (later)

Specs in `design-system.md` appendix "Later"; SVGs in `widgets/`.

| Widget | State | Copy |
|---|---|---|
| Today (2 × 2) | normal | "Day" / "18" / "of 30" / chip "15 days kept" |
| | before setup | "Start your 30 days" / button "Set up" |
| Your 30 days (4 × 2) | not checked in | "Day 18 of 30" / "15 days kept" / button "Check in" / 30-cell calendar |
| | checked in | button becomes chip "Checked in"; "16 days kept" |
| | before setup | "Thirty evenings, back" / "Set up 30-Day Reset to see your calendar and check in from here." / "Set up" |
| Lock status (2 × 1) | locked | "Locked" / "Tap your sticker" |
| | unlocked | "Unlocked" / "{m} min left" |
| | before setup | "Not set up" / "Tap to start" |
| Picker | | Names "Today", "Your 30 days", "Lock status"; description "Your day, a check-in button and lock status. Never your letter." |

Subscription ended: widgets keep showing the day and calendar; Lock status shows "Paused" / "Blocking is off".

### Quick settings tile (later)

- Label "Lock now", brand glyph icon.
- Unlocked: active, subtitle "Unlocked, {m} min". Tap = lock immediately (same as "Lock now" in the notification).
- Locked: inactive, label "Locked", subtitle "Tap your sticker". Tap opens the app on Today.
- Not set up / blocking off: unavailable state, subtitle "Not set up".

