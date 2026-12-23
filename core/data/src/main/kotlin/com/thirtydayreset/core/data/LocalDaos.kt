package com.thirtydayreset.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
internal interface ResetPlanDao {
    @Query("SELECT * FROM reset_plan ORDER BY id DESC LIMIT 1")
    fun observeLatest(): Flow<ResetPlanEntity?>

    @Query("SELECT * FROM reset_plan ORDER BY id DESC LIMIT 1")
    suspend fun getLatest(): ResetPlanEntity?

    @Insert
    suspend fun insert(plan: ResetPlanEntity): Long

    @Query("UPDATE reset_plan SET unlockMinutes = :minutes WHERE id = (SELECT MAX(id) FROM reset_plan)")
    suspend fun updateUnlockMinutes(minutes: Int)

    @Query(
        "UPDATE reset_plan SET status = 'PAUSED' " +
            "WHERE id = (SELECT MAX(id) FROM reset_plan) AND status = 'ACTIVE'",
    )
    suspend fun pause()

    @Query(
        "UPDATE reset_plan SET status = 'ACTIVE' " +
            "WHERE id = (SELECT MAX(id) FROM reset_plan) AND status = 'PAUSED'",
    )
    suspend fun resume()

    @Query(
        "UPDATE reset_plan SET status = 'KEPT_BLOCKING' " +
            "WHERE id = (SELECT MAX(id) FROM reset_plan) AND status IN ('ACTIVE', 'PAUSED', 'COMPLETED')",
    )
    suspend fun keepBlocking()

    @Query(
        "UPDATE reset_plan SET status = :status, endedAt = :endedAt " +
            "WHERE id = (SELECT MAX(id) FROM reset_plan) AND status IN ('ACTIVE', 'PAUSED', 'KEPT_BLOCKING')",
    )
    suspend fun finish(
        status: ResetStatus,
        endedAt: Long,
    )

    @Query("SELECT * FROM end_request WHERE id = 1")
    fun observeEndRequest(): Flow<EndRequestEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEndRequest(request: EndRequestEntity)

    @Query("DELETE FROM end_request")
    suspend fun clearEndRequest()

    @Transaction
    suspend fun finishAndClearEnd(
        status: ResetStatus,
        endedAt: Long,
    ) {
        finish(status, endedAt)
        clearEndRequest()
    }
}

@Dao
internal abstract class BlockedAppDao {
    @Query("SELECT packageName FROM blocked_app")
    abstract fun observePackages(): Flow<List<String>>

    @Query("SELECT * FROM blocked_app ORDER BY addedAt, packageName")
    abstract fun observeAll(): Flow<List<BlockedAppEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertIgnore(app: BlockedAppEntity): Long

    @Query("UPDATE blocked_app SET label = :label WHERE packageName = :packageName")
    abstract suspend fun updateLabel(
        packageName: String,
        label: String,
    )

    @Query("DELETE FROM blocked_app WHERE packageName = :packageName")
    abstract suspend fun delete(packageName: String)

    @Transaction
    open suspend fun add(app: BlockedAppEntity) {
        if (insertIgnore(app) == -1L) updateLabel(app.packageName, app.label)
    }
}

@Dao
internal interface PairedKeyDao {
    @Query("SELECT * FROM paired_key WHERE id = 1")
    fun observe(): Flow<PairedKeyEntity?>

    @Query("SELECT * FROM paired_key WHERE id = 1")
    suspend fun get(): PairedKeyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(key: PairedKeyEntity)

    @Query("UPDATE paired_key SET locationLabel = :label WHERE id = 1")
    suspend fun setLocationLabel(label: String?)

    @Query("DELETE FROM paired_key")
    suspend fun clear()
}

@Dao
internal interface LetterDao {
    @Query("SELECT * FROM letter ORDER BY id DESC")
    fun observeAll(): Flow<List<LetterEntity>>

    @Query("SELECT * FROM letter WHERE kind = :kind ORDER BY id DESC LIMIT 1")
    fun observe(kind: LetterKind): Flow<LetterEntity?>

    @Query("SELECT * FROM letter WHERE kind = :kind ORDER BY id DESC LIMIT 1")
    suspend fun get(kind: LetterKind): LetterEntity?

    /** Selects only the chosen lines so the body is never read for the block screen. */
    @Query("SELECT blockScreenLines FROM letter WHERE kind = 'DAY1' ORDER BY id DESC LIMIT 1")
    fun observeDay1BlockScreenLines(): Flow<String?>

    @Insert
    suspend fun insert(letter: LetterEntity): Long

    @Query(
        "UPDATE letter SET body = :body, createdAt = :createdAt, unlockOn = :unlockOn, openedAt = NULL, " +
            "blockScreenLines = :lines WHERE id = :id",
    )
    suspend fun rewrite(
        id: Long,
        body: String,
        createdAt: Long,
        unlockOn: LocalDate,
        lines: String,
    )

    @Query("UPDATE letter SET blockScreenLines = :lines WHERE id = (SELECT MAX(id) FROM letter WHERE kind = :kind)")
    suspend fun setBlockScreenLines(
        kind: LetterKind,
        lines: String,
    )

    @Query("UPDATE letter SET openedAt = :atMs WHERE id = (SELECT MAX(id) FROM letter WHERE kind = :kind) AND openedAt IS NULL")
    suspend fun markOpened(
        kind: LetterKind,
        atMs: Long,
    )

    @Query("UPDATE letter SET openedAt = :atMs WHERE id = :id AND openedAt IS NULL")
    suspend fun markOpenedById(
        id: Long,
        atMs: Long,
    )
}

@Dao
internal interface CheckInDao {
    @Query("SELECT * FROM check_in")
    fun observeAll(): Flow<List<CheckInEntity>>

    @Query("SELECT * FROM check_in WHERE date = :date")
    suspend fun get(date: LocalDate): CheckInEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(checkIn: CheckInEntity)
}

@Dao
internal abstract class UnlockDao {
    @Insert
    abstract suspend fun insertEvent(event: UnlockEventEntity)

    @Query("SELECT endsAt FROM unlock_event ORDER BY startedAt DESC, id DESC LIMIT 1")
    abstract fun observeLatestEndsAt(): Flow<Long?>

    @Query(
        "UPDATE unlock_event SET endsAt = MAX(startedAt, :atMs) WHERE endsAt > :atMs AND id = " +
            "(SELECT id FROM unlock_event ORDER BY startedAt DESC, id DESC LIMIT 1)",
    )
    abstract suspend fun endLatest(atMs: Long)

    @Query("SELECT COUNT(*) FROM unlock_event")
    abstract fun observeCount(): Flow<Int>

    @Query("SELECT * FROM emergency_request ORDER BY id DESC LIMIT 1")
    abstract fun observeLatestEmergency(): Flow<EmergencyRequestEntity?>

    @Insert
    abstract suspend fun insertEmergency(request: EmergencyRequestEntity)

    @Query("UPDATE emergency_request SET cancelledAt = :atMs WHERE cancelledAt IS NULL AND consumedAt IS NULL")
    abstract suspend fun cancelOpen(atMs: Long)

    @Query("UPDATE emergency_request SET consumedAt = :atMs WHERE cancelledAt IS NULL AND consumedAt IS NULL")
    abstract suspend fun consumeOpen(atMs: Long)

    @Transaction
    open suspend fun replaceEmergency(request: EmergencyRequestEntity) {
        cancelOpen(request.requestedAt)
        insertEmergency(request)
    }
}
