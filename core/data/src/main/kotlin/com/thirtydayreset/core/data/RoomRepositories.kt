package com.thirtydayreset.core.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

internal class RoomResetRepository(
    private val dao: ResetPlanDao,
) : ResetRepository {
    override fun observePlan(): Flow<ResetPlan?> = dao.observeLatest().map { it?.toModel() }

    override suspend fun getPlan(): ResetPlan? = dao.getLatest()?.toModel()

    override suspend fun startPlan(
        startDate: LocalDate,
        unlockMinutes: Int,
        lengthDays: Int,
    ) {
        require(unlockMinutes in ResetPlan.ALLOWED_UNLOCK_MINUTES) { "unlockMinutes must be 5, 15 or 30" }
        require(lengthDays > 0) { "lengthDays must be positive" }
        dao.clearEndRequest()
        dao.insert(
            ResetPlanEntity(
                startDate = startDate,
                lengthDays = lengthDays,
                unlockMinutes = unlockMinutes,
                status = ResetStatus.ACTIVE,
                endedAt = null,
            ),
        )
    }

    override suspend fun setUnlockMinutes(minutes: Int) {
        require(minutes in ResetPlan.ALLOWED_UNLOCK_MINUTES) { "minutes must be 5, 15 or 30" }
        dao.updateUnlockMinutes(minutes)
    }

    override suspend fun markPaused() = dao.pause()

    override suspend fun markResumed() = dao.resume()

    override suspend fun markKeptBlocking() = dao.keepBlocking()

    override suspend fun markCompleted(atMs: Long) = dao.finishAndClearEnd(ResetStatus.COMPLETED, atMs)

    override suspend fun markEnded(atMs: Long) = dao.finishAndClearEnd(ResetStatus.ENDED, atMs)

    override suspend fun requestEnd(
        requestedAtMs: Long,
        requestedElapsedRealtimeMs: Long,
        requestedBootCount: Int,
    ) = dao.upsertEndRequest(
        EndRequestEntity(
            requestedAt = requestedAtMs,
            requestedElapsedRealtime = requestedElapsedRealtimeMs,
            requestedBootCount = requestedBootCount,
        ),
    )

    override fun observeEndRequest(): Flow<EndRequest?> = dao.observeEndRequest().map { it?.toModel() }

    override suspend fun cancelEnd() = dao.clearEndRequest()
}

internal class RoomBlockedAppRepository(
    private val dao: BlockedAppDao,
    private val clock: Clock,
) : BlockedAppRepository {
    override fun observePackages(): Flow<Set<String>> = dao.observePackages().map { it.toSet() }

    override fun observeApps(): Flow<List<BlockedApp>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun add(
        packageName: String,
        label: String,
    ) {
        require(packageName.isNotBlank()) { "packageName must not be blank" }
        dao.add(BlockedAppEntity(packageName, label, clock.millis()))
    }

    override suspend fun remove(packageName: String) = dao.delete(packageName)
}

internal class RoomKeyRepository(
    private val dao: PairedKeyDao,
    private val clock: Clock,
) : KeyRepository {
    override fun observeKey(): Flow<PairedKey?> = dao.observe().map { it?.toModel() }

    override suspend fun getKey(): PairedKey? = dao.get()?.toModel()

    override suspend fun pair(
        kind: KeyKind,
        fingerprintSha256: String,
    ) {
        require(fingerprintSha256.isNotBlank()) { "fingerprint must not be blank" }
        dao.upsert(PairedKeyEntity(kind = kind, fingerprintSha256 = fingerprintSha256, pairedAt = clock.millis()))
    }

    override suspend fun clear() = dao.clear()

    override suspend fun setLocationLabel(label: String?) = dao.setLocationLabel(normalizeLocationLabel(label))

    override suspend fun matches(fingerprint: String): Boolean {
        val key = dao.get() ?: return false
        return fingerprintsMatch(key.fingerprintSha256, fingerprint)
    }
}

