# Timeline and milestones

Today: 2026-12-10. Launch target: **2027-01-12**. The critical path is the closed-test clock (14 days with 12+ testers) plus Google review time. That leaves little slack, so the closed-test build must be on Play by **2026-12-16** with the Accessibility declaration ready.

| Milestone | Dates | Exit criteria |
|---|---|---|
| **M0 Setup** | Dec 6–8 | Repo created. CI green on skeleton. Firebase project (region chosen, see `setup.md`). Play Console app created, package name fixed, Play App Signing on. Privacy policy + delete-account pages live on Hosting. GitHub environments + secrets set, branch protection on, first AAB uploaded by hand to internal testing (`docs/setup.md` §6–7). Tester recruitment started (aim 20). |
| **M1 Closed-test build** | Dec 8–15 | Onboarding (pick apps, pair NFC sticker, write letter, Accessibility disclosure + consent, notifications), blocking with block screen + sticker unlock + relock, encrypted DB, daily check-in + days kept + progress, emergency unlock (24h), reminders, Delete my data (local part). Screens built from `docs/design/` (theme, fonts and icons are already in the repo). Demo video recorded. |
| **Closed test starts** | **Dec 16** | AAB on closed track. Accessibility declaration + video submitted. 12+ testers opted in (target 20). |
| **M2 Groups + paywall** | Dec 16–27 | Anonymous auth, create/join group (link + code), member status sync, rules deployed with App Check. Paywall + Play Billing (yearly with trial, monthly). Day-30 letter unlock + recap card. QR fallback. Ship 2–3 updates to testers. |
| **Fallback ready** | by Dec 22 | `-Preset.blocking=usagestats` works end to end, in case the Accessibility declaration is rejected. |
| **M3 Launch hardening** | Dec 28 – Jan 5 | Tester feedback fixes. `play-compliance-check` all PASS. Data safety form. Store listing + screenshots. |
| **Apply for production** | **Dec 30** (earliest: 14 days after Dec 16) | Owner applies in Play Console. Review is often days, can be longer. |
| **Production review** | ~Dec 31 – Jan 9 | Respond quickly to any policy feedback. |
| **Launch** | **Jan 12** | Staged rollout. Watch vitals. |

## Risks
1. **Accessibility declaration rejected or slow.** Mitigation: disclosure and video ready on Dec 16. Fallback engine buildable from day one, working by Dec 22.
2. **Tester count drops below 12** (the 14-day clock needs continuous opt-in). Mitigation: recruit 20, remind weekly, track daily below.
3. **Production access review takes longer than a week.** Mitigation: apply on day 15 exactly. Keep the build stable during review.
4. **Holiday period** (Dec 24 – Jan 1) slows testers and reviews. Plan updates before Dec 23.
5. **Version drift** (AGP 9.x / Kotlin / KSP). Mitigation: fix on first sync in M0, then freeze versions until launch except security fixes.
6. **Sticker fulfilment (ADR-0016).** Launch is Canada only with a mailed sticker. Before Jan 12: supplier pilot, stock bought and TagInfo-checked, address form decided (product-spec Q18, Q19), Play availability set to Canada (owner).

## Closed test log
| Date | Build (versionName/code) | Testers opted in | Notes |
|---|---|---|---|
| | | | |
