package com.thirtydayreset.app.feature.letters

import com.thirtydayreset.app.feature.home.MainTab
import java.time.LocalDate

/**
 * LT-01 Letters. The sealed state never carries the letter text, so nothing in it can leak the body.
 * The text only reaches the state once the letter's date has come, and then only as a short preview.
 */
sealed interface LettersUiState {
    data object Loading : LettersUiState

    data class Content(
        val letter: LetterSection?,
        /** The line shown on the block screen, or null when there is none. */
        val line: String?,
        val blockingPaused: Boolean,
        val sheet: LettersSheet = LettersSheet.None,
        /** Letters from earlier resets, newest first. */
        val earlier: List<LetterSection> = emptyList(),
    ) : LettersUiState
}

sealed interface LetterSection {
    data class Sealed(
        val opensOn: LocalDate,
        val daysUntil: Int,
    ) : LetterSection

    /** After day 30: always readable. [preview] is the first lines only. */
    data class Readable(
        val writtenOn: LocalDate,
        val preview: String,
    ) : LetterSection
}

sealed interface LettersSheet {
    data object None : LettersSheet

    /** "Sealed until day 30. It'll be worth the wait." */
    data object SealedInfo : LettersSheet

    data class ChangeLine(
        val draft: String,
        val canSave: Boolean,
        val saving: Boolean = false,
    ) : LettersSheet
}

const val LINE_MAX_LENGTH = 120

sealed interface LettersEvent {
    data object OpenSealedInfo : LettersEvent

    data object OpenChangeLine : LettersEvent

    data class ChangeLineText(
        val text: String,
    ) : LettersEvent

    data object SaveLine : LettersEvent

    data object DismissSheet : LettersEvent

    /** Navigation, handled by the route. */
    data class OpenTab(
        val tab: MainTab,
    ) : LettersEvent

    data object TurnBlockingBackOn : LettersEvent
}
