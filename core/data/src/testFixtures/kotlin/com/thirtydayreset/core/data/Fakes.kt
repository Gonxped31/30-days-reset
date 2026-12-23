package com.thirtydayreset.core.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalDate

/** In-memory [ResetRepository] with the same rules as the Room implementation. */
class FakeResetRepository : ResetRepository {
    private val plan = MutableStateFlow<ResetPlan?>(null)
    private val endRequest = MutableStateFlow<EndRequest?>(null)

    override fun observePlan(): Flow<ResetPlan?> = plan

    override suspend fun getPlan(): ResetPlan? = plan.value

    override suspend fun startPlan(
        startDate: LocalDate,
        unlockMinutes: Int,
        lengthDays: Int,
    ) {
        require(unlockMinutes in ResetPlan.ALLOWED_UNLOCK_MINUTES) { "unlockMinutes must be 5, 15 or 30" }
        require(lengthDays > 0) { "lengthDays must be positive" }
        endRequest.value = null
        plan.value = ResetPlan(startDate, lengthDays, unlockMinutes, ResetStatus.ACTIVE, null)
    }

    override suspend fun setUnlockMinutes(minutes: Int) {
        require(minutes in ResetPlan.ALLOWED_UNLOCK_MINUTES) { "minutes must be 5, 15 or 30" }
        plan.update { it?.copy(unlockMinutes = minutes) }
    }

    override suspend fun markPaused() = transition(setOf(ResetStatus.ACTIVE), ResetStatus.PAUSED, null)

    override suspend fun markResumed() = transition(setOf(ResetStatus.PAUSED), ResetStatus.ACTIVE, null)

    override suspend fun markKeptBlocking() =
        transition(setOf(ResetStatus.ACTIVE, ResetStatus.PAUSED, ResetStatus.COMPLETED), ResetStatus.KEPT_BLOCKING, null)

    override suspend fun markCompleted(atMs: Long) = finish(ResetStatus.COMPLETED, atMs)

    override suspend fun markEnded(atMs: Long) = finish(ResetStatus.ENDED, atMs)

    override suspend fun requestEnd(
        requestedAtMs: Long,
        requestedElapsedRealtimeMs: Long,
        requestedBootCount: Int,
    ) {
        endRequest.value = EndRequest(requestedAtMs, requestedElapsedRealtimeMs, requestedBootCount)
    }

    override fun observeEndRequest(): Flow<EndRequest?> = endRequest

    override suspend fun cancelEnd() {
        endRequest.value = null
    }

    private fun finish(
        status: ResetStatus,
        atMs: Long,
    ) {
        transition(setOf(ResetStatus.ACTIVE, ResetStatus.PAUSED, ResetStatus.KEPT_BLOCKING), status, atMs)
        endRequest.value = null
    }

    private fun transition(
        from: Set<ResetStatus>,
        to: ResetStatus,
        endedAt: Long?,
    ) {
        plan.update { current ->
            if (current != null && current.status in from) {
                current.copy(status = to, endedAt = endedAt ?: current.endedAt)
            } else {
                current
            }
        }
    }
}

/** In-memory [BlockedAppRepository]. Apps are listed in the order they were added. */
class FakeBlockedAppRepository(
    private val clock: Clock = Clock.systemUTC(),
) : BlockedAppRepository {
    private val apps = MutableStateFlow<List<BlockedApp>>(emptyList())

    override fun observePackages(): Flow<Set<String>> = apps.map { list -> list.map { it.packageName }.toSet() }

    override fun observeApps(): Flow<List<BlockedApp>> = apps

    override suspend fun add(
        packageName: String,
        label: String,
    ) {
        require(packageName.isNotBlank()) { "packageName must not be blank" }
        apps.update { list ->
            if (list.any { it.packageName == packageName }) {
                list.map { if (it.packageName == packageName) it.copy(label = label) else it }
            } else {
                list + BlockedApp(packageName, label, clock.millis())
            }
        }
    }

    override suspend fun remove(packageName: String) {
        apps.update { list -> list.filterNot { it.packageName == packageName } }
    }
}

/** In-memory [KeyRepository]. */
class FakeKeyRepository(
    private val clock: Clock = Clock.systemUTC(),
) : KeyRepository {
    private val key = MutableStateFlow<PairedKey?>(null)

    override fun observeKey(): Flow<PairedKey?> = key

    override suspend fun getKey(): PairedKey? = key.value

    override suspend fun pair(
        kind: KeyKind,
        fingerprintSha256: String,
    ) {
        require(fingerprintSha256.isNotBlank()) { "fingerprint must not be blank" }
        key.value = PairedKey(kind, fingerprintSha256, clock.millis())
    }

    override suspend fun clear() {
        key.value = null
    }

    override suspend fun setLocationLabel(label: String?) {
        key.value = key.value?.copy(locationLabel = normalizeLocationLabel(label))
    }

    override suspend fun matches(fingerprint: String): Boolean = key.value?.fingerprintSha256.equals(fingerprint, ignoreCase = true)
}

