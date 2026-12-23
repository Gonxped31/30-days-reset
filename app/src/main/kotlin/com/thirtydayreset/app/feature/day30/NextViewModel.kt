package com.thirtydayreset.app.feature.day30

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.DeviceZoneClock
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.data.CheckInRepository
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ProgressCalculator
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.isRunning
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock

/** The cards of D30-04, in screen order. */
enum class NextChoice { NEW_RESET, KEEP_BLOCKING, BREAK }

sealed interface NextUiState {
    data object Loading : NextUiState

    /** A choice was saved, or the 30 days are not over: the screen leaves. */
    data object Closed : NextUiState

    data class Content(
        val daysKept: Int,
        val lengthDays: Int,
        val choices: List<NextChoice> = NextChoice.entries,
    ) : NextUiState
}

/** D30-04 "What's next?". Nothing changes until a choice is confirmed. */
class NextViewModel(
    private val reset: ResetRepository,
    private val checkIns: CheckInRepository,
    private val clock: Clock,
    access: Flow<Boolean> = flowOf(true),
) : ViewModel() {
    private val chosen = MutableStateFlow(false)

    val state: StateFlow<NextUiState> =
        combine(reset.observePlan(), checkIns.observeAll(), chosen, access) { plan, moods, done, hasAccess ->
            val today = ProgramDay.dateOf(clock.instant(), clock.zone)
            // While blocking is kept, only the 24 hour wait turns it off, so there is no break to offer.
            val settled = plan?.status == ResetStatus.ENDED || plan?.status == ResetStatus.KEPT_BLOCKING
            if (done || plan == null || settled || plan.isRunning(today)) {
                NextUiState.Closed
            } else {
                val progress = ProgressCalculator.compute(plan.startDate, moods, today, plan.lengthDays)
                // Without access there is no blocking to keep.
                val choices = NextChoice.entries.filter { hasAccess || it != NextChoice.KEEP_BLOCKING }
                NextUiState.Content(progress.daysKept, plan.lengthDays, choices)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NextUiState.Loading)

    /** A new reset starts only when its letter is sealed, so [NextChoice.NEW_RESET] saves nothing here. */
    fun choose(choice: NextChoice) {
        viewModelScope.launch {
            when (choice) {
                NextChoice.NEW_RESET -> return@launch
                NextChoice.KEEP_BLOCKING -> {
                    // A wait to end the reset would turn blocking off again a day later.
                    reset.cancelEnd()
                    reset.markKeptBlocking()
                }
                NextChoice.BREAK -> reset.markCompleted(clock.millis())
            }
            chosen.value = true
        }
    }

    companion object {
        fun factory(app: ResetApp): ViewModelProvider.Factory =
            vmFactory {
                val data = app.graph.data
                NextViewModel(data.reset, data.checkIns, DeviceZoneClock(), app.graph.access)
            }
    }
}