internal class RoomLetterRepository(
    private val dao: LetterDao,
    private val clock: Clock,
) : LetterRepository {
    override suspend fun save(
        kind: LetterKind,
        body: String,
        unlockOn: LocalDate,
        blockScreenLines: List<String>,
    ) = dao.insert(
        LetterEntity(
            kind = kind,
            body = body,
            createdAt = clock.millis(),
            unlockOn = unlockOn,
            openedAt = null,
            blockScreenLines = StringListJson.encode(blockScreenLines),
        ),
    )

    override suspend fun rewrite(
        id: Long,
        body: String,
        unlockOn: LocalDate,
        blockScreenLines: List<String>,
    ) = dao.rewrite(id, body, clock.millis(), unlockOn, StringListJson.encode(blockScreenLines))

    override fun observeAll(): Flow<List<Letter>> = dao.observeAll().map { letters -> letters.map { it.toModel() } }

    override fun observe(kind: LetterKind): Flow<Letter?> = dao.observe(kind).map { it?.toModel() }

    override suspend fun get(kind: LetterKind): Letter? = dao.get(kind)?.toModel()

    override suspend fun setBlockScreenLines(
        kind: LetterKind,
        lines: List<String>,
    ) = dao.setBlockScreenLines(kind, StringListJson.encode(lines))

    override fun observeBlockScreenLines(): Flow<List<String>> =
        dao.observeDay1BlockScreenLines().map { json -> json?.let(StringListJson::decode).orEmpty() }

    override suspend fun markOpened(
        kind: LetterKind,
        atMs: Long,
    ) = dao.markOpened(kind, atMs)

    override suspend fun markOpened(
        id: Long,
        atMs: Long,
    ) = dao.markOpenedById(id, atMs)
}

internal class RoomCheckInRepository(
    private val dao: CheckInDao,
    private val clock: Clock,
) : CheckInRepository {
    override fun observeAll(): Flow<Map<LocalDate, CheckInMood>> = dao.observeAll().map { rows -> rows.associate { it.date to it.mood } }

    override suspend fun checkIn(
        date: LocalDate,
        mood: CheckInMood,
        note: String?,
    ) = dao.upsert(CheckInEntity(date = date, checkedInAt = clock.millis(), mood = mood, note = note))

    override suspend fun get(date: LocalDate): CheckIn? = dao.get(date)?.toModel()
}

internal class RoomUnlockRepository(
    private val dao: UnlockDao,
) : UnlockRepository {
    override fun observeUnlockedUntil(): Flow<Long?> = dao.observeLatestEndsAt()

    override suspend fun startUnlock(
        startedAtMs: Long,
        endsAtMs: Long,
        source: UnlockSource,
    ) {
        require(endsAtMs > startedAtMs) { "an unlock window must end after it starts" }
        dao.insertEvent(UnlockEventEntity(startedAt = startedAtMs, endsAt = endsAtMs, source = source))
    }

    override suspend fun endUnlock(atMs: Long) = dao.endLatest(atMs)

    override fun observeUnlockCount(): Flow<Int> = dao.observeCount()

    override suspend fun requestEmergency(
        requestedAtMs: Long,
        requestedElapsedRealtimeMs: Long,
        requestedBootCount: Int,
        readyAtMs: Long,
    ) = dao.replaceEmergency(
        EmergencyRequestEntity(
            requestedAt = requestedAtMs,
            requestedElapsedRealtime = requestedElapsedRealtimeMs,
            requestedBootCount = requestedBootCount,
            readyAt = readyAtMs,
            cancelledAt = null,
            consumedAt = null,
        ),
    )

    override fun observeEmergency(): Flow<EmergencyRequest?> = dao.observeLatestEmergency().map { it?.toModel() }

    override suspend fun cancelEmergency(atMs: Long) = dao.cancelOpen(atMs)

    override suspend fun consumeEmergency(atMs: Long) = dao.consumeOpen(atMs)
}
