package com.thirtydayreset.core.data

internal fun ResetPlanEntity.toModel() = ResetPlan(startDate, lengthDays, unlockMinutes, status, endedAt)

internal fun EndRequestEntity.toModel() = EndRequest(requestedAt, requestedElapsedRealtime, requestedBootCount)

internal fun BlockedAppEntity.toModel() = BlockedApp(packageName, label, addedAt)

internal fun PairedKeyEntity.toModel() = PairedKey(kind, fingerprintSha256, pairedAt)

internal fun LetterEntity.toModel() = Letter(id, kind, body, createdAt, unlockOn, openedAt, StringListJson.decode(blockScreenLines))

internal fun CheckInEntity.toModel() = CheckIn(date, mood, note, checkedInAt)

internal fun EmergencyRequestEntity.toModel() =
    EmergencyRequest(
        requestedAtMs = requestedAt,
        requestedElapsedRealtimeMs = requestedElapsedRealtime,
        requestedBootCount = requestedBootCount,
        readyAtMs = readyAt,
        cancelledAtMs = cancelledAt,
        consumedAtMs = consumedAt,
    )

/** Case-insensitive comparison of two hex fingerprints in constant time. */
internal fun fingerprintsMatch(
    a: String,
    b: String,
): Boolean =
    java.security.MessageDigest.isEqual(
        a.lowercase().toByteArray(Charsets.UTF_8),
        b.lowercase().toByteArray(Charsets.UTF_8),
    )
