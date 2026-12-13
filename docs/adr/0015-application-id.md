# ADR-0015: applicationId is com.thirtydayreset.app

- Status: Accepted
- Date: 2026-12-13

## Context
The Android applicationId cannot change after the first Play upload. The store name is still open (product-spec Q11, working candidate "Thirty Evenings").

## Decision
Use `com.thirtydayreset.app` (debug builds add `.debug`). The id is separate from the store name and is never shown to users, so renaming the app later does not touch it.

## Consequences
- The Play app, Firebase Android apps, `assetlinks.json`, the Hosting pages and the release workflows all use this id (see docs/setup.md section 3).
- A different id later would mean a new Play listing and losing installs, reviews and the closed-test history.
