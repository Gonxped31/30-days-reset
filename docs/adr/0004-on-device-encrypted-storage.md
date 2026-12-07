# ADR-0004: Personal data in an encrypted Room DB (SQLCipher) keyed by the Android Keystore

- Status: Accepted
- Date: 2026-12-06

## Context
Letters, the blocked-app list, the key pairing and check-in history are personal and must stay on the device. Room 3.0 is stable but requires an `SQLiteDriver`. SQLCipher's supported integration is `SupportOpenHelperFactory` (SupportSQLite). `androidx.security:security-crypto` (EncryptedSharedPreferences) is deprecated.

## Decision
- Room **2.8.x** with `net.zetetic:sqlcipher-android` `SupportOpenHelperFactory`.
- Passphrase: random 32 bytes, encrypted with an AES-256-GCM key generated in `AndroidKeyStore` (non-exportable), stored in `noBackupFilesDir` (`DatabasePassphrase`).
- Backups and device transfer disabled for all app data.

## Consequences
- New phone or cleared data = fresh start (the letter is lost). That's consistent with "never leaves the device". Explain it in onboarding and settings.
- Encryption tests must run on a device (native library).
- Revisit Room 3 when SQLCipher ships a supported `SQLiteDriver`.
