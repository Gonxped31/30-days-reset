# ADR-0003: Unlock with an NFC sticker (reader mode, tag UID), QR code fallback

- Status: Accepted
- Date: 2026-12-06

## Context
The unlock needs physical friction: get up and fetch something hidden. NTAG213 stickers are cheap. Some phones lack NFC.

## Decision
- Pair by reading the tag UID with `NfcAdapter.enableReaderMode` (NFC-A, skip NDEF check) on our own foreground activity. Store only `SHA-256(domain || kind || uid)`.
- No-NFC fallback: generate a random 32-byte secret, render as QR (zxing) for printing. Scan with the Google code scanner (no CAMERA permission). Store only the fingerprint.
- Both behind `UnlockKeySource` in `:unlock`.

## Consequences
- Tag UIDs can be cloned with special hardware, and a determined user can photograph the QR. Acceptable: this is a commitment device, not security.
- Reader mode only works while our activity is in front, so unlock always happens on the block screen or in settings.
- `android.hardware.nfc` is `required="false"` so non-NFC phones can install.
