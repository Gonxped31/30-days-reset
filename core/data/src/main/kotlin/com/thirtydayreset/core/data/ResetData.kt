package com.thirtydayreset.core.data

import android.content.Context
import androidx.room.withTransaction
import java.time.Clock

/**
 * Holder for the encrypted database and every repository. Keep one instance for the process.
 * The database opens lazily on first use, off the caller's startup path. After
 * [LocalDataWiper.wipeAll] discard this instance and create a new one.
 */
class ResetData private constructor(
    private val context: Context,
    private val clock: Clock,
) {
    private val database: ResetDatabase by lazy { ResetDatabase.open(context) }

    val reset: ResetRepository by lazy { RoomResetRepository(database.resetPlanDao()) }
    val blockedApps: BlockedAppRepository by lazy { RoomBlockedAppRepository(database.blockedAppDao(), clock) }
    val keys: KeyRepository by lazy { RoomKeyRepository(database.pairedKeyDao(), clock) }
    val letters: LetterRepository by lazy { RoomLetterRepository(database.letterDao(), clock) }
    val checkIns: CheckInRepository by lazy { RoomCheckInRepository(database.checkInDao(), clock) }
    val unlocks: UnlockRepository by lazy { RoomUnlockRepository(database.unlockDao()) }

    /** Runs [block] in one database transaction: all of its writes are saved, or none. */
    suspend fun <R> inTransaction(block: suspend () -> R): R = database.withTransaction(block)

    companion object {
        /** Creates the holder. Nothing is opened until a repository is used. */
        fun create(
            context: Context,
            clock: Clock = Clock.systemUTC(),
        ): ResetData = ResetData(context.applicationContext, clock)
    }
}
