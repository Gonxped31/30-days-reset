# One-time setup (owner)

These steps need consoles, credentials or irreversible choices.

## 1. Local tools
- JDK 21 (AGP 9 needs ≥ 17. The Firebase emulator needs 21). Android Studio (latest stable) or the command-line SDK with platform 37 + build-tools 36.
- Node 22+. `./scripts/bootstrap.sh` installs `firebase-tools` locally under `firebase/node_modules`.

## 2. First sync (fix versions, format once)
Versions in `gradle/libs.versions.toml` came from release notes on 2026-12-06 and haven't been resolved by a real build yet. On the first `./gradlew help`:
- fix any version that fails to resolve (AGP 9.5.x ↔ Gradle 9.6 ↔ Kotlin 2.3.x ↔ KSP 2.3.x),
- regenerate the wrapper (`./gradlew wrapper --gradle-version 9.6.0 --gradle-distribution-sha256-sum <sha from gradle.org>`). The committed jar came from Gradle 8.14.3,
- run `./gradlew spotlessApply` once and commit, so the first CI run's format check passes (the imported design theme files weren't ktlint-formatted).

## 3. Package name
The permanent `applicationId` is `com.thirtydayreset.app` (decided 2026-12-13, ADR-0015). If it ever has to change before the first Play upload, update `app/build.gradle.kts`, `.github/workflows/release.yml` and `promote.yml` (`PACKAGE_NAME`), `assetlinks.json`, the Hosting pages and `config/google-services.ci.json`.

## 4. Firebase project
1. Create the project (Spark plan). No Google Analytics.
2. **Firestore → Create database (Native mode). Location: a North American location. This can't be changed later.** Options: `nam5` (US multi-region, highest availability) or one region such as `us-central1`, `us-east1`, `northamerica-northeast1` (Montréal). Recommendation: `nam5` unless Canadian data residency matters. Record the choice in `docs/adr/0005-firebase-spark-flat-firestore.md`.
3. Authentication → enable **Anonymous**. (Later: Google, for account linking.)
4. Add Android apps `com.thirtydayreset.app` and `com.thirtydayreset.app.debug`. Download `google-services.json` → `app/google-services.json` (git-ignored).
5. **App Check** → register the app with **Play Integrity** (needs the app linked in Play Console + the Play App Signing SHA-256). Register debug tokens that debug builds print to logcat. Start in monitoring mode. Enforce for Firestore once a Play Integrity build is on the closed track.
6. Set `reset.inviteHost=<project-id>.web.app` in `gradle.properties`.
7. First deploy happens through the **Firebase deploy** workflow (section 7). To deploy by hand once: `cd firebase && npx firebase login && npx firebase deploy --only firestore:rules,firestore:indexes,hosting --project <project-id>`.

## 5. App Links
- Put the SHA-256 fingerprints (Play App Signing key from Play Console → Setup → App signing, the upload key, the debug keystore) in `firebase/hosting/public/.well-known/assetlinks.json`, then deploy Hosting.
- `firebase.json` sets `hosting.ignore` explicitly so `.well-known/` is deployed (the default ignore list skips dotfiles).
- Verify: `adb shell pm verify-app-links --re-verify com.thirtydayreset.app`, then `adb shell pm get-app-links com.thirtydayreset.app`.

## 6. Google Play Console
1. Create the app. **Enroll in Play App Signing** (default for new apps): Google holds the app signing key. The repo and CI only ever have the **upload key**. If the upload key leaks or is lost, request an upload-key reset in Play Console. Users aren't affected.
2. Create the upload key (keep it and its passwords in a password manager):
   ```bash
   keytool -genkeypair -v -keystore upload.jks -keyalg RSA -keysize 4096 -validity 10000 -alias upload
   ```
   Local release builds: `keystore.properties` in the repo root (git-ignored): `storeFile=../upload.jks`, `storePassword=…`, `keyAlias=upload`, `keyPassword=…`.
