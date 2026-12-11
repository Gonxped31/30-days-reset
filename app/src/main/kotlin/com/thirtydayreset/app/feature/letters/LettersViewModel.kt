package com.thirtydayreset.app.feature.letters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.BlockingStatus
import com.thirtydayreset.app.feature.home.DeviceZoneClock
import com.thirtydayreset.app.feature.home.asStatus
import com.thirtydayreset.app.feature.home.minuteTicks
import com.thirtydayreset.core.data.Letter
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * State and actions for LT-01. The day-1 letter is sealed until its `unlockOn` date: before that the
 * state holds a date and a day count, never text. Letter text is never logged.
 */
class LettersViewModel(
    private val reset: ResetRepository,
    private val letters: LetterRepository,
    private val blocking: BlockingStatus,
    private val clock: Clock,
    ticks: Flow<Unit> = minuteTicks(),
) : ViewModel() {
    private val sheet = MutableStateFlow<LettersSheet>(LettersSheet.None)
    private val resumes = MutableStateFlow(0)
    private var lastLine: String? = null

    private val pulse: Flow<Unit> = combine(ticks.onStart { emit(Unit) }, resumes) { _, _ -> }

    val state: StateFlow<LettersUiState> =
        combine(reset.observePlan(), letters.observe(LetterKind.DAY1), pulse, sheet) { plan, letter, _, currentSheet ->
            val now = clock.instant()
            val zone = clock.zone
            val line = letter?.blockScreenLines?.firstOrNull()
            lastLine = line
            LettersUiState.Content(
                letter = letter?.let { section(it, now, zone) },
                line = line,
                blockingPaused = plan?.status == ResetStatus.ACTIVE && !blocking.isOn(),
                sheet = currentSheet,
            ) as LettersUiState
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LettersUiState.Loading)

    /** Call from ON_RESUME: the Accessibility service can be turned off while the app is away. */
    fun onResume() {
        resumes.update { it + 1 }
    }

    fun onEvent(event: LettersEvent) {
        when (event) {
            LettersEvent.OpenSealedInfo -> sheet.value = LettersSheet.SealedInfo
            LettersEvent.OpenChangeLine -> {
                val draft = lastLine.orEmpty()
                sheet.value = LettersSheet.ChangeLine(draft = draft, canSave = false)
            }
            is LettersEvent.ChangeLineText -> {
                val text = event.text.take(LINE_MAX_LENGTH)
                sheet.update { current ->
                    if (current is LettersSheet.ChangeLine && !current.saving) {
                        current.copy(draft = text, canSave = text.isNotBlank() && text.trim() != lastLine)
                    } else {
                        current
                    }
                }
            }
            LettersEvent.SaveLine -> saveLine()
            LettersEvent.DismissSheet -> sheet.value = LettersSheet.None
            is LettersEvent.OpenTab, LettersEvent.TurnBlockingBackOn -> Unit
        }
    }

    private fun saveLine() {
        val current = sheet.value as? LettersSheet.ChangeLine ?: return
        val line = current.draft.trim()
        if (!current.canSave || line.isEmpty() || current.saving) return
        sheet.value = current.copy(saving = true)
        viewModelScope.launch {
            val letter = letters.get(LetterKind.DAY1)
            if (letter != null) {
                // The letter is read only to write it back unchanged next to the new line. Its body is
                // never shown, copied into state or logged here.
                letters.save(LetterKind.DAY1, letter.body, letter.unlockOn, listOf(line))
            }
            sheet.value = LettersSheet.None
        }
    }

    private fun section(
        letter: Letter,
        now: Instant,
        zone: ZoneId,
    ): LetterSection {
        val today = ProgramDay.dateOf(now, zone)
        return if (today.isBefore(letter.unlockOn)) {
            LetterSection.Sealed(letter.unlockOn, ChronoUnit.DAYS.between(today, letter.unlockOn).toInt())
        } else {
            LetterSection.Readable(ProgramDay.dateOf(Instant.ofEpochMilli(letter.createdAt), zone), previewOf(letter.body))
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val PREVIEW_LINES = 3
        private const val PREVIEW_MAX_CHARS = 240

        /** The first few non-empty lines, for the preview card. */
        internal fun previewOf(body: String): String =
            body
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(PREVIEW_LINES)
                .joinToString("\n")
                .take(PREVIEW_MAX_CHARS)

        fun factory(app: ResetApp): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val graph = app.graph
                    LettersViewModel(
                        reset = graph.data.reset,
                        letters = graph.data.letters,
                        blocking = graph.blockingEngine.asStatus(),
                        clock = DeviceZoneClock(),
                    )
                }
            }
    }
}
