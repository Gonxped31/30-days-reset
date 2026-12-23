package com.thirtydayreset.app.feature.block

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.feature.emergency.BootCountSource
import com.thirtydayreset.app.feature.emergency.ElapsedRealtimeSource
import com.thirtydayreset.app.feature.emergency.EmergencyStatus
import com.thirtydayreset.app.feature.emergency.HoursMinutes
import com.thirtydayreset.app.feature.emergency.emergencyStatus
import com.thirtydayreset.app.feature.emergency.ticker
import com.thirtydayreset.core.data.BlockedApp
import com.thirtydayreset.core.data.BlockedAppRepository
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.CheckInRepository
import com.thirtydayreset.core.data.DayState
import com.thirtydayreset.core.data.EmergencyRequest
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.core.data.KeyRepository
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.PairedKey
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ProgressCalculator
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.UnlockRepository
import com.thirtydayreset.core.data.UnlockSource
import com.thirtydayreset.core.data.UnlockWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import kotlin.random.Random

/** What the block activity shows: BL-01, BL-03 or BL-02. Emergency unlock (EM-01..03) is hosted by its own route. */
sealed interface BlockUiState {
    data object Loading : BlockUiState

    /** BL-01. */
    data class Locked(
        /** The blocked app's label for "{app} is locked"; null when it isn't known. */
        val appLabel: String?,
        val day: Int,
        val lengthDays: Int,
        val daysKept: Int,
        val days: List<DayState>,
        /** One line the person chose from their day-1 letter. Never the letter body. */
        val line: String?,
        val keyKind: KeyKind,
        /** Where the person says the key is hidden. */
        val location: String?,
        val nfcOn: Boolean,
        /** Counts wrong key reads: a change means "play the reject haptic". */
        val wrongKeyCount: Int,
        val showWrongKey: Boolean,
        /** A small "Back again?" card: the third block screen within ten minutes. */
        val repeatedOpen: Boolean,
        /** The mustard "Time's up. Locked again." chip. */
        val timesUp: Boolean,
        /** Set while an emergency wait is running. */
        val emergencyWait: HoursMinutes?,
        /** Blocking is kept after day 30: there is no day to count. */
        val keptBlocking: Boolean = false,
    ) : BlockUiState

    /** BL-03. [scanRequest] changes each time the scanner should open. */
    data class QrScan(
        val location: String?,
        val wrongCode: Boolean,
        val scanRequest: Int,
    ) : BlockUiState

    /** BL-02. */
    data class Unlocked(
        val source: UnlockSource,
        val durationMinutes: Int,
        val remainingMs: Long,
        val totalMs: Long,
        val endsAtMs: Long,
        /** Set only for a sticker unlock that came from a block screen: the primary button is "Open {app}". */
        val openAppLabel: String?,
    ) : BlockUiState
}

/** What the activity was opened for. Lives in the view model so it survives rotation. [blockedPackage] is only used to look up the app's label and icon. */
data class BlockHost(
    val blockedPackage: String? = null,
    /** EM-01..EM-03 are showing, over BL-01 or on their own. */
    val emergencyOpen: Boolean = false,
    /** Opened from Settings for the emergency flow: closing it leaves the activity instead of showing BL-01. */
    val emergencyOnly: Boolean = false,
)

sealed interface BlockEvent {
    /** The key card's "Scan code" (QR users). */
    data object ScanCode : BlockEvent

    /** BL-03's close button. */
    data object CloseScan : BlockEvent

    data object TurnOnNfc : BlockEvent

    /** BL-01 / BL-03 "Back to home screen". */
    data object BackToHome : BlockEvent

    data object OpenEmergency : BlockEvent

    /** BL-02 "Open {app}" or "Done". */
    data object Finish : BlockEvent
}

/**
 * Counts how often the block screen opens, in memory only (nothing about it is stored). The third
 * open inside [windowMs] is a "repeated open" (BL-01). It doesn't remember which app was blocked.
 */
class RepeatedOpenTracker(
    private val windowMs: Long = TEN_MINUTES_MS,
    private val threshold: Int = 3,
) {
    private val opens = ArrayDeque<Long>()

    /** Records an open at [nowMs]; true when this is a repeated one. */
    @Synchronized
    fun record(nowMs: Long): Boolean {
        opens.removeAll { it > nowMs || nowMs - it >= windowMs }
        opens.addLast(nowMs)
        return opens.size >= threshold
    }

    companion object {
        const val TEN_MINUTES_MS = 10L * 60_000L

        /** One tracker for the process, because the activity is recreated for every block. */
        val Shared = RepeatedOpenTracker()
    }
}

