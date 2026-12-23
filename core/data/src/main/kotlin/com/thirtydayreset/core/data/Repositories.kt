package com.thirtydayreset.core.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** The reset plan. Methods act on the most recently started plan. */
interface ResetRepository {
    /** Emits the most recently started plan in any status, or null before the first start. */
    fun observePlan(): Flow<ResetPlan?>

    /** One-shot read of the most recently started plan. */
    suspend fun getPlan(): ResetPlan?

    /** Starts a new ACTIVE plan; [unlockMinutes] must be in [ResetPlan.ALLOWED_UNLOCK_MINUTES]. */
    suspend fun startPlan(
        startDate: LocalDate,
        unlockMinutes: Int,
        lengthDays: Int = 30,
    )

    /** Changes the unlock length of the current plan. */
    suspend fun setUnlockMinutes(minutes: Int)

    /** ACTIVE to PAUSED. Does nothing in any other status. */
    suspend fun markPaused()

    /** PAUSED back to ACTIVE. Does nothing in any other status. */
    suspend fun markResumed()

    /** ACTIVE, PAUSED or COMPLETED to KEPT_BLOCKING: blocking goes on with no days to count. */
    suspend fun markKeptBlocking()

    /** A plan that is not yet COMPLETED or ENDED to COMPLETED at [atMs]. Also clears any end request. */
    suspend fun markCompleted(atMs: Long)

    /** A plan that is not yet COMPLETED or ENDED to ENDED at [atMs] (the person stopped early). Also clears any end request. */
    suspend fun markEnded(atMs: Long)

    /** Records an "end my reset" request (raw clock fields only), replacing any earlier one. */
    suspend fun requestEnd(
        requestedAtMs: Long,
        requestedElapsedRealtimeMs: Long,
        requestedBootCount: Int,
    )

    /** Emits the pending end request, or null when there is none. */
    fun observeEndRequest(): Flow<EndRequest?>

    /** Drops the pending end request. */
    suspend fun cancelEnd()
}

/** Apps the person blocks. */
interface BlockedAppRepository {
    /** Package names of all blocked apps. */
    fun observePackages(): Flow<Set<String>>

    /** Blocked apps with their labels, oldest first. */
    fun observeApps(): Flow<List<BlockedApp>>

    /** Blocks [packageName] immediately; adding it again only refreshes the label. */
    suspend fun add(
        packageName: String,
        label: String,
    )

    /** Stops blocking [packageName]. */
    suspend fun remove(packageName: String)
}

/** The physical key (NFC tag or QR code) used to unlock. */
interface KeyRepository {
    /** Emits the paired key, or null when none is paired. */
    fun observeKey(): Flow<PairedKey?>

    /** One-shot read of the paired key. */
    suspend fun getKey(): PairedKey?

    /** Pairs a key, replacing any previous one. */
    suspend fun pair(
        kind: KeyKind,
        fingerprintSha256: String,
    )

    /** Forgets the paired key. */
    suspend fun clear()

    /** Saves where the key is hidden (trimmed, at most 30 characters; blank clears it). Does nothing without a paired key. */
    suspend fun setLocationLabel(label: String?)

    /** True when [fingerprint] equals the paired key's fingerprint (hex, case-insensitive). */
    suspend fun matches(fingerprint: String): Boolean
}

/** Letters to future self, one per reset. The newest letter of a [LetterKind] is the current one. */
interface LetterRepository {
    /** Stores a new letter and returns its id. Earlier letters are never touched. */
    suspend fun save(
        kind: LetterKind,
        body: String,
        unlockOn: LocalDate,
        blockScreenLines: List<String>,
    ): Long

    /** Replaces the letter [id] and marks it unopened, for edits made while it is still being written. */
    suspend fun rewrite(
        id: Long,
        body: String,
        unlockOn: LocalDate,
        blockScreenLines: List<String>,
    )

    /** Emits every letter, newest first. */
    fun observeAll(): Flow<List<Letter>>

    /** Emits the current letter of [kind], or null. */
    fun observe(kind: LetterKind): Flow<Letter?>

    /** One-shot read of the current letter of [kind]. */
    suspend fun get(kind: LetterKind): Letter?

    /**
     * Replaces only the block-screen lines of the current letter of [kind]. The text, creation time and
     * opened state stay as they are, and the body is never read. Does nothing if there is no such letter.
     */
    suspend fun setBlockScreenLines(
        kind: LetterKind,
        lines: List<String>,
    )

    /** Emits only the chosen block-screen lines of the current day-1 letter, empty when there are none. */
    fun observeBlockScreenLines(): Flow<List<String>>

    /** Records that the current letter of [kind] was opened at [atMs]; the first open time is kept. */
    suspend fun markOpened(
        kind: LetterKind,
        atMs: Long,
    )

    /** Same, for one letter by [id]: earlier letters are not the current one of their kind. */
    suspend fun markOpened(
        id: Long,
        atMs: Long,
    )
}

/** Daily check-ins, keyed by program day. */
interface CheckInRepository {
    /** Every check-in's mood by program day. */
    fun observeAll(): Flow<Map<LocalDate, CheckInMood>>

    /** Saves the check-in for [date] (a program day from [ProgramDay.dateOf]), replacing an earlier one. */
    suspend fun checkIn(
        date: LocalDate,
        mood: CheckInMood,
        note: String? = null,
    )

    /** One-shot read of the check-in for [date]. */
    suspend fun get(date: LocalDate): CheckIn?
}

/** Unlock windows (local stats) and the raw emergency request state. */
interface UnlockRepository {
    /** Emits the end of the most recent unlock window (epoch ms), or null if there never was one. May be in the past. */
    fun observeUnlockedUntil(): Flow<Long?>

    /** Records an unlock window from [startedAtMs] to [endsAtMs]. */
    suspend fun startUnlock(
        startedAtMs: Long,
        endsAtMs: Long,
        source: UnlockSource,
    )

    /**
     * Ends the latest unlock window at [atMs] ("Lock now"). Does nothing if that window has already
     * ended by then. Never adds an event, so the unlock count stays the same.
     */
    suspend fun endUnlock(atMs: Long)

    /** Emits how many unlocks have happened, for local stats. */
    fun observeUnlockCount(): Flow<Int>

    /** Records a new emergency request (raw clock fields only), cancelling any request still open. */
    suspend fun requestEmergency(
        requestedAtMs: Long,
        requestedElapsedRealtimeMs: Long,
        requestedBootCount: Int,
        readyAtMs: Long,
    )

    /** Emits the most recent emergency request, or null if there never was one. */
    fun observeEmergency(): Flow<EmergencyRequest?>

    /** Cancels the open emergency request at [atMs]. */
    suspend fun cancelEmergency(atMs: Long)

    /** Marks the open emergency request as used at [atMs]. */
    suspend fun consumeEmergency(atMs: Long)
}
