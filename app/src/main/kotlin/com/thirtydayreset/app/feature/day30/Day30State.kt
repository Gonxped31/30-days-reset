package com.thirtydayreset.app.feature.day30

import com.thirtydayreset.core.data.DayState
import java.time.LocalDate

/** The step of the Day 30 flow shown on its screen. */
enum class Day30Step { ARRIVAL, LETTER }

/**
 * Day 30 (D30-01 arrival, D30-02 letter). [body] is only filled while the letter step is on screen;
 * the recap never sees it, and nothing here is logged.
 */
sealed interface Day30UiState {
    data object Loading : Day30UiState

    /** No letter, or its date has not come: the screen leaves. */
    data object Unavailable : Day30UiState

    data class Content(
        val step: Day30Step,
        val writtenOn: LocalDate,
        val body: String?,
        val daysKept: Int,
        val lengthDays: Int,
    ) : Day30UiState
}

/** What the recap card shows: counts and the calendar. Deliberately has no field for any text of the letter. */
data class RecapData(
    val start: LocalDate,
    val end: LocalDate,
    val daysKept: Int,
    val lengthDays: Int,
    val days: List<DayState>,
)
