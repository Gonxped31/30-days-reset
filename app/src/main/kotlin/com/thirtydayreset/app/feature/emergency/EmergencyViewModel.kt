package com.thirtydayreset.app.feature.emergency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.CheckInRepository
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.EmergencyRequest
import com.thirtydayreset.core.data.KeyRepository
import com.thirtydayreset.core.data.PairedKey
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ProgressCalculator
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.UnlockRepository
import com.thirtydayreset.core.data.UnlockSource
import com.thirtydayreset.core.data.UnlockWindow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** EM-01 Intro, EM-02 Waiting and EM-03 Ready, chosen from the stored request and the clocks. */
sealed interface EmergencyUiState {
    data object Loading : EmergencyUiState

    /** EM-01. No open request. */
    data class Intro(
        val unlockMinutes: Int,
    ) : EmergencyUiState

    /** EM-02. [readyAtMs] is when the wait ends by the clocks right now. */
    data class Waiting(
        val remainingHours: Int,
        val remainingMinutes: Int,
        val readyAtMs: Long,
        val unlockMinutes: Int,
        val day: Int,
        val location: String?,
        /** Blocking is kept after day 30: there is no day to mention. */
        val keptBlocking: Boolean = false,
    ) : EmergencyUiState

    /** EM-03. */
    data class Ready(
        val unlockMinutes: Int,
    ) : EmergencyUiState
}

sealed interface EmergencyEvent {
    /** EM-01 "Start the 24-hour wait". */
    data object StartWait : EmergencyEvent

    /** EM-01 "Not now", EM-02 "Keep waiting", EM-03 "Save it for later": close and keep everything as it is. */
    data object Dismiss : EmergencyEvent

    /** EM-02 "Cancel the request". */
    data object CancelRequest : EmergencyEvent

    /** EM-03 "Unlock for {duration}". */
    data object UnlockNow : EmergencyEvent
}

/** One-off results the host reacts to. */
sealed interface EmergencyEffect {
    data object Dismissed : EmergencyEffect

    data object Cancelled : EmergencyEffect

    /** The unlock window is recorded (source emergency). The host shows BL-02. */
    data class Unlocked(
        val startedAtMs: Long,
        val endsAtMs: Long,
    ) : EmergencyEffect
}

class EmergencyViewModel(
    private val unlocks: UnlockRepository,
    private val reset: ResetRepository,
    keys: KeyRepository,
    checkIns: CheckInRepository,
    private val clock: Clock,
    private val elapsed: ElapsedRealtimeSource,
    private val bootCount: BootCountSource,
    /** False in letters-only mode: a ready request is kept, but no window opens. */
    private val access: StateFlow<Boolean> = MutableStateFlow(true),
) : ViewModel() {
    private data class Inputs(
        val plan: ResetPlan?,
        val key: PairedKey?,
        val checkIns: Map<LocalDate, CheckInMood>,
    )

    private val effects = Channel<EmergencyEffect>(Channel.BUFFERED)
    val effect: Flow<EmergencyEffect> = effects.receiveAsFlow()

    val state: StateFlow<EmergencyUiState> =
        combine(
            unlocks.observeEmergency(),
            combine(reset.observePlan(), keys.observeKey(), checkIns.observeAll(), ::Inputs),
            ticker(),
        ) { request, context, _ -> toUiState(request, context) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), EmergencyUiState.Loading)

    fun onEvent(event: EmergencyEvent) {
        when (event) {
            EmergencyEvent.StartWait -> startWait()
            EmergencyEvent.Dismiss -> effects.trySend(EmergencyEffect.Dismissed)
            EmergencyEvent.CancelRequest -> cancel()
            EmergencyEvent.UnlockNow -> unlockNow()
        }
    }

    private fun toUiState(
        request: EmergencyRequest?,
        context: Inputs,
    ): EmergencyUiState {
        val now = clock.millis()
        val minutes = context.plan?.unlockMinutes ?: UnlockWindow.DEFAULT_MINUTES
        return when (val status = emergencyStatus(request, now, elapsed.elapsedRealtimeMs(), bootCount.bootCount())) {
            EmergencyStatus.None -> EmergencyUiState.Intro(minutes)
            EmergencyStatus.Ready -> EmergencyUiState.Ready(minutes)
            is EmergencyStatus.Waiting -> {
                val left = HoursMinutes.ofRemainingMs(status.remainingMs)
                EmergencyUiState.Waiting(
                    remainingHours = left.hours,
                    remainingMinutes = left.minutes,
                    readyAtMs = now + status.remainingMs,
                    unlockMinutes = minutes,
                    day = currentDay(context),
                    location = context.key?.locationLabel,
                    keptBlocking = context.plan?.status == ResetStatus.KEPT_BLOCKING,
                )
            }
        }
    }

    private fun currentDay(context: Inputs): Int {
        val plan = context.plan ?: return 1
        val today = ProgramDay.dateOf(clock.instant(), clock.zone)
        val progress = ProgressCalculator.compute(plan.startDate, context.checkIns, today, plan.lengthDays)
        return progress.currentDay.coerceAtLeast(1)
    }

    private fun startWait() {
        viewModelScope.launch {
            // A second tap, or a request that already exists, must not restart the wait.
            if (unlocks.observeEmergency().first()?.isOpen == true) return@launch
            val now = clock.millis()
            val request =
                CoolingOff.Request(
                    requestedAtMs = now,
                    requestedElapsedMs = elapsed.elapsedRealtimeMs(),
                    requestedBootCount = bootCount.bootCount(),
                )
            unlocks.requestEmergency(
                requestedAtMs = request.requestedAtMs,
                requestedElapsedRealtimeMs = request.requestedElapsedMs,
                requestedBootCount = request.requestedBootCount,
                readyAtMs = CoolingOff.nominalReadyAtMs(request),
            )
        }
    }

    private fun cancel() {
        viewModelScope.launch {
            unlocks.cancelEmergency(clock.millis())
            effects.send(EmergencyEffect.Cancelled)
        }
    }

    private fun unlockNow() {
        viewModelScope.launch {
            val request = unlocks.observeEmergency().first()
            val now = clock.millis()
            val status = emergencyStatus(request, now, elapsed.elapsedRealtimeMs(), bootCount.bootCount())
            if (status != EmergencyStatus.Ready || !access.value) {
                // Not ready (clock moved), already used, or blocking is paused and there is nothing to
                // unlock. Close; opening it again shows the truth.
                effects.send(EmergencyEffect.Dismissed)
                return@launch
            }
            val minutes = reset.getPlan()?.unlockMinutes ?: UnlockWindow.DEFAULT_MINUTES
            val endsAt = UnlockWindow.endsAtMs(now, minutes)
            // Open the window first: if something fails in between, the person keeps their ready unlock.
            unlocks.startUnlock(now, endsAt, UnlockSource.EMERGENCY)
            unlocks.consumeEmergency(now)
            effects.send(EmergencyEffect.Unlocked(startedAtMs = now, endsAtMs = endsAt))
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