class BlockViewModel(
    private val reset: ResetRepository,
    private val keys: KeyRepository,
    letters: LetterRepository,
    checkIns: CheckInRepository,
    blockedApps: BlockedAppRepository,
    private val unlocks: UnlockRepository,
    private val clock: Clock,
    private val elapsed: ElapsedRealtimeSource,
    private val bootCount: BootCountSource,
    private val openTracker: RepeatedOpenTracker,
    private val random: Random = Random.Default,
    /** False in letters-only mode: no unlock window opens and the block screen closes. */
    private val access: StateFlow<Boolean> = MutableStateFlow(true),
) : ViewModel() {
    private data class Stored(
        val plan: ResetPlan?,
        val key: PairedKey?,
        val lines: List<String>,
        val checkIns: Map<LocalDate, CheckInMood>,
        val apps: List<BlockedApp>,
    )

    private data class ActiveUnlock(
        val startedAtMs: Long,
        val endsAtMs: Long,
        val source: UnlockSource,
        val blockedPackage: String?,
    )

    private data class Local(
        val lineSeed: Int = 0,
        val nfcOn: Boolean = true,
        val wrongKeyCount: Int = 0,
        val showWrongKey: Boolean = false,
        val repeatedOpen: Boolean = false,
        val timesUp: Boolean = false,
        val qrScan: Boolean = false,
        val qrWrong: Boolean = false,
        val scanRequest: Int = 0,
        val unlock: ActiveUnlock? = null,
    )

    private val local = MutableStateFlow(Local(lineSeed = random.nextInt()))
    private val hostState = MutableStateFlow(BlockHost())

    val host: StateFlow<BlockHost> = hostState

    /**
     * True when the activity should close because blocking is paused. The emergency flow opened from
     * Settings is not a block screen, so it stays.
     */
    val closeForPause: StateFlow<Boolean> =
        combine(access, hostState) { hasAccess, host -> !hasAccess && !host.emergencyOnly }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val state: StateFlow<BlockUiState> =
        combine(
            combine(
                reset.observePlan(),
                keys.observeKey(),
                letters.observeBlockScreenLines(),
                checkIns.observeAll(),
                blockedApps.observeApps(),
                ::Stored,
            ),
            unlocks.observeEmergency(),
            local,
            hostState,
            ticker(),
        ) { stored, emergency, local, host, _ -> build(stored, emergency, local, host) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BlockUiState.Loading)

    /**
     * The activity was started or got a new intent. A blocked app shows BL-01 again, even over BL-02
     * or BL-03, with a new line. [relocked] means the engine relocked an app that was in use when its
     * window ended. [emergencyOnly] (opened from Settings) goes straight to the emergency flow and
     * doesn't count as a block screen.
     */
    fun onLaunched(
        blockedPackage: String?,
        emergencyOnly: Boolean = false,
        relocked: Boolean = false,
    ) {
        val repeated = !emergencyOnly && openTracker.record(clock.millis())
        hostState.value = BlockHost(blockedPackage = blockedPackage, emergencyOpen = emergencyOnly, emergencyOnly = emergencyOnly)
        local.update {
            it.copy(
                lineSeed = random.nextInt(),
                showWrongKey = false,
                repeatedOpen = repeated,
                timesUp = relocked,
                qrScan = false,
                qrWrong = false,
                unlock = null,
            )
        }
    }

    /** EM-01..EM-03 were dismissed or cancelled. */
    fun onEmergencyClosed() {
        hostState.update { it.copy(emergencyOpen = false) }
    }

    fun onNfcStateChanged(enabled: Boolean) {
        local.update { it.copy(nfcOn = enabled) }
    }

    fun onEvent(event: BlockEvent) {
        when (event) {
            BlockEvent.ScanCode -> local.update { it.copy(qrScan = true, qrWrong = false, scanRequest = it.scanRequest + 1) }
            BlockEvent.CloseScan -> local.update { it.copy(qrScan = false, qrWrong = false) }
            // Handled by the host: they leave the screen or call into Android.
            BlockEvent.OpenEmergency -> hostState.update { it.copy(emergencyOpen = true) }
            BlockEvent.TurnOnNfc, BlockEvent.BackToHome, BlockEvent.Finish -> Unit
        }
    }

    /** The person presented a key. [fingerprintSha256Hex] is compared with the paired key and never kept or logged. */
    fun onKeyRead(fingerprintSha256Hex: String) {
        viewModelScope.launch {
            if (local.value.unlock != null) return@launch // a second read of the same tap
            if (!keys.matches(fingerprintSha256Hex)) {
                local.update {
                    if (it.qrScan) {
                        it.copy(qrWrong = true)
                    } else {
                        it.copy(showWrongKey = true, wrongKeyCount = it.wrongKeyCount + 1)
                    }
                }
                return@launch
            }
            val now = clock.millis()
            val minutes = reset.getPlan()?.unlockMinutes ?: UnlockWindow.DEFAULT_MINUTES
            val endsAt = UnlockWindow.endsAtMs(now, minutes)
            if (!access.value) return@launch // blocking is paused, there is nothing to unlock
            unlocks.startUnlock(now, endsAt, UnlockSource.KEY)
            showUnlocked(now, endsAt, UnlockSource.KEY)
        }
    }

    /** An emergency unlock window just started (see EmergencyRoute). Shows BL-02. */
    fun onEmergencyUnlocked(
        startedAtMs: Long,
        endsAtMs: Long,
    ) {
        hostState.update { it.copy(emergencyOpen = false) }
        showUnlocked(startedAtMs, endsAtMs, UnlockSource.EMERGENCY)
    }

    private fun showUnlocked(
        startedAtMs: Long,
        endsAtMs: Long,
        source: UnlockSource,
    ) {
        local.update {
            it.copy(
                qrScan = false,
                qrWrong = false,
                showWrongKey = false,
                unlock = ActiveUnlock(startedAtMs, endsAtMs, source, hostState.value.blockedPackage),
            )
        }
    }

    private fun build(
        stored: Stored,
        emergency: EmergencyRequest?,
        local: Local,
        host: BlockHost,
    ): BlockUiState {
        val now = clock.millis()
        val labelOf = { pkg: String? -> pkg?.let { p -> stored.apps.firstOrNull { it.packageName == p }?.label } }

        local.unlock?.let { unlock ->
            val totalMs = unlock.endsAtMs - unlock.startedAtMs
            return BlockUiState.Unlocked(
                source = unlock.source,
                durationMinutes = (totalMs / 60_000L).toInt(),
                remainingMs = UnlockWindow.remainingMs(unlock.endsAtMs, now),
                totalMs = totalMs,
                endsAtMs = unlock.endsAtMs,
                openAppLabel = if (unlock.source == UnlockSource.KEY) labelOf(unlock.blockedPackage) else null,
            )
        }
        if (local.qrScan) {
            return BlockUiState.QrScan(stored.key?.locationLabel, local.qrWrong, local.scanRequest)
        }

        val plan = stored.plan
        val progress =
            plan?.let {
                ProgressCalculator.compute(it.startDate, stored.checkIns, ProgramDay.dateOf(clock.instant(), clock.zone), it.lengthDays)
            }
        val wait =
            (emergencyStatus(emergency, now, elapsed.elapsedRealtimeMs(), bootCount.bootCount()) as? EmergencyStatus.Waiting)
                ?.let { HoursMinutes.ofRemainingMs(it.remainingMs) }
        return BlockUiState.Locked(
            appLabel = labelOf(host.blockedPackage),
            day = (progress?.currentDay ?: 1).coerceAtLeast(1),
            lengthDays = plan?.lengthDays ?: DEFAULT_LENGTH_DAYS,
            daysKept = progress?.daysKept ?: 0,
            days = progress?.days ?: List(DEFAULT_LENGTH_DAYS) { DayState.UPCOMING },
            line = stored.lines.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(local.lineSeed, it.size)] },
            keyKind = stored.key?.kind ?: KeyKind.NFC_TAG,
            location = stored.key?.locationLabel,
            nfcOn = local.nfcOn,
            wrongKeyCount = local.wrongKeyCount,
            showWrongKey = local.showWrongKey,
            repeatedOpen = local.repeatedOpen,
            timesUp = local.timesUp,
            emergencyWait = wait,
            keptBlocking = plan?.status == ResetStatus.KEPT_BLOCKING,
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val DEFAULT_LENGTH_DAYS = 30
    }
}
