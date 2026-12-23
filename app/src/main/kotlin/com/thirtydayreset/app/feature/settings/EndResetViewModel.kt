package com.thirtydayreset.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetRepository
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
    ) : EndResetUiState

    /** [endsAtMs] is when the wait is over by the wall clock. [day] is the day to carry on from. */
    data class Waiting(
        val remaining: WaitRemaining,
        val endsAtMs: Long,
        val day: Int,
    ) : EndResetUiState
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
            if (request == null) {
                EndResetUiState.Confirm(letter?.unlockOn, blockingOff = !hasAccess)
            } else {
                EndResetUiState.Waiting(
                    remaining = request.remaining(clock),
                    endsAtMs = CoolingOff.nominalReadyAtMs(request.toCoolingOff()),
                    day = plan?.let { dayNumber(it) } ?: 1,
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

    private fun dayNumber(plan: ResetPlan): Int {
        val today = ProgramDay.dateOf(Instant.ofEpochMilli(clock.nowMs()), zone)
        return (ChronoUnit.DAYS.between(plan.startDate, today).toInt() + 1).coerceIn(1, plan.lengthDays)
    }
}
