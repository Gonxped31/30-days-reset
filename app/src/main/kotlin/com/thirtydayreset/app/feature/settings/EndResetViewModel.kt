package com.thirtydayreset.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.R
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** ST-11: the confirm screen, and the waiting state once the 24 hours have started. */
internal sealed interface EndResetUiState {
    data object Loading : EndResetUiState

    /** [letterDate] is when the sealed letter opens, or null when there is none. */
    data class Confirm(
        val letterDate: LocalDate?,
        /** Letters-only mode: there is no blocking left for the wait to stop. */
        val blockingOff: Boolean = false,
        /** Blocking is kept after day 30: there are no 30 days left to end. */
        val keptBlocking: Boolean = false,
        /** The letter's date has passed, so it is no longer sealed. */
        val letterOpen: Boolean = false,
    ) : EndResetUiState {
        val body: Int get() =
            when {
                blockingOff && keptBlocking -> R.string.st11_body_off_kept
                blockingOff -> R.string.st11_body_off
                keptBlocking -> R.string.st11_body_kept
                else -> R.string.st11_body
            }
    }

    /** [endsAtMs] is when the wait is over by the wall clock. [day] is the day to carry on from. */
    data class Waiting(
        val remaining: WaitRemaining,
        val endsAtMs: Long,
        val day: Int,
        val blockingOff: Boolean = false,
        val keptBlocking: Boolean = false,
    ) : EndResetUiState {
        val label: Int get() =
            if (keptBlocking && !blockingOff) R.string.st11_waiting_label_kept else R.string.st11_waiting_label

        val body: Int get() = if (blockingOff) R.string.st11_waiting_body_off else R.string.st11_waiting_body

        /** Only the text of a running reset takes [day]. */
        val changedBody: Int get() =
            when {
                !keptBlocking -> R.string.st11_changed_body
                blockingOff -> R.string.st11_changed_body_kept_off
                else -> R.string.st11_changed_body_kept
            }
    }
}

internal sealed interface EndResetEffect {
    /** The wait was cancelled: go back and say "Your reset continues." */
    data object Cancelled : EndResetEffect
}

internal class EndResetViewModel(
    private val reset: ResetRepository,
    letters: LetterRepository,
    private val clock: SettingsClock,
    ticker: Flow<Unit>,
    private val zone: ZoneId = ZoneId.systemDefault(),
    access: Flow<Boolean> = flowOf(true),
) : ViewModel() {
    private val effectChannel = Channel<EndResetEffect>(Channel.BUFFERED)
    val effects: Flow<EndResetEffect> = effectChannel.receiveAsFlow()

    val state: StateFlow<EndResetUiState> =
        combine(
            reset.observeEndRequest(),
            letters.observe(LetterKind.DAY1),
            reset.observePlan(),
            ticker,
            access,
        ) { request, letter, plan, _, hasAccess ->
            val kept = plan?.status == ResetStatus.KEPT_BLOCKING
            if (request == null) {
                EndResetUiState.Confirm(
                    letter?.unlockOn,
                    blockingOff = !hasAccess,
                    keptBlocking = kept,
                    letterOpen = letter != null && !today().isBefore(letter.unlockOn),
                )
            } else {
                EndResetUiState.Waiting(
                    remaining = request.remaining(clock),
                    endsAtMs = CoolingOff.nominalReadyAtMs(request.toCoolingOff()),
                    day = plan?.let { dayNumber(it) } ?: 1,
                    blockingOff = !hasAccess,
                    keptBlocking = kept,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EndResetUiState.Loading)

    /** "Start the 24-hour wait". Blocking stays on until the wait is over. */
    fun onStart() {
        viewModelScope.launch { reset.requestEnd(clock.nowMs(), clock.elapsedMs(), clock.bootCount()) }
    }

    /** "Cancel and keep going". */
    fun onCancel() {
        viewModelScope.launch {
            reset.cancelEnd()
            effectChannel.send(EndResetEffect.Cancelled)
        }
    }

    private fun today() = ProgramDay.dateOf(Instant.ofEpochMilli(clock.nowMs()), zone)

    private fun dayNumber(plan: ResetPlan): Int =
        (ChronoUnit.DAYS.between(plan.startDate, today()).toInt() + 1).coerceIn(1, plan.lengthDays)
}