/** In-memory [LetterRepository]. */
class FakeLetterRepository(
    private val clock: Clock = Clock.systemUTC(),
) : LetterRepository {
    // Newest first, so the first of a kind is the current letter.
    private val letters = MutableStateFlow<List<Letter>>(emptyList())
    private var nextId = 1L

    override suspend fun save(
        kind: LetterKind,
        body: String,
        unlockOn: LocalDate,
        blockScreenLines: List<String>,
    ): Long {
        val id = nextId++
        letters.update { listOf(Letter(id, kind, body, clock.millis(), unlockOn, null, blockScreenLines)) + it }
        return id
    }

    override suspend fun rewrite(
        id: Long,
        body: String,
        unlockOn: LocalDate,
        blockScreenLines: List<String>,
    ) = change(id) {
        it.copy(body = body, createdAt = clock.millis(), unlockOn = unlockOn, openedAt = null, blockScreenLines = blockScreenLines)
    }

    override fun observeAll(): Flow<List<Letter>> = letters

    override fun observe(kind: LetterKind): Flow<Letter?> = letters.map { all -> all.firstOrNull { it.kind == kind } }

    override suspend fun get(kind: LetterKind): Letter? = letters.value.firstOrNull { it.kind == kind }

    override suspend fun setBlockScreenLines(
        kind: LetterKind,
        lines: List<String>,
    ) = change(get(kind)?.id) { it.copy(blockScreenLines = lines) }

    override fun observeBlockScreenLines(): Flow<List<String>> = observe(LetterKind.DAY1).map { it?.blockScreenLines.orEmpty() }

    override suspend fun markOpened(
        kind: LetterKind,
        atMs: Long,
    ) = change(get(kind)?.id) { it.copy(openedAt = it.openedAt ?: atMs) }

    override suspend fun markOpened(
        id: Long,
        atMs: Long,
    ) = change(id) { it.copy(openedAt = it.openedAt ?: atMs) }

    private fun change(
        id: Long?,
        edit: (Letter) -> Letter,
    ) = letters.update { all -> all.map { if (it.id == id) edit(it) else it } }
}

/** In-memory [CheckInRepository]. */
class FakeCheckInRepository(
    private val clock: Clock = Clock.systemUTC(),
) : CheckInRepository {
    private val checkIns = MutableStateFlow<Map<LocalDate, CheckIn>>(emptyMap())

    override fun observeAll(): Flow<Map<LocalDate, CheckInMood>> = checkIns.map { map -> map.mapValues { it.value.mood } }

    override suspend fun checkIn(
        date: LocalDate,
        mood: CheckInMood,
        note: String?,
    ) {
        checkIns.update { it + (date to CheckIn(date, mood, note, clock.millis())) }
    }

    override suspend fun get(date: LocalDate): CheckIn? = checkIns.value[date]
}

/** In-memory [UnlockRepository]. */
class FakeUnlockRepository : UnlockRepository {
    private class Event(
        val startedAt: Long,
        val endsAt: Long,
        val source: UnlockSource,
    )

    private val events = MutableStateFlow<List<Event>>(emptyList())
    private val emergencies = MutableStateFlow<List<EmergencyRequest>>(emptyList())

    override fun observeUnlockedUntil(): Flow<Long?> =
        events.map { list ->
            // Latest start wins; ties go to the one recorded last (matches the database ordering).
            list
                .withIndex()
                .maxWithOrNull(compareBy({ it.value.startedAt }, { it.index }))
                ?.value
                ?.endsAt
        }

    override suspend fun startUnlock(
        startedAtMs: Long,
        endsAtMs: Long,
        source: UnlockSource,
    ) {
        require(endsAtMs > startedAtMs) { "an unlock window must end after it starts" }
        events.update { it + Event(startedAtMs, endsAtMs, source) }
    }

    override suspend fun endUnlock(atMs: Long) {
        events.update { list ->
            val latest =
                list.withIndex().maxWithOrNull(compareBy({ it.value.startedAt }, { it.index }))
                    ?: return@update list
            if (latest.value.endsAt <= atMs) return@update list
            list.mapIndexed { i, e ->
                if (i == latest.index) Event(e.startedAt, maxOf(e.startedAt, atMs), e.source) else e
            }
        }
    }

    override fun observeUnlockCount(): Flow<Int> = events.map { it.size }

    override suspend fun requestEmergency(
        requestedAtMs: Long,
        requestedElapsedRealtimeMs: Long,
        requestedBootCount: Int,
        readyAtMs: Long,
    ) {
        emergencies.update { list ->
            list.map { if (it.isOpen) it.copy(cancelledAtMs = requestedAtMs) else it } +
                EmergencyRequest(requestedAtMs, requestedElapsedRealtimeMs, requestedBootCount, readyAtMs, null, null)
        }
    }

    override fun observeEmergency(): Flow<EmergencyRequest?> = emergencies.map { it.lastOrNull() }

    override suspend fun cancelEmergency(atMs: Long) {
        emergencies.update { list -> list.map { if (it.isOpen) it.copy(cancelledAtMs = atMs) else it } }
    }

    override suspend fun consumeEmergency(atMs: Long) {
        emergencies.update { list -> list.map { if (it.isOpen) it.copy(consumedAtMs = atMs) else it } }
    }
}