3. **Upload the first AAB by hand.** The Play Developer API can't create an app's first release. Build locally (`./gradlew :app:bundleRelease -Preset.versionCode=1 -Preset.versionName=0.0.1`), then Play Console → Testing → Internal testing → Create release → upload. After that, the Release workflow can publish. Keep later version codes above this one (the workflow's codes start at 10000 for 0.1.0).
4. API access: Google Cloud console (any project, e.g. the Firebase one) → IAM → Service accounts → create `play-publisher` → Keys → Add key → JSON. Play Console → Users and permissions → Invite new users → the service account's email → app permissions for this app: *View app information*, *Release to testing tracks*, *Release to production*, *Manage testing tracks*. (Enable the "Google Play Android Developer API" in that Cloud project.)
5. Subscription product (e.g. `reset_premium`) with two base plans: `yearly` at $29.99 USD with the 7-day free-trial offer, and `monthly` at $7.99 USD with no offer (product spec Q3, Q5). Review Play's converted prices per country. The app expects these exact IDs (`SubscriptionConfig`) and reads prices and the trial from Play. Real billing is off (`PLAY_BILLING_ENABLED` in `app/build.gradle.kts`): after creating the product, turn it on in a test build, verify a purchase with a license tester, then commit the flip. Closed testing track + testers. Accessibility declaration + video. Privacy policy + delete-account URLs. Data safety. See `docs/play-policy-checklist.md`.

## 7. GitHub repository
### Environments (Settings → Environments)
| Environment | Protection | Secrets / variables in it |
|---|---|---|
| `play-internal` | optional: required reviewer = owner. Deployment branches/tags: `main` and tags `v*` | `UPLOAD_KEYSTORE_BASE64`, `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS`, `UPLOAD_KEY_PASSWORD`, `GOOGLE_SERVICES_JSON_BASE64`, `PLAY_SERVICE_ACCOUNT_JSON` |
| `play-closed` | **required reviewer = owner**, branch `main` | `PLAY_SERVICE_ACCOUNT_JSON` |
| `play-production` | **required reviewer = owner**, branch `main`, optional wait timer | `PLAY_SERVICE_ACCOUNT_JSON` |
| `firebase-production` | **required reviewer = owner**, branch `main` | `FIREBASE_SERVICE_ACCOUNT_JSON`. Variable `FIREBASE_PROJECT_ID` |

Keeping secrets at environment level (not repository level) means a workflow can only read them after the environment's protection rules pass.

### Secrets: what each is and how to create it
| Secret | Value | How to create |
|---|---|---|
| `UPLOAD_KEYSTORE_BASE64` | the upload keystore, base64 | `base64 -w0 upload.jks` (macOS: `base64 -i upload.jks`) → paste |
| `UPLOAD_KEYSTORE_PASSWORD` | keystore password | from step 6.2 |
| `UPLOAD_KEY_ALIAS` | key alias | `upload` (from step 6.2) |
| `UPLOAD_KEY_PASSWORD` | key password | from step 6.2 |
| `GOOGLE_SERVICES_JSON_BASE64` | real Firebase config, base64 | `base64 -w0 app/google-services.json` |
| `PLAY_SERVICE_ACCOUNT_JSON` | Play publisher service-account key (raw JSON text) | step 6.4. Paste the file's contents |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | deployer service-account key (raw JSON text) | Firebase project's Google Cloud console → IAM → Service accounts → create `firebase-deployer` with roles **Firebase Rules Admin**, **Firebase Hosting Admin**, **Cloud Datastore Index Admin**, **API Keys Viewer**, **Service Usage Consumer** → Keys → JSON. If a deploy fails with a permission error, add the role it names |

Variables (Settings → Secrets and variables → Actions → Variables): `FIREBASE_PROJECT_ID` (in `firebase-production`). Optional repository variable `PLAY_CLOSED_TRACK` if you use a custom closed track instead of Play's default `alpha`.

CI on pull requests needs **no secrets** (it builds with `config/google-services.ci.json`).

### Branch protection for `main` (Settings → Branches → Add rule, or a ruleset)
- Require a pull request before merging (0 approvals is fine for a solo owner, or 1 if others contribute). Dismiss stale approvals on new commits.
- **Require status checks to pass**, branches up to date. Required checks (job names in `ci.yml`):
  - `Privacy guards`
  - `Build, lint, unit tests`
  - `Firestore rules tests`
- Require conversation resolution. Require linear history (squash merge only: Settings → General → allow squash merging only).
- Block force pushes and deletions. Don't allow bypassing (or allow only the owner, for emergencies).
- Tag protection (ruleset on `v*` tags): only the owner can create/update/delete release tags.

### Other settings
- Actions → General: workflow permissions **read-only** by default (workflows request `contents: write` only where needed). Allow GitHub Actions to create PRs: off.
- Dependabot alerts + security updates: on. Dependabot version updates are configured in `.github/dependabot.yml`.

## 8. Fonts and icons (done in the repo)
- Young Serif and Manrope (SIL OFL 1.1) are bundled as static TTFs in `core/designsystem/src/main/res/font/`, taken from the `@expo-google-fonts/*` npm mirrors of Google Fonts. License texts: `core/designsystem/src/main/assets/licenses/`. Show them on an open-source licenses screen. To refresh, download the families from fonts.google.com (Manrope: files in `static/`) and keep the same file names.
- Launcher icon (adaptive: background, foreground, monochrome) and notification icon are VectorDrawables in `app/src/main/res/drawable/`, converted from `docs/design/icons/*.svg` and checked by rendering both and comparing. Still to make: the 512 px Play Store icon PNG and feature graphic PNG from `docs/design/icons/playstore_icon_512.svg` and `docs/design/store/` (export with any SVG tool). Splash screen (`design-system.md` §13) isn't wired up yet.
