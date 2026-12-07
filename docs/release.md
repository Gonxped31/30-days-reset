# Releasing

Three GitHub Actions workflows ship the app and the backend. They hold no secrets of their own. Everything comes from GitHub Secrets (setup: `docs/setup.md`).

| Workflow | Trigger | Does | Approval |
|---|---|---|---|
| `release.yml` | push tag `vX.Y.Z`, or manual run on `main` with a version | signed AAB → Play **internal testing**, GitHub Release with notes + AAB + R8 mapping | `play-internal` environment (reviewer optional) |
| `promote.yml` | manual | moves an existing release internal → **closed testing**, or closed → **production** (optional staged rollout) | `play-closed` / `play-production` environments: owner must approve |
| `firebase-deploy.yml` | push to `main` touching `firebase/`, or manual | runs rules tests, then deploys Firestore rules + indexes + Hosting | `firebase-production` environment: owner must approve |

CI (`ci.yml`) runs on every PR and push to `main` and is the gate for merging.

## Versioning
- `versionName` = the tag without `v` (SemVer). Use `0.x.y` during the closed test.
- `versionCode` = `MAJOR*1,000,000 + MINOR*10,000 + PATCH*100 + (run attempt − 1)` (`scripts/release/version-from-tag.sh`). It always grows with the version. Re-running a failed release gets a new code. Limits: MINOR and PATCH < 100.
- `gradle.properties` holds a local default (`reset.versionCode/Name`). CI overrides it. Don't bump it by hand for releases.

## Changelog
`CHANGELOG.md`, Keep a Changelog format. Add user-visible changes under `[Unreleased]` in each PR. To release, move them into `## [X.Y.Z] - YYYY-MM-DD`. The release fails if that section is missing (`scripts/release/changelog-section.sh`).
- The whole section becomes the GitHub Release notes.
- The **first 500 characters** become Play's "What's new" (en-US). Put a short, plain, encouraging summary first.

## Shipping a build to testers
1. PR: move `[Unreleased]` items into `## [0.2.0] - <date>`. Merge when CI is green.
2. Tag `main`: `git tag v0.2.0 && git push origin v0.2.0` (or Actions → Release → Run workflow → version `0.2.0`, which creates the tag).
3. Approve `play-internal` if you added a reviewer. The build lands on internal testing in minutes.
4. Smoke-test from the internal track (install via the Play testing link).
5. Actions → Promote → `closed-testing` (optionally a version code) → owner approves `play-closed`. Closed-track changes go through Play review.

## Production
1. Before the first production release: `docs/play-policy-checklist.md` all done, production access granted (12+ testers for 14 days).
2. Actions → Promote → `production`, `user_fraction` e.g. `0.2` for a 20% staged rollout → owner approves `play-production`.
3. Watch Play Console → Android vitals (crashes/ANRs). There's no crash SDK by design. Increase the rollout in Play Console (or promote again with a larger fraction).

## Before every release
- [ ] `main` is green. Nothing marked `TODO(release)`: `grep -rn "TODO(release)" --include=*.kt --include=*.xml .`
- [ ] Walk `docs/play-policy-checklist.md` (its "Compliance pass" section) for anything that changed: permissions, SDKs, server fields, paywall, disclosures.
- [ ] Rules in `firebase/` are deployed (Firebase deploy workflow approved) if the build depends on them.
- [ ] Release notes read well as Play "What's new".

## Firebase deploys
Merging a `firebase/` change to `main` starts **Firebase deploy**. Rules tests run first, then the deploy waits for approval. Approve only after checking the rules diff. App Check enforcement and the Firestore location are console settings, not part of the deploy.

## Hotfix
Branch from `main`, fix with a test, add `## [X.Y.Z+1]` to the changelog, merge, tag, promote as above. If a production rollout is bad: halt it in Play Console (Release → Halt rollout), then ship the fix with a higher version.

## Closed test tracking
Production access (personal developer accounts) needs **≥ 12 testers opted in for the last 14 consecutive days**. Recruit ~20. Log daily counts in `docs/timeline.md`. Ship updates during the test.
