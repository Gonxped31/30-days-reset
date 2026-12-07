## What and why
<!-- One or two sentences. Link the issue: Closes #123 -->

## How it was tested
- [ ] `./scripts/check.sh` passes locally (or list which steps could not run and why)
- [ ] New/changed logic has unit tests
- [ ] Rules change → emulator tests added/updated (`npm --prefix firebase test`)
- [ ] UI change → previews for each state; screenshot below
- [ ] Tested on a device/emulator: <!-- model + API level, or "not run" -->
- [ ] `CHANGELOG.md` → `[Unreleased]` updated (user-visible changes only)

## Privacy and policy (tick or write N/A)
- [ ] Nothing new leaves the device. Server data is still only group metadata + MemberStatus
- [ ] Accessibility service still reads only the foreground package name
- [ ] No new permission / SDK / network call, **or** `docs/play-policy-checklist.md` and `docs/privacy.md` updated
- [ ] User-facing copy matches `docs/design/screens.md`, is in `strings.xml`, and is encouraging, never shaming

## Owner follow-ups
<!-- e.g. "deploy rules after merge", "update Data safety form", "needs design review". Delete if none. -->

## Could not verify
<!-- Be explicit. "Not run on a device" is a fine answer. -->
