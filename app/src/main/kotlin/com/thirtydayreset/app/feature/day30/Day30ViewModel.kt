package com.thirtydayreset.app.feature.day30

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.DeviceZoneClock
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.data.CheckInRepository
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ProgressCalculator
import com.thirtydayreset.core.data.ResetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant

/** Day 30: the letter becomes readable on its date. Opening it records the first open time. */
class Day30ViewModel(
    private val reset: ResetRepository,
    private val letters: LetterRepository,
    private val checkIns: CheckInRepository,
    private val clock: Clock,
) : ViewModel() {
    private val step = MutableStateFlow(Day30Step.ARRIVAL)

    val state: StateFlow<Day30UiState> =
        combine(reset.observePlan(), letters.observe(LetterKind.DAY1), checkIns.observeAll(), step) { plan, letter, moods, current ->
            val today = ProgramDay.dateOf(clock.instant(), clock.zone)
            if (plan == null || letter == null || today.isBefore(letter.unlockOn)) {
                Day30UiState.Unavailable
            } else {
                val progress = ProgressCalculator.compute(plan.startDate, moods, today, plan.lengthDays)
                Day30UiState.Content(
                    step = current,
                    writtenOn = ProgramDay.dateOf(Instant.ofEpochMilli(letter.createdAt), clock.zone),
                    body = letter.body.takeIf { current == Day30Step.LETTER },
                    daysKept = progress.daysKept,
                    lengthDays = plan.lengthDays,
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), Day30UiState.Loading)

    fun openLetter() {
        step.value = Day30Step.LETTER
        viewModelScope.launch { letters.markOpened(LetterKind.DAY1, clock.millis()) }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(app: ResetApp): ViewModelProvider.Factory =
            vmFactory {
                val data = app.graph.data
                Day30ViewModel(data.reset, data.letters, data.checkIns, DeviceZoneClock())
            }
    }
}

/** Builds the recap card's data from the same progress logic as the Today calendar. */
class RecapViewModel(
    private val reset: ResetRepository,
    private val checkIns: CheckInRepository,
    private val clock: Clock,
) : ViewModel() {
    val data: StateFlow<RecapData?> =
        combine(reset.observePlan(), checkIns.observeAll()) { plan, moods ->
            plan?.let {
                val today = ProgramDay.dateOf(clock.instant(), clock.zone)
                val progress = ProgressCalculator.compute(it.startDate, moods, today, it.lengthDays)
                RecapData(it.startDate, it.startDate.plusDays(it.lengthDays - 1L), progress.daysKept, it.lengthDays, progress.days)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(app: ResetApp): ViewModelProvider.Factory =
            vmFactory {
                val data = app.graph.data
                RecapViewModel(data.reset, data.checkIns, DeviceZoneClock())
            }
    }
}
