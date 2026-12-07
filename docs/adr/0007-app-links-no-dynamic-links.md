# ADR-0007: Invite links via Android App Links on Firebase Hosting (not Dynamic Links)

- Status: Accepted
- Date: 2026-12-06

## Context
Firebase Dynamic Links shut down on August 25, 2025. We need an invite link that opens the app if installed and otherwise helps the person install it.

## Decision
- Link format `https://<project-id>.web.app/join/<CODE>`, verified App Link (`autoVerify`) with `assetlinks.json` on Firebase Hosting.
- Hosting serves a small `/join/` page showing the code and a Play Store link when the app isn't installed. The 6-character code typed in the app is the fallback.
- No deferred deep linking in v1 (user types/pastes the code after install).

## Consequences
- No third-party link service. Free on Spark.
- After install, the user re-taps the link or enters the code. The join page makes the code easy to copy.
- A custom domain can be added later. Old `web.app` links keep working if assetlinks stays.
