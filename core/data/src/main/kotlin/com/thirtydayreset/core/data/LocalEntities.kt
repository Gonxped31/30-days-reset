package com.thirtydayreset.core.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "reset_plan")
internal data class ResetPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startDate: LocalDate,
    val lengthDays: Int,
    val unlockMinutes: Int,
    val status: ResetStatus,
    val endedAt: Long?,
)

/** Single row (id is always 1): the pending "end my reset" request. */
@Entity(tableName = "end_request")
internal data class EndRequestEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val requestedAt: Long,
    val requestedElapsedRealtime: Long,
    val requestedBootCount: Int,
)

@Entity(tableName = "blocked_app")
internal data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val addedAt: Long,
)

/** Single row (id is always 1): the paired key. */
@Entity(tableName = "paired_key")
internal data class PairedKeyEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val kind: KeyKind,
    val fingerprintSha256: String,
    val pairedAt: Long,
    val locationLabel: String? = null,
)

/** One letter per kind. [blockScreenLines] holds a JSON array of strings (see [StringListJson]). */
@Entity(tableName = "letter", indices = [Index(value = ["kind"], unique = true)])
internal data class LetterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: LetterKind,
    val body: String,
    val createdAt: Long,
    val unlockOn: LocalDate,
    val openedAt: Long?,
    val blockScreenLines: String,
)

@Entity(tableName = "check_in")
internal data class CheckInEntity(
    @PrimaryKey val date: LocalDate,
    val checkedInAt: Long,
    val mood: CheckInMood,
    val note: String?,
)

@Entity(tableName = "unlock_event")
internal data class UnlockEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endsAt: Long,
    val source: UnlockSource,
)

@Entity(tableName = "emergency_request")
internal data class EmergencyRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val requestedAt: Long,
    val requestedElapsedRealtime: Long,
    val requestedBootCount: Int,
    val readyAt: Long,
    val cancelledAt: Long?,
    val consumedAt: Long?,
)

internal const val SINGLETON_ID = 1
