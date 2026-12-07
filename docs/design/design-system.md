# 30-Day Reset: Design System v1

Status: draft for owner review. Target: Android, Jetpack Compose, Material 3.
Companion files: `screens.md` (every screen, flow and string), `compose/*.kt` (theme code), `mockups.html` (visual reference).

---

## 1. Direction: "Lamplight paper"

The promo film shows cut paper at night, lit by one warm lamp. The product keeps that world but turns the volume down:

- **Night is the signature theme.** Pine ground, cream paper, coral sticker, mustard lamp. Most people will use the app in the evening, which is exactly when doomscrolling happens.
- **Day is the same paper in daylight.** Cream ground, pine ink, a deeper terracotta for actions so text stays readable.
- **One lamp.** A single soft mustard glow at the top of ritual screens (block, unlock, sticker pairing, day 30). Never on lists, settings or forms.
- **Paper is a whisper.** A barely visible grain on screen backgrounds (3–9 % opacity noise). Layered, shadowed paper shapes only appear in illustrations, never behind text.
- **The objects carry meaning.** Sticker (coral dot) = unlock. Calendar = progress. Envelope/letter = the why. Drawer = where the sticker lives. Phone = the thing we're making peace with. Each object always means the same thing.

### Principles

1. **Kind before clever.** Every state, especially a missed day, an error or a paywall, is written as if a friend is talking. No shame, no guilt, no "streak lost".
2. **Your words, not ours.** The most important text in the app (block screen, day 30) is written by the user. Our UI frames it and gets out of the way.
3. **One ritual per screen.** Each screen has one obvious thing to do. Secondary actions are text buttons.
4. **Honest friction.** Unlocking takes a short walk. Emergency unlock takes a day. We say this plainly and never hide the exit.
5. **Never color alone.** Every state has a shape, icon or word as well as a color.
6. **Calm motion.** Movement answers the user's action. The only "show" moment is the day-30 letter.

---

## 2. Voice and tone

**Voice:** warm, plain, a little understated. Second person ("you"), present tense, short sentences, sentence case everywhere. Contractions are fine. One exclamation mark per screen at most, and usually none.

**We say:** kept, missed, rest, walk to your sticker, lock again, check in, your letter.
**We never say:** fail, failed, broke, broken streak, lost, cheat, relapse, addict, willpower, "Oops", "Uh-oh", guilt-tripping comparisons ("Mia is doing better than you").

**Errors** say what happened and what to do next, in the app's voice, without apologizing theatrically: "That sticker isn't the one you paired. Try the coral one in the kitchen drawer."

### Example microcopy

| Moment | Copy |
|---|---|
| Block screen | Label: "You wrote on day 1" · Quote: "“I want my evenings back.”" · Prompt: "Walk to your sticker. Tap it with the back of your phone. It's in the kitchen drawer." · Primary: "Back to home screen" · Secondary: "Emergency unlock" |
| Block screen, repeated opens (3rd time in 10 min) | "Back again? That's okay. The sticker's still where you left it." |
| Unlock success | "Unlocked for 15 minutes" · "Locks again at 21:58. We'll give you a heads-up one minute before." |
| Relock warning (notification) | "One minute left. Short videos locks at 21:58." |
| Missed day (home banner, next morning) | "Yesterday got away from you. That happens. Nothing resets: today is day 18, and it counts just as much." |
| Missed day (check-in answer) | "Thanks for being honest. A missed day is part of 30 days, not the end of them." |
| Friend missed a day | "Missed yesterday. A kind word helps." · Button: "Send encouragement" |
| Encouragement presets | "Thinking of you." · "Tomorrow's a fresh page." · "Proud of you for still being here." · "Walk to that drawer. You've got this." |
| Emergency unlock, intro | "Need your apps without the sticker? You can, after a 24-hour wait. The wait gives a hard evening time to pass." · Primary: "Start the 24-hour wait" · Secondary: "Not now" |
| Emergency unlock, waiting | "Ready in 23 h 52 min" · "Tomorrow at 21:42 you can unlock once for 15 minutes, without your sticker. Then your apps lock again as usual." |
| Emergency unlock, ready | "Your emergency unlock is ready" · "Unlock once for 15 minutes, without your sticker." · Primary: "Unlock for 15 minutes" · Text: "Save it for later" |
| End my reset | "End your reset?" · "After a 24-hour wait, blocking stops for good and your 30 days end here. Stopping is allowed. It just isn't instant." · Primary: "Start the 24-hour wait" · Text: "Keep going" |
| Encouragement sent | "Jonas will see it next time they open the app." |
| Paywall | "Try it free for 7 days" · Yearly "7 days free, then once a year" ($29.99) and Monthly "Billed monthly. No free trial." ($7.99) · "$29.99 is charged. Renews every year until you cancel." · "Cancel anytime in Google Play: Profile > Payments & subscriptions > Subscriptions. Cancel before the trial ends to avoid the charge." · "Your letters stay readable, even if you cancel." (Trial is a Play-managed free trial; closing the paywall leads to letters-only mode.) |
| Day 30 | "Day 30" · "Your letter is here" · after reading: "You kept 28 of 30 days. Thirty days ago you wrote this. Today you get to answer it." |
| Check-in reminder | "How did today go? One tap to check in." |
| Empty friends | "Better with a friend" · "Invite up to 4 people. You'll each see each other's day and days kept, never letters or apps." (You can be in up to 3 groups.) |

---

## 3. Color

### 3.1 Brand palette (fixed, from the promo)

