package com.thirtydayreset.app.feature.letters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.DeviceZoneClock
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.ProgramDay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** One letter in full, read-only. */
internal sealed interface LetterUiState {
    data object Loading : LetterUiState

    /** No such letter, or it is still sealed: the screen leaves. */
    data object Unavailable : LetterUiState

    data class Content(
        val writtenOn: LocalDate,
        val body: String,
    ) : LetterUiState
}

internal class LetterViewModel(
    letters: LetterRepository,
    id: Long,
    clock: Clock,
) : ViewModel() {
    val state: StateFlow<LetterUiState> =
        letters
            .observeAll()
            .map { all ->
                val letter = all.firstOrNull { it.id == id }
                // The one place the text is let through: never before the letter's date.
                if (letter == null || ProgramDay.dateOf(clock.instant(), clock.zone).isBefore(letter.unlockOn)) {
                    LetterUiState.Unavailable
                } else {
                    LetterUiState.Content(ProgramDay.dateOf(Instant.ofEpochMilli(letter.createdAt), clock.zone), letter.body)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LetterUiState.Loading)

    init {
        viewModelScope.launch {
            if (state.first { it != LetterUiState.Loading } is LetterUiState.Content) letters.markOpened(id, clock.millis())
        }
    }

    companion object {
        fun factory(
            app: ResetApp,
            id: Long,
        ): ViewModelProvider.Factory = vmFactory { LetterViewModel(app.graph.data.letters, id, DeviceZoneClock()) }
    }
}
