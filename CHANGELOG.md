# Changelog

All notable changes, newest first. Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions: [SemVer](https://semver.org/).

The release workflow publishes the section matching the tag (`## [X.Y.Z]`) as the GitHub Release notes. Its first 500 characters become the Play Store "What's new" text, so write the top lines for testers and users: short, plain and encouraging. See `docs/release.md`.

## [Unreleased]

### Added
- Project skeleton: modules, Firestore rules with emulator tests, CI/CD workflows, design system theme, fonts and launcher icon.
- A notification at 07:00 on day 30 says your letter is ready and opens it. Kind word notifications open Friends.
- The Friends tab shows loading, offline and error states, and pulling down tries again.
- An invite link or "I have an invite code" is now remembered through setup, then opens the join screen.
- Settings > Reminders has switches for the heads-up before apps lock again and for friends' encouragement.
- After day 30, choose what's next: another 30 days with a new letter, blocking without counting, or a break. A new 30 days can also follow an ended reset.
- Each choice after day 30 says what it does.
- Read your letters in full from the Letters tab, with earlier ones under their own heading.

### Fixed
- The daily check-in reminder stops once the 30 days are over.
- A sealed letter keeps its opening date when the sealing screen is reopened on a later day.
- Texts match your situation when you keep blocking without counting, or when blocking is off: no day count, and no promise of blocking that isn't running.
- Emergency unlock is no longer offered when there is nothing to unlock.

<!--
Template for a release (move items out of Unreleased):

## [0.1.0] - 2026-12-16

First closed-test build.
- Pick apps to block, pair your sticker, write your day-1 letter.
- Blocked apps show your block screen; tap your sticker to unlock.

### Fixed
- …
-->