| Name | Hex | Role in the product |
|---|---|---|
| Pine | `#16302B` | Night ground (dark `background`/`surface`), day ink (light `onSurface`) |
| Coral | `#E9785A` | The sticker, kept days (night), illustrations, light `primaryContainer` |
| Cream | `#F3E9D6` | Night ink (dark `onSurface`), day paper (light `surfaceContainer`), letter paper |
| Mustard | `#E5B94E` | The lamp: today ring, unlock timer, "days kept" chip, highlights (dark `tertiary`) |

Derived tones: **Lamplit coral** `#F29274` (dark `primary`, a touch lighter than brand coral so coral text passes AA on every dark container) and **Terracotta** `#9C3F27` (light `primary`, brand coral deepened for readable text and buttons on cream).

Dynamic color (Material You) is **off by design** (confirmed by the owner): the palette is the brand and the calm.

### 3.2 Material 3 color roles

| Role | Light ("day") | Dark ("night") |
|---|---|---|
| primary | `#9C3F27` | `#F29274` |
| onPrimary | `#FFF8F2` | `#16302B` |
| primaryContainer | `#E9785A` | `#7A3523` |
| onPrimaryContainer | `#16302B` | `#FFDBCF` |
| inversePrimary | `#E9785A` | `#9C3F27` |
| secondary | `#45645C` | `#A9CBBF` |
| onSecondary | `#FFFFFF` | `#10302A` |
| secondaryContainer | `#CFE6DC` | `#2F4F48` |
| onSecondaryContainer | `#0F2E27` | `#CDE9DF` |
| tertiary | `#765600` | `#E5B94E` |
| onTertiary | `#FFFFFF` | `#16302B` |
| tertiaryContainer | `#E5B94E` | `#5A4400` |
| onTertiaryContainer | `#16302B` | `#FFE08F` |
| error | `#B3261E` | `#FFB4AB` |
| onError | `#FFFFFF` | `#690005` |
| errorContainer | `#F9DEDC` | `#93000A` |
| onErrorContainer | `#410E0B` | `#FFDAD6` |
| background | `#F8F1E4` | `#16302B` |
| onBackground | `#16302B` | `#F3E9D6` |
| surface | `#F8F1E4` | `#16302B` |
| onSurface | `#16302B` | `#F3E9D6` |
| surfaceVariant | `#E7DAC1` | `#25443D` |
| onSurfaceVariant | `#46564F` | `#C9C2B0` |
| surfaceTint | `#9C3F27` | `#F29274` |
| inverseSurface | `#16302B` | `#F3E9D6` |
| inverseOnSurface | `#F3E9D6` | `#16302B` |
| outline | `#6E7C75` | `#93A39B` |
| outlineVariant | `#D3C6AE` | `#3B5852` |
| scrim | `#000000` | `#000000` |
| surfaceBright | `#FFFBF5` | `#2C4C45` |
| surfaceDim | `#E2D5BC` | `#122824` |
| surfaceContainerLowest | `#FFFBF5` | `#0F241F` |
| surfaceContainerLow | `#F5EDDE` | `#19342F` |
| surfaceContainer | `#F3E9D6` | `#1C3832` |
| surfaceContainerHigh | `#EDE2CC` | `#203E38` |
| surfaceContainerHighest | `#E7DAC1` | `#25443D` |

Why secondary is sage, not mustard: Material uses `secondaryContainer` for selected nav items, chips and tonal buttons, which appear on almost every screen. A pine-sage keeps those calm. Mustard is saved for the lamp moments (`tertiary`), so it stays special.

### 3.3 Extended (app-specific) colors

Provided via `LocalResetColors` in `compose/Color.kt`.

| Token | Light | Dark | Use |
|---|---|---|---|
| paperCard | `#FFFBF5` | `#1C3832` | Default card fill (a lighter sheet on the cream desk by day; a lifted sheet by night) |
| sticker | `#E9785A` | `#E9785A` | The NFC sticker illustration, always brand coral |
| dayKept / onDayKept | `#9C3F27` / `#FFF8F2` | `#E9785A` / `#16302B` | Calendar kept square + check |
| dayMissedOutline | `#6E7C75` | `#93A39B` | Missed square border (3:1) |
| dayMissedHatch | `#EDE2CC` | `#203E38` | Diagonal hatch inside missed square |
| dayTodayRing | `#765600` | `#E5B94E` | Today ring |
| dayFutureOutline | `#D3C6AE` | `#3B5852` | Upcoming squares (decorative; number carries info) |
| lampGlow | `#E5B94E` @ 22 % | `#E5B94E` @ 17 % | Radial glow, ritual screens only |
| letterPaper / onLetterPaper | `#FFFBF5` / `#16302B` | `#F3E9D6` / `#16302B` | The letter sheet: always cream paper with pine ink, in both themes |
| letterRule | `#16302B` @ 11 % | same | Ruled lines under letter text |
| sheetContainer | `#FFFBF5` | `#19342F` | Modal bottom sheets |
| dialogContainer | `#FFFBF5` | `#203E38` | Dialogs |
| scrim | `#16302B` @ 38 % | `#050F0D` @ 62 % | Behind sheets and dialogs |
| warnContainer / onWarnContainer | `#FBEBC0` / `#3D2D00` (11.28:1) | `#5A4400` / `#FFE08F` (7.21:1) | Calm warning banners: blocking off, battery restriction, payment pending |
| skeleton | `#EDE2CC` | `#24433C` | Loading placeholders |

### 3.4 Computed contrast (WCAG 2.1)

Computed with the WCAG 2.1 relative-luminance formula; rerun `python3 tools/contrast.py` after any token change. AA requires 4.5:1 for body text, 3:1 for large text (≥ 24 sp regular or ≥ 18.67 sp bold) and for UI component boundaries/graphics.

