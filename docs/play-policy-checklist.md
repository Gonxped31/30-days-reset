# Google Play policy checklist

Walk through this before every upload (the "Compliance pass" section at the end says how to gather evidence). "Owner" = Play Console / human task. Policies change. Re-check the linked Play Help pages before the first submission and note the date checked here.

_Last checked against Play Help: not yet (owner)._

## 1. Accessibility API (default engine)
- [ ] `isAccessibilityTool="false"` and the minimum config (foreground package only). `scripts/check-privacy.sh` guards this.
- [ ] **Prominent in-app disclosure** before sending the user to settings. It must:
  - be shown during normal use, not only in the privacy policy or settings
  - say what's accessed (which app is open on screen), how it's used (to show your block screen), and that it isn't collected or shared (nothing leaves the phone)
  - need an **explicit affirmative tap** ("Allow"). Dismissing or navigating away is not consent
  - let the user decline and keep using the app
- [ ] Disclosure text, service `android:description`, store listing and privacy policy agree.
- [ ] Store listing describes the Accessibility use (owner).
- [ ] Permissions Declaration form in Play Console (owner). Required before closed testing review.
- [ ] Demo video (YouTube unlisted or Drive link, owner): onboarding disclosure → tap Allow → system Accessibility toggle → open a blocked app → block screen → sticker unlock → relock.
- [ ] No use of the API to change settings, prevent uninstall, or bypass the user's control.

Draft disclosure (owner to approve):
> **Let 30-Day Reset spot blocked apps**
> To block the apps you picked, 30-Day Reset uses Android's Accessibility service to notice which app is opened. That's all it looks at: it doesn't read your screen, messages, or anything you type, and this information never leaves your phone.
> [Allow] [Not now]

## 2. Fallback engine (only if `reset.blocking=usagestats` ships)
- [ ] Disclosure + consent for **Usage access** (`PACKAGE_USAGE_STATS`) and **Display over other apps** (`SYSTEM_ALERT_WINDOW`).
- [ ] Foreground service type `specialUse` with subtype property. **FGS declaration + video** in Play Console (owner).
- [ ] Persistent notification is low-key and encouraging.

## 3. Permissions inventory (every permission in the merged manifest needs a row)
| Permission | Module | Why | Runtime/consent |
|---|---|---|---|
| `INTERNET` | app | Firebase (groups) | — |
| `POST_NOTIFICATIONS` | app | Check-in reminders, emergency-unlock-ready | Runtime, asked in context |
| `NFC` | unlock | Read sticker UID in reader mode | Normal |
| `BIND_ACCESSIBILITY_SERVICE` (service permission) | blocking:accessibility | Foreground app detection | Disclosure + system toggle |
| `PACKAGE_USAGE_STATS` | blocking:usagestats (fallback only) | Foreground app detection | Disclosure + system settings |
| `SYSTEM_ALERT_WINDOW` | blocking:usagestats (fallback only) | Block overlay | Disclosure + system settings |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | blocking:usagestats (fallback only) | Polling service | FGS declaration |
| Billing (`com.android.vending.BILLING`, added by library) | app | Subscription | — |
| Play Integrity / App Check (library) | core:remote | Abuse protection | — |
- Not used: `QUERY_ALL_PACKAGES` (use `<queries>` launcher intent), `CAMERA` (Google code scanner runs in Play services), `SCHEDULE_EXACT_ALARM`, location, contacts.

## 4. User data
- [ ] Privacy policy URL live (Firebase Hosting `/privacy`) and set in Play Console (owner).
- [ ] Data safety form matches `docs/privacy.md` (owner).
- [ ] **In-app account and data deletion** (Settings → Delete my data).
- [ ] **Web deletion resource** `/delete-account` set in Play Console (owner).
- [ ] **Shipping address (ADR-0016):** Data safety lists Name and Address (purpose: app functionality) if collected in the app; the privacy policy covers the address however it is collected; deletion covers the address. Retention wording lawyer-checked for Quebec Law 25 and PIPEDA (owner, product-spec Q21).

## 5. Subscriptions (paywall)
- [ ] Price, currency and billing period shown from `ProductDetails` (localised, not hard-coded).
- [ ] Free trial length and when charging starts. What happens at the end of the trial.
- [ ] Auto-renews until cancelled. How to cancel (Play Store → Payments & subscriptions → Subscriptions, deep link `https://play.google.com/store/account/subscriptions?sku=<id>&package=<pkg>`).
- [ ] Links to terms and privacy policy. Restore purchases.
- [ ] Clear close/back on the paywall where policy requires it. No misleading UI (e.g. hidden price, fake countdowns).
- [ ] Subscription product with base plans yearly ($29.99, 7-day free-trial offer) and monthly ($7.99, no offer) configured; converted prices reviewed (owner).

## 6. Target API and platform
- [ ] `targetSdk = 36` (meets the Aug 31 2026 requirement for new apps; check the 2027 requirement).
- [ ] Edge-to-edge and predictive back work (enforced at 36).
- [ ] Billing Library ≥ current required version (v8+ required since Aug 31 2026. We use 9.x).

## 7. Content and listing
- [ ] No medical claims ("treats addiction"). Wellbeing framing only.
- [ ] Content rating questionnaire, target audience (18+ proposed), ads declaration = no ads (owner).
- [ ] **Countries:** production and closed-test availability restricted to Canada (owner, ADR-0016). Store listing and paywall mention the sticker mailing only as the owner decides.
- [ ] Screenshots don't show real people's letters or names.

## 8. Testing requirement (personal developer accounts)
- [ ] Closed test with **≥ 12 testers opted in for 14 consecutive days** before applying for production (owner). See `docs/timeline.md`.

## Compliance pass (how to gather evidence)
Mark each item above PASS / FAIL / OWNER (needs Play Console or a human) with file:line evidence, and turn FAILs into issues.
1. **What ships:** `./gradlew :app:processReleaseMainManifest`, then read the merged manifest under `app/build/intermediates/merged_manifests/release/`: every `uses-permission`, `<service>`, `foregroundServiceType`, `<queries>` must have a row in section 3. `./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep -iE 'firebase|billing|gms|analytics|crash|ads'`. Note which blocking engine is bundled (`reset.blocking`).
2. **Accessibility disclosure (PERM-01 in `docs/design/screens.md`):** shown before the settings hand-off. Says what's accessed, why, and that nothing leaves the phone. Needs an affirmative tap ("Agree and continue"). "Not now" leaves the app usable. Text matches the service description, the store listing and the privacy policy. `./scripts/check-privacy.sh` passes.
3. **Data safety:** compare the field names `:core:remote` writes with `docs/privacy.md` and the form. Any mismatch = FAIL.
4. **Privacy policy / deletion:** `/privacy` and `/delete-account` pages have no `[EMAIL]`/`[DATE]` placeholders. In-app "Delete my data" removes server data (leave groups, delete member docs, delete the Firebase user) and wipes the local DB + Keystore key.
5. **Paywall (PW-01):** price/period from `ProductDetails`, trial length and first charge date, auto-renewal, how to cancel (deep link), terms + privacy links, restore purchases. Letters stay readable without a subscription.
6. **Other:** targetSdk 36. `POST_NOTIFICATIONS` asked in context. No `QUERY_ALL_PACKAGES`, `CAMERA`, `SCHEDULE_EXACT_ALARM`. No shaming copy or medical claims.
