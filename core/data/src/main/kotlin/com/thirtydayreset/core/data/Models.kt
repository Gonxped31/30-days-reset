package com.thirtydayreset.core.data

import java.time.LocalDate

/** Lifecycle of a reset. ENDED is final; COMPLETED ("Take a break") can still turn into KEPT_BLOCKING. */
enum class ResetStatus { ACTIVE, PAUSED, COMPLETED, ENDED, KEPT_BLOCKING }

/** True when the plan asks for blocking. Access and the unlock window are decided elsewhere. */
val ResetStatus.blocks: Boolean get() = this == ResetStatus.ACTIVE || this == ResetStatus.KEPT_BLOCKING

/** The person's reset. [endedAt] is epoch milliseconds, set when the plan is completed or ended. */
data class ResetPlan(
    val startDate: LocalDate,
    val lengthDays: Int,
    val unlockMinutes: Int,
    val status: ResetStatus,
    val endedAt: Long?,
) {
    companion object {
        /** Unlock durations the person can choose from, in minutes. */
        val ALLOWED_UNLOCK_MINUTES: Set<Int> = setOf(5, 15, 30)
    }
}

/** Under way: not stopped, and the last day is not yet over on the program day [today]. */
fun ResetPlan.isRunning(today: LocalDate): Boolean =
    (status == ResetStatus.ACTIVE || status == ResetStatus.PAUSED) &&
        !ProgressCalculator.compute(startDate, emptyMap(), today, lengthDays).finished

/**
 * Raw state of an "end my reset" request, which has a waiting period. Readiness maths lives
 * elsewhere. [requestedElapsedRealtimeMs] is the device monotonic clock and [requestedBootCount]
 * is Settings.Global.BOOT_COUNT at request time, so a reboot or clock change can be detected.
 */
data class EndRequest(
    val requestedAtMs: Long,
    val requestedElapsedRealtimeMs: Long,
    val requestedBootCount: Int,
)

/** An app the person chose to block. */
data class BlockedApp(
    val packageName: String,
    val label: String,
    val addedAt: Long,
)

/** What kind of physical key unlocks blocked apps. */
enum class KeyKind { NFC_TAG, QR_CODE }

/**
 * The paired key. Only a SHA-256 fingerprint is kept, never the raw tag id or QR secret.
 * [locationLabel] is where the person says they hid it (up to 30 characters), shown on the block screen.
 */
data class PairedKey(
    val kind: KeyKind,
    val fingerprintSha256: String,
    val pairedAt: Long,
    val locationLabel: String? = null,
)

/** Which letter. Later releases add more kinds. */
enum class LetterKind { DAY1, }

/** A letter to future self. [blockScreenLines] are the only lines the block screen may show. */
data class Letter(
    val id: Long,
    val kind: LetterKind,
    val body: String,
    val createdAt: Long,
    val unlockOn: LocalDate,
    val openedAt: Long?,
    val blockScreenLines: List<String>,
)

/** A daily check-in for a program day. [date] comes from [ProgramDay.dateOf]. */
data class CheckIn(
    val date: LocalDate,
    val mood: CheckInMood,
    val note: String?,
    val checkedInAt: Long,
)

/** What started an unlock window. */
enum class UnlockSource { KEY, EMERGENCY }

/**
 * Raw state of an emergency unlock request. Readiness maths lives elsewhere. All times are epoch
 * milliseconds except [requestedElapsedRealtimeMs], the device monotonic clock. [requestedBootCount]
 * is Settings.Global.BOOT_COUNT at request time.
 */
data class EmergencyRequest(
    val requestedAtMs: Long,
    val requestedElapsedRealtimeMs: Long,
    val requestedBootCount: Int,
    val readyAtMs: Long,
    val cancelledAtMs: Long?,
    val consumedAtMs: Long?,
) {
    /** True while the request has been neither cancelled nor used. */
    val isOpen: Boolean get() = cancelledAtMs == null && consumedAtMs == null
}