| Pair | Use | Light | Ratio | Dark | Ratio |
|---|---|---|---|---|---|
| `onSurface` on `surface` | Body text | #16302B / #F8F1E4 | 12.53:1 | #F3E9D6 / #16302B | 11.69:1 |
| `onSurfaceVariant` on `surface` | Secondary text | #46564F / #F8F1E4 | 6.91:1 | #C9C2B0 / #16302B | 7.93:1 |
| `onSurface` on `surfaceContainerHighest` | Text on highest container | #16302B / #E7DAC1 | 10.19:1 | #F3E9D6 / #25443D | 8.84:1 |
| `onSurfaceVariant` on `surfaceContainerHighest` | Secondary text on highest | #46564F / #E7DAC1 | 5.62:1 | #C9C2B0 / #25443D | 5.99:1 |
| `primary` on `surface` | Links, text buttons | #9C3F27 / #F8F1E4 | 5.93:1 | #F29274 / #16302B | 6.13:1 |
| `primary` on `surfaceContainerHigh` | Text buttons in cards | #9C3F27 / #EDE2CC | 5.18:1 | #F29274 / #203E38 | 5.06:1 |
| `primary` on `surfaceContainerHighest` | Primary on highest | #9C3F27 / #E7DAC1 | 4.82:1 | #F29274 / #25443D | 4.63:1 |
| `onPrimary` on `primary` | Filled button label | #FFF8F2 / #9C3F27 | 6.33:1 | #16302B / #F29274 | 6.13:1 |
| `onPrimaryContainer` on `primaryContainer` | Tonal/FAB content | #16302B / #E9785A | 4.89:1 | #FFDBCF / #7A3523 | 6.90:1 |
| `secondary` on `surface` | Secondary accents | #45645C / #F8F1E4 | 5.79:1 | #A9CBBF / #16302B | 8.03:1 |
| `onSecondaryContainer` on `secondaryContainer` | Chips, selected nav, tonal buttons | #0F2E27 / #CFE6DC | 11.11:1 | #CDE9DF / #2F4F48 | 6.99:1 |
| `tertiary` on `surface` | Lamp accent text | #765600 / #F8F1E4 | 6.03:1 | #E5B94E / #16302B | 7.63:1 |
| `onTertiaryContainer` on `tertiaryContainer` | "Days kept" chip | #16302B / #E5B94E | 7.63:1 | #FFE08F / #5A4400 | 7.21:1 |
| `error` on `surface` | Error text | #B3261E / #F8F1E4 | 5.82:1 | #FFB4AB / #16302B | 8.29:1 |
| `onErrorContainer` on `errorContainer` | Error banner | #410E0B / #F9DEDC | 12.77:1 | #FFDAD6 / #93000A | 7.24:1 |
| `inverseOnSurface` on `inverseSurface` | Snackbar | #F3E9D6 / #16302B | 11.69:1 | #16302B / #F3E9D6 | 11.69:1 |
| `inversePrimary` on `inverseSurface` | Snackbar action | #E9785A / #16302B | 4.89:1 | #9C3F27 / #F3E9D6 | 5.53:1 |
| `outline` on `surface` | Field/checkbox borders (3:1) | #6E7C75 / #F8F1E4 | 3.89:1 | #93A39B / #16302B | 5.33:1 |
| `outline` on `surfaceContainerHighest` | Borders on highest (3:1) | #6E7C75 / #E7DAC1 | 3.16:1 | #93A39B / #25443D | 4.03:1 |

Extended pairs: dark kept square `#E9785A` vs card `#1C3832` = 4.39:1 (graphic, 3:1 needed); check mark `#16302B` on `#E9785A` = 4.89:1; light kept `#9C3F27` vs `#F3E9D6` = 5.53:1, check `#FFF8F2` on it = 6.33:1; today ring light `#765600` on `#F8F1E4` = 6.03:1, dark `#E5B94E` on `#16302B` = 7.63:1; letter text `#16302B` on `#F3E9D6` = 11.69:1.

**Rules that keep these numbers true**

- Text never uses `outline` or `outlineVariant`. `outlineVariant` (1.5–1.8:1) is for decorative dividers only.
- Brand coral `#E9785A` is never text on cream (2.39:1). In light theme coral is a fill with pine content.
- Dark `primary` text is not placed on `secondaryContainer` (3.92:1); use `onSecondaryContainer`.
- Text over the lamp glow uses `onSurface` (the glow lifts the background by < 3 % luminance; checked at its brightest point).
- Placeholder/hint text in fields uses `onSurfaceVariant`, not a reduced alpha.

### 3.5 Never color alone

| State | Color | Plus |
|---|---|---|
| Kept day | Coral/terracotta fill | Check mark icon; TalkBack "Day 5, kept" |
| Missed day | No fill, outline + diagonal hatch | Crescent moon icon; legend word "Missed"; TalkBack "Day 7, missed" |
| Today | Mustard ring + soft glow | Bold larger number; TalkBack "Day 18, today, not checked in yet" |
| Upcoming | Faint outline | Plain number; TalkBack "Day 24, upcoming" |
| Friend checked in | Sage chip | Check icon + "Checked in" |
| Friend not yet | Outline chip | Clock icon + "Not yet" |
| Friend missed | No chip color | Moon icon + "Missed yesterday" sentence |
| Locked / unlocked | n/a | Lock / open-lock icon + word |
| Error | Error color | Icon + sentence that names the problem |

---

## 4. Typography

**Young Serif** (one weight, 400): the display voice. Headlines, the day counter, quotes from the letter, letter body. Warm, slightly old-fashioned, like a printed card.
**Manrope** (400–800): everything you read to use the app. Titles, body, labels, buttons, numbers in UI.

Rules: never set Young Serif below 18 sp; never set long UI paragraphs in Young Serif (letters are the exception: they are the user's own words and get generous 32 sp line height). Manrope body uses weight 500 rather than 400 because Manrope's 400 is light on low-density screens and on dark backgrounds. Tabular figures (`tnum`) for timers, invite codes and counts.

| M3 style | Font | Weight | Size / line height (sp) | Tracking | Used for |
|---|---|---|---|---|---|
| displayLarge | Young Serif | 400 | 57 / 64 | -0.25 | Recap numbers |
| displayMedium | Young Serif | 400 | 45 / 52 | -0.2 | Unlock timer |
| displaySmall | Young Serif | 400 | 36 / 44 | -0.1 | "Day 18 of 30" |
| headlineLarge | Young Serif | 400 | 32 / 40 | 0 | Screen titles, block-screen quote base |
| headlineMedium | Young Serif | 400 | 28 / 36 | 0 | Onboarding titles |
| headlineSmall | Young Serif | 400 | 24 / 32 | 0 | Section titles, dialogs |
| titleLarge | Manrope | 700 | 20 / 28 | 0 | Top app bar, invite code |
| titleMedium | Manrope | 700 | 16 / 24 | 0.1 | Card titles, member names |
| titleSmall | Manrope | 700 | 14 / 20 | 0.1 | Small headers, row titles |
| bodyLarge | Manrope | 500 | 16 / 24 | 0.15 | Main body copy |
| bodyMedium | Manrope | 500 | 14 / 21 | 0.2 | Supporting copy |
| bodySmall | Manrope | 500 | 12 / 17 | 0.3 | Captions, fine print (not for legal copy, see paywall) |
| labelLarge | Manrope | 700 | 16 / 20 | 0.1 | Buttons (larger than M3's 14 for a calmer, tappable feel) |
| labelMedium | Manrope | 700 | 12 / 16 | 0.3 | Chips, badges, nav labels |
| labelSmall | Manrope | 700 | 11 / 16 | 0.4 | Calendar mini numbers |

Extra styles (`ResetTextStyles` in `Type.kt`): `quote` (Young Serif 32/42), `letterBody` (Young Serif 18/32), `calendarDay` (Manrope 800 14/16, tabular), `countdown` (Young Serif 44/52, tabular), `inviteCode` (Manrope 700 20/28, tracking 0.14 em, tabular).

**Dynamic font size**: all sizes are in `sp`. Layouts must hold at 200 % font scale (Android 14 nonlinear scaling):
- No fixed heights on anything containing text; use `heightIn(min = …)`.
- Calendar: cells stay square; at `fontScale ≥ 1.5` the small corner numbers hide and the TalkBack label carries the day number; at ≥ 1.8 the grid switches from 6 to 5 columns.
- Block-screen quote: if it would exceed 6 lines, step down to headlineMedium, then headlineSmall.
- Buttons wrap to two lines instead of truncating; button min height 56 dp grows with text.
- Never truncate the user's letter or quote with an ellipsis. Scroll instead.

---

## 5. Spacing and layout

4 dp base grid.

| Token | dp | Typical use |
|---|---|---|
| xxs | 4 | Icon-to-label inside chips |
| xs | 8 | Between related items, chip gaps, calendar gaps |
| sm | 12 | Between cards in a list |
| md | 16 | Card padding, list item padding |
| lg | 20 | Screen side margin (compact width) |
| xl | 24 | Block-screen margin, section gaps |
| xxl | 32 | Above a screen title on ritual screens |
| xxxl | 48 | Hero spacing (block-screen quote) |

- Screen margins: 20 dp compact, 24 dp on ritual screens, content max width 560 dp on tablets/foldables (centered).
- Touch targets ≥ 48 × 48 dp, always. Icon buttons are 48 dp even when the icon is 24.
- Primary action sits at the bottom of the screen within thumb reach, above the gesture inset. Use `WindowInsets.safeDrawing`; the app is edge-to-edge.
- Alignment: left-aligned text everywhere except the unlock-success and day-30 screens, which are centered "moments".

---

## 6. Shape

Soft, cut-paper corners. Larger things get rounder; the letter is nearly square because real paper is.

| Token | Radius | Used for |
|---|---|---|
| extraSmall | 6 dp | Letter sheet, text-field corners, tooltips |
| small | 10 dp | Calendar cells, chips, badges |
| medium | 16 dp | Small cards, menus, snackbars |
| large | 20 dp | Cards (default `paperCard`), bottom sheets top corners use 28 |
| extraLarge | 28 dp | Bottom sheets, dialogs, the recap card |
| full | 50 % | Buttons (pill), sticker, avatars, nav indicator |

---

## 7. Elevation and depth

Depth reads like stacked paper under one lamp above the screen: shadows fall downward and are soft.

| Level | Light theme | Dark theme | Used for |
|---|---|---|---|
| 0 | Flat on `surface` | Flat on `surface` | Screen, lists |
| 1 (paper) | `paperCard` + shadow 1 dp, 10 % pine, plus a soft 10 dp drop at 35 % / -14 spread | `paperCard` (lighter tone) + 1 px top highlight cream @ 6 % | Cards |
| 2 (lifted) | Shadow elevation 3 dp | `surfaceContainerHigh` | Bottom sheets, sticky check-in |
| 3 (overlay) | Dialog: `surfaceContainerHigh`, scrim 32 % | Same, scrim 50 % | Dialogs |

In dark theme tone does the work (lighter = higher); shadows are nearly invisible on pine, so don't stack them. Never put a shadow under text. Filled buttons get a 2 dp inner bottom "paper edge" (`inset 0 -2dp 0 black @ 12 %`), the only skeuomorphic detail in controls.

---

## 8. Iconography

- **Material Symbols Rounded**, weight 400, grade 0, optical size 24, outlined; switch to filled (`FILL 1`) only for the selected bottom-nav item.
- Sizes: 24 dp standard, 18–20 dp inside chips/buttons, 16 dp in badges.
- Icons with meaning: check (`check`) kept/checked in, crescent moon (`bedtime`) missed/rest, clock (`schedule`) not yet, lock / lock_open, key (`key`) emergency unlock, `nfc` sticker, `qr_code_2` QR fallback, `mail` letter, `group` friends, `today` home, `tune` settings.
- **Placeholder app icons** in designs and marketing: rounded squares in muted slate, plum, olive and teal with a generic white glyph (play triangle, ring, camera, speech bubble). Never real logos or brand colors (no black/cyan, pink-orange gradient, pure red or orange-red). At runtime the app picker shows each installed app's own launcher icon and label from `PackageManager`; that's the user's own device data.
- **Brand glyph** (app icon monochrome layer, notification small icon; later also the quick settings tile and widget picker): a paper calendar outline with two binding rings, tilted -8°, and the round sticker on its lower-right corner. The outline stops short of the sticker so both shapes stay separate when tinted. The 24 dp version drops the calendar cells. Don't add arcs or waves around the sticker in the mark: at icon sizes they read as a Wi-Fi symbol. (Ripples are fine in the in-app sticker prompt, where the context is clear.)
- Every icon-only control has a `contentDescription`. Decorative icons next to a text label get `contentDescription = null`.
- Illustrations: flat cut-paper shapes in the four brand colors and pine tints, 1–2 soft drop shadows, no outlines, no gradients except the lamp glow. Mark them decorative for TalkBack unless they carry information.

---

## 9. Motion

Motion explains what changed. It is slow enough to feel calm and short enough not to block.

| Token | Duration | Easing | Used for |
|---|---|---|---|
| quick | 120 ms | standard `cubic(0.2, 0, 0, 1)` | Press states, chip toggles, checkbox |
| short | 200 ms | standard | Fades, icon swaps, nav indicator |
| medium | 320 ms | emphasized decelerate `cubic(0.05, 0.7, 0.1, 1)` | Cards appearing, bottom sheets in |
| exit | 200 ms | emphasized accelerate `cubic(0.3, 0, 0.8, 0.15)` | Sheets/dialogs out |
| long | 500 ms | emphasized `cubic(0.2, 0, 0, 1)` | Screen transitions (shared axis X for onboarding steps) |
| ritual | 900 ms | emphasized | Day-30 envelope, letter seal |

Signature motions:
- **Sticker ripple**: three mustard arcs pulse outward every 1.6 s while NFC is listening. On a successful read: the sticker gives one 1.0→1.08→1.0 "press" and a haptic `CONFIRM`.
- **Check-in**: today's square fills from the center (320 ms) and the check draws in (200 ms).
- **Seal the letter** (onboarding): the sheet folds into the envelope and the flap closes (900 ms).
- **Day 30**: lamp glow brightens (600 ms), flap lifts, letter rises (900 ms total). The only orchestrated sequence in the app.
- **Unlock timer**: the ring drains continuously, updated once per second.

**Reduced motion** ("Remove animations" in Android accessibility settings, i.e. `Settings.Global.ANIMATOR_DURATION_SCALE == 0`): `LocalReducedMotion` becomes `true`. Then: no ripples or pulses (show a static ring), no envelope choreography (crossfade 150 ms), screen transitions become a simple fade, the timer ring is static and only the number updates. Compose animations also respect the system scale automatically; our custom infinite animations must check `LocalReducedMotion` explicitly. Never convey information only through motion.

Haptics: `CONFIRM` on sticker success and check-in, `REJECT` on wrong sticker. No haptics on navigation.

---

## 10. Accessibility checklist

- AA contrast for all text (see 3.4); 3:1 for borders, focus indicators and meaningful graphics.
- Every interactive element ≥ 48 dp, labelled, and reachable with TalkBack in a logical order (title, content, primary action, secondary).
- Use `Modifier.semantics { heading() }` on screen titles; `liveRegion = Polite` for the NFC status line and the unlock countdown (announce every minute, not every second).
- Calendar: the grid is a single semantics node per cell with `contentDescription` like "Day 7, missed". Grid has a summary label: "Day 18 of 30. 15 days kept, 2 missed."
- The block screen must work without NFC hardware and without the sticker: QR fallback and emergency unlock are always reachable.
- Focus indicator (keyboard/switch access): 3 dp `tertiary` outline, 3 dp offset.
- No time limits on reading. Notifications never contain the letter text.
- Support RTL mirroring (directional icons only: back, chevrons).

---

## 11. Components

All components live in `ui/components/`. Sizes in dp.

### Buttons
| Type | Spec | Use |
|---|---|---|
| Primary (`Button`) | Pill, min height 56, horizontal padding 24, labelLarge, `primary`/`onPrimary`, 2 dp inner bottom edge | One per screen: "Check in", "Agree and continue", "Start 7-day free trial" |
| Tonal (`FilledTonalButton`) | Pill, 56, `secondaryContainer` | Calm defaults: "Back to home screen", "Cancel the request" |
| Outlined (`OutlinedButton`) | Pill, 56 (or 40 small), 1.5 dp `outline` | Equal-weight alternatives: "Save image", "Send encouragement" |
| Text (`TextButton`) | 48 high, `primary` | Secondary/escape actions: "Not now", "Emergency unlock", "Use a QR code instead" |
| Small | Height 40, padding 16, labelLarge at 14 sp | Inside cards ("Check in", "Share link") |

Labels say exactly what happens. No arrows or chevrons in button labels. Destructive actions (delete data) use `error` text button + confirm dialog.

### Card (`ResetCard`)
`paperCard` fill, radius 20, padding 16, level-1 depth. Optional leading icon (24, `primary` or `tertiary`), title (titleSmall/titleMedium), body (bodyMedium, `onSurfaceVariant`). Entire card is clickable when it navigates (ripple bounded to the shape).

### 30-day calendar (`ThirtyDayCalendar`)
- Grid of 30 program days, 6 columns × 5 rows (program days, not weekdays: start can be any day). Gap 8. Cells square, min 44, radius 10.
- States: kept (fill `dayKept`, check icon 20, corner number labelSmall top-left), missed (outline 1.5 `dayMissedOutline` + 45° hatch + moon icon), today (2.5 ring `dayTodayRing` + `lampGlow` fill, number 16 sp bold; becomes kept + ring once checked in), upcoming (1 dp `dayFutureOutline`, number centered in `onSurfaceVariant`).
- Header row: "Your 30 days" + date range. Legend underneath: icon swatches + "Kept", "Missed", "Today".
- Tapping a past day opens a small sheet: date, status, and (for today/yesterday only) "Change check-in". Older days are read-only.
- Compact variant (`ThirtyDayStrip`): 30 slim bars in a single row (block screen, recap card). Missed bars are short and outlined; kept bars filled.

### Streak display (`ProgressHeader`)
- Date (bodyMedium, `onSurfaceVariant`), "Day 18 of 30" (displaySmall), then one chip: "15 days kept" (tertiaryContainer + check).
- Days kept is the only progress number. There is no consecutive-run or streak counter in v1, so a missed day never resets anything.

### Check-in card (`CheckInCard`)
- Before: "How did today go?" + "One tap. Honest is better than perfect." + small primary "Check in".
- Opens a bottom sheet with three large choices (each 64 high, icon + label): "Kept it" (check icon), "Mostly" (half-filled circle, `contrast` icon), "Missed today" (moon icon). "Mostly" counts as kept (see open questions).
- After: "Checked in. Sleep well." with the check icon; card collapses to a single row.

### Member row (`MemberRow`)
Avatar (44, initial on a brand tint), name (titleMedium), "Day 18, 15 days kept" (bodySmall). Trailing status badge: "Checked in" (sage + check) or "Not yet" (outline + clock). Missed variant: no trailing badge; below the name a line with moon icon "Missed yesterday. A kind word helps." and a small outlined "Send encouragement" button. Min height 64; whole row is one TalkBack node: "Jonas, day 9, 7 days kept, missed yesterday. Double-tap to send encouragement."

### Sticker-tap prompt (`StickerPrompt`)
- Large (pairing / unlock sheet): coral sticker 120, three mustard ripple arcs, status line with live region ("Ready. Waiting for your sticker" / "Reading…" / "Paired" / error text).
- Compact (block screen): card with 52 sticker inside a 64 ring, title "Walk to your sticker", body includes the saved location ("It's in the kitchen drawer.").
- NFC disabled: replace ripple with a static sticker, text "NFC is turned off", button "Turn on NFC" (opens `Settings.ACTION_NFC_SETTINGS`).

### Letter card (`LetterCard`)
- Sheet in `letterPaper`, radius 6, padding 20–22, ruled lines `letterRule` every 32 sp aligned to the text baseline (draw lines per text line using `TextLayoutResult`, not a fixed background, so they track font scaling).
- Header: date line (bodySmall). Body: `letterBody`. Sealed state: an envelope (coral) with mustard seal and "Opens on January 30" (no letter text visible, not even blurred).
- Always readable state (Letters tab): list of envelopes; opened letters show first line as preview.

### Block screen layout (`BlockScreen`)
Full-screen activity, no nav bar, `lampGlow` at top, 24 dp margins.
1. Top row: blocked app's icon (40) + "[App] is locked" (titleSmall) + "Day 18 of 30" (bodySmall).
2. 56 dp gap, then "You wrote on day 1" (titleSmall, `tertiary`) and the quote (`quote` style, curly quotes).
3. 40 dp gap, `ThirtyDayStrip` + "15 days kept so far."
4. Flexible space.
5. Compact `StickerPrompt` card.
6. Tonal "Back to home screen" (sends the user HOME).
7. Text button "Emergency unlock" (key icon). On no-NFC devices the prompt card is replaced with "Scan your code" + camera button.

### Other components
- **Status chip / badge**: radius 8–10, labelMedium, always icon + word.
- **Invite code display**: 6 characters shown as two groups of three ("K7M 2QX"), `inviteCode` style; TalkBack reads characters individually. Copy icon button + "Share link" small tonal button.
- **Code input**: six 48 × 56 boxes, auto-advance, uppercase, paste-aware, alphabet excludes 0/O/1/I/L to avoid confusion.
- **Bottom navigation**: 4 items (Today, Friends, Letters, Settings), M3 `NavigationBar`, `surfaceContainerLow`, indicator `secondaryContainer`.
- **Timeline (paywall)**: 24 dp circular icons connected by a 2 dp `outlineVariant` line.
- **Snackbar**: `inverseSurface`, used for confirmations ("Invite code copied").
- **Banner** (offline, permission lost): full-width card with icon, one sentence, one action ("Turn it back on").

### Components added in the complete design

| Component | Spec | Used in |
|---|---|---|
| Bottom sheet | `sheetContainer`, top radius 28, drag handle 32 × 4 (`outline` @ 60 %), padding 24, scrim token. One primary action, one text action. | PERM-01b, HM-02, HM-03, EM-01, FR-07, LT-01 change line, ST-03 removal |
| Dialog | `dialogContainer`, radius 28, padding 24, title headlineSmall, actions as right-aligned text buttons; destructive action in `error`. | FR-08 |
| Snackbar | `inverseSurface`, radius 12, min height 52, action in `inversePrimary`. Confirmations only ("Invite code copied"). | FR-03 |
| Banner | Full-width, radius 16, icon 24 + one sentence + one underlined action. Tones: neutral (`surfaceContainerHigh`), warn (`warnContainer`), error (`errorContainer`). Priority when several apply: payment problem > blocking off > battery restriction > subscription ended > offline. One at a time. | Global banners, paywall, FR-04, ST-08 |
| Outlined text field | Radius 12, 1.5 dp `outline`, 2 dp `primary` when focused, floating label labelMedium, helper/counter bodySmall. Letter-related fields use Young Serif for the value. | FR-02, FR-05, ON-05b, LT-01 |
| Option card (radio) | `paperCard`, radius 16, min height 60, radio left, 2 dp `primary` inset border when selected. The whole card is the target. | ON-04, ON-08, HM-02, FR-07, ST-02, ST-10, D30-04 |
| App row (checkbox) | 60 high: app icon 40 + label + checkbox 24 right. Whole row toggles. | ON-03, ST-03 |
| Settings row | 56–72 high: icon 24 (`onSurfaceVariant`), title bodyLarge 600, supporting bodySmall, trailing chevron / switch / value. Destructive rows tint icon and title `error`. Section headers titleSmall in `primary`. | ST-* |
| Switch | M3 switch: 52 × 32, checked `primary` track, `onPrimary` thumb. | ST-05 |
| Segmented button | Height 40, 1.5 dp `outline`, selected segment `secondaryContainer` with check icon. | D30-03 |
| Step indicator | "Step n of 4" labelMedium + four 22 × 6 bars (`primary` done, `outlineVariant` to do). Onboarding only. | ON-03 to PERM-01 |
| Numbered step list | 28 dp circle number on `secondaryContainer` + text. Only for real sequences. | ON-02, PERM-02 |
| Countdown ring | 220 dp, 12 dp track `surfaceContainerHighest`, progress `tertiary`, center `paperCard` disc, number in `countdown` style. Static with reduced motion. | BL-02 |
| Camera viewfinder | Full-bleed, cream frame corners (5 dp, round caps), mustard when a code is found, red-tinted on a wrong code, flash toggle top-right. | ON-06, BL-03 |
| Skeleton | `skeleton` blocks with radius 8; no shimmer with reduced motion. | PW-01 loading |
| Progress (linear) | 4 dp, `surfaceContainerHighest` track; `error` color only for deletion. | ST-08 |
| Group switcher | Chip row (filter chips, height 36) under the Friends title, one chip per group, shown only in 2+ groups; selected = `secondaryContainer` + check icon. Max 3 groups, so it always fits at 390 dp; on narrow screens it scrolls horizontally. Below the member list: text row "Start or join another group" + "{n} of 3" while under 3. | FR-06, FR-09 |
| Invite card | Code (tabular, tracking .16 em) + "Expires {date}" with clock icon + Copy / Share link + text action "Get a new code". | FR-03, FR-06 |
| Wait status (24 h) | Icon tile 56 (tertiary container) + "Ready in" / "Your reset ends in" + countdown in displaySmall, one honest sentence, a kind "while you wait" card, Tonal cancel + Text keep waiting. Shared by EM-02 and ST-11. | EM-02, ST-11 |
| Placeholder app icon | 40 dp rounded square (radius 12) in muted slate, plum, olive, teal, sand, blue, violet or green with a white generic glyph. Mockups and marketing only. | Everywhere apps appear |

---

## 12. App icon and brand mark

- **Concept:** the coral sticker on a cream paper calendar, under one lamp, on pine paper hills. It combines the two objects that define the app (the sticker you walk to, the 30 days on paper) and stays readable as a cream card + coral dot at 24 dp.
- **Adaptive icon** (`icons/`): 108 × 108 dp layers.
  - `ic_launcher_background.svg`: `#16302B` fill, a mustard radial glow (34 % at the center, top third), two hills in `#1C3832` and `#24433C`.
  - `ic_launcher_foreground.svg`: calendar card 34 × 40 dp, radius 6, `#F3E9D6`, rotated -8° around (53, 50); two pine binding rings; a 4 × 3 grid with seven coral kept cells; soft shadow; sticker circle r 13.5 at (66, 66) in `#E9785A` with a pine ring at 32 %. Everything sits inside the 66 dp safe circle.
  - `ic_launcher_monochrome.svg`: the brand glyph (outline + rings + three cells + sticker), single color; Android tints it for themed icons.
- **Play Store icon:** `playstore_icon_512.svg`, the composite cropped to the visible 72 dp area and exported at 512 × 512 px, full-bleed (Play applies the mask). Export to 32-bit PNG.
- **Notification small icon:** `ic_notification.svg`, the 24 dp brand glyph without cells, white on transparent. Accent via `setColor`: `#9C3F27` day, `#F29274` night.
- **Implementation:** convert the SVGs to VectorDrawables (Android Studio > Vector Asset), reference them from `mipmap-anydpi-v26/ic_launcher.xml` with `<background>`, `<foreground>`, `<monochrome>`.

## 13. Splash screen (Android 12+ SplashScreen API)

| Attribute | Night | Day |
|---|---|---|
| windowSplashScreenBackground | `#16302B` | `#F3E9D6` |
| windowSplashScreenAnimatedIcon | foreground layer (`splash_icon`) | foreground layer |
| windowSplashScreenIconBackgroundColor | none | `#16302B` (160 dp circle) |
| windowSplashScreenBrandingImage | none | none |
| postSplashScreenTheme | app theme | app theme |

Keep the splash on screen only until the first frame of local data is ready (no network wait). Exit animation: icon scales 1.0 → 1.06 and fades out over 240 ms with emphasized-accelerate easing; with reduced motion, remove it immediately. Pre-Android 12, use the same background color and a centered static icon via the `core-splashscreen` compat library.

## 14. Notifications

| Channel id | Name (user-visible) | Importance | Style |
|---|---|---|---|
| `checkin` | Check-in reminders | Default | Standard, action "Check in" |
| `unlock_ongoing` | Unlock timer | Low, ongoing, silent | Chronometer countdown + determinate progress bar, action "Lock now" |
| `relock` | Lock-again heads-up | High (heads-up), once per unlock | Standard |
| `friends` | Friends | Default | Standard; encouragement text in curly quotes. Posted when the app syncs and finds new kind words (not real-time push). |
| `emergency` | Emergency unlock | High | "Your emergency unlock is ready" / "Open the app to unlock once for {duration}." Action "Open" |
| `subscription` | Subscription | Default | Action "Manage" (Play deep link) |
| `day30` | Day 30 | High | Standard |
| `system` | Blocking status | High | Action "Turn back on" |

Rules: small icon = brand glyph, accent `primary`; app name provided by the system; never put letter text in a notification; one non-ongoing notification per hour at most; quiet hours 22:30–08:00 except the relock heads-up. Exact titles and texts: `screens.md` section 11.


## 15. Play Store assets

- **Feature graphic** 1024 × 500 (`store/feature-graphic-1024x500.svg`): pine night scene with the lamp, paper hills, the drawer with the coral sticker and the phone showing "“I want my evenings back.”"; wordmark "30-Day Reset" in Young Serif, "Thirty evenings, back." No price, ranking or award claims; key content kept 80 px from edges.
- **Screenshots** 1080 × 1920, caption in Young Serif above a real screen, alternating night and day backgrounds:
  1. "Your own words, when you reach for the scroll" (block screen, night)
  2. "Unlock with a short walk to your sticker" (pairing, night)
  3. "Thirty days, on paper" (Today, day)
  4. "Better with a friend, and always kind" (Friends, day)
  5. "On day 30, your letter opens" (letter, night)
- Icon: section 12.

---

## Later (not in v1)

Designed, then moved out of v1 by the owner. Not part of the v1 build. Mockups are at the end of `mockups.html`.

- **Daily time question (ON-04)** and the **"hours back" recap line**: removed. The v1 recap card shows "{kept} / 30 days kept" and the calendar only.
- **Home-screen widgets** (spec below; SVGs in `widgets/`; `WidgetPalette` in `Color.kt` is unused in v1).
- **Quick settings tile** (spec below).

### Home-screen widgets (Jetpack Glance), later

Widgets follow the **system** dark setting (not the in-app theme override) using `ColorProvider(day, night)` with `WidgetPalette` in `Color.kt`. Corner radius: `system_app_widget_background_radius` (fallback 24 dp). Padding 18–20 dp. Fonts: Glance text only offers system font families (`FontFamily.Serif`, `FontFamily.SansSerif`, or a named system font), not bundled font files. Use system serif for the big day number and system sans elsewhere; the mockups and SVGs show Young Serif/Manrope as the intent. If the serif matters, render just the day number as a small bitmap with the bundled font (see open questions). Layouts must hold with system fonts and large font scale.

| Widget | Default size (cells / dp) | Content | Tap target |
|---|---|---|---|
| Today (small) | 2 × 2, ~170 × 176 | "Day", big day number (Young Serif 60), "of 30", chip "15 days kept" with check; sticker dot top-right | Opens Today |
| Your 30 days (medium) | 4 × 2, ~358 × 176 | "Day 18 of 30", "15 days kept", "Check in" button (becomes "Checked in" chip), 30-cell mini calendar in 2 rows of 15 with kept / missed (outlined + moon) / today ring / upcoming | Button opens the check-in sheet; elsewhere opens Today |
| Lock status | 2 × 1, ~170 × 80 | Locked: lock icon on sage circle, "Locked", "Tap your sticker". Unlocked: open lock in mustard, "Unlocked", "12 min left" | Opens the app (never unlocks) |
| Empty states | same sizes | Small: sticker + "Start your 30 days" + "Set up". Medium: "Thirty evenings, back" + one sentence + "Set up". Lock: "Not set up" / "Tap to start" | Opens onboarding |

- Picker: `previewLayout` renders the real widget with sample data; description: "Your day, a check-in button and lock status. Never your letter." Names: "Today", "Your 30 days", "Lock status".
- Updates: on check-in, on day change (4:00 a.m.), on lock/unlock, and every 15 min while unlocked (minutes left). No per-second updates.
- Accessibility: each widget has a single content description, e.g. "Day 18 of 30, 15 days kept, not checked in today."
- SVG references: `widgets/widget_{small|medium|lock}_{state}_{night|day}.svg`.


### Quick settings tile, later

**Quick settings tile** (`TileService`, label "Lock now", icon = brand glyph): active state while unlocked, subtitle "Unlocked, 14 min"; tapping locks immediately and shows a toast-free state change. Inactive when locked, subtitle "Tap your sticker". The tile never unlocks anything.
