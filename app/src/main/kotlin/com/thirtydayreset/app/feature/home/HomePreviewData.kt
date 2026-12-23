package com.thirtydayreset.app.feature.home

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.DayState
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode
import java.time.LocalDate

/** Sample state for previews and screenshot-style checks. Not used at runtime. */
internal object HomePreviewData {
    private val start: LocalDate = LocalDate.of(2027, 1, 2)

    private fun days(
        currentDay: Int,
        missed: Set<Int>,
        checkedIn: Boolean,
        finished: Boolean = false,
    ): List<DayState> =
        List(30) { index ->
            val day = index + 1
            when {
                finished && day in missed -> DayState.MISSED
                finished -> DayState.KEPT
                day > currentDay -> DayState.UPCOMING
                day == currentDay -> if (checkedIn) DayState.KEPT else DayState.TODAY
                day in missed -> DayState.MISSED
                else -> DayState.KEPT
            }
        }

    fun midReset(
        checkedIn: Boolean = false,
        missedYesterdayCard: Boolean = false,
        blockingPaused: Boolean = false,
        lock: LockStatus = LockStatus.Locked(appCount = 4, keyLocation = "kitchen drawer"),
    ): HomeUiState.Content {
        val missed = if (missedYesterdayCard) setOf(3, 17) else setOf(3, 11)
        val list = days(currentDay = 18, missed = missed, checkedIn = checkedIn)
        return HomeUiState.Content(
            phase = HomePhase.ACTIVE,
            today = start.plusDays(17),
            startDate = start,
            endDate = start.plusDays(29),
            lengthDays = 30,
            currentDay = 18,
            daysKept = list.count { it == DayState.KEPT },
            days = list,
            checkedInToday = checkedIn,
            isEvening = true,
            showMissedYesterday = missedYesterdayCard,
            blockingPaused = blockingPaused,
            lockStatus = lock,
            letter = LetterCardState.Sealed(opensOn = start.plusDays(29), daysUntil = 12),
            endedOn = null,
        )
    }

    fun dayOne(): HomeUiState.Content {
        val list = days(currentDay = 1, missed = emptySet(), checkedIn = false)
        return midReset().copy(
            today = start,
            currentDay = 1,
            daysKept = 0,
            days = list,
            lockStatus = LockStatus.Locked(appCount = 3, keyLocation = null),
            letter = LetterCardState.Sealed(opensOn = start.plusDays(29), daysUntil = 29),
        )
    }

    fun finished(): HomeUiState.Content {
        val list = days(currentDay = 30, missed = setOf(3, 11, 19), checkedIn = true, finished = true)
        return midReset().copy(
            phase = HomePhase.FINISHED,
            today = start.plusDays(31),
            currentDay = 30,
            daysKept = list.count { it == DayState.KEPT },
            days = list,
            letter = LetterCardState.ReadAgain(writtenOn = start),
        )
    }

    fun keptBlocking(): HomeUiState.Content = finished().copy(phase = HomePhase.KEPT_BLOCKING)

    fun ended(): HomeUiState.Content {
        val list = days(currentDay = 9, missed = setOf(3), checkedIn = false)
        return midReset().copy(
            phase = HomePhase.ENDED,
            today = start.plusDays(11),
            currentDay = 10,
            daysKept = list.count { it == DayState.KEPT },
            days = list.map { if (it == DayState.TODAY) DayState.MISSED else it },
            lockStatus = null,
            endedOn = start.plusDays(9),
            letter = LetterCardState.SealedUntil(opensOn = start.plusDays(29)),
        )
    }

    fun checkInSheet(
        mood: CheckInMood? = null,
        confirmation: CheckInConfirmation? = null,
    ) = HomeSheet.CheckIn(
        date = start.plusDays(17),
        dayNumber = 18,
        mood = mood,
        note = if (mood != null) "Walked instead of scrolling." else "",
        confirmation = confirmation,
    )

    fun dayDetail(
        state: DayState,
        canChange: Boolean = false,
        note: String? = null,
    ) = HomeSheet.DayDetail(
        date = start.plusDays(10),
        dayNumber = 11,
        state = state,
        mood = if (state == DayState.KEPT) CheckInMood.KEPT else null,
        checkedInAtMs = if (state == DayState.KEPT) 1_800_000_000_000L else null,
        note = note,
        canChange = canChange,
    )
}

@Preview(name = "Check-in sheet, empty, day", widthDp = 380)
@Composable
private fun CheckInSheetEmptyPreview() = SheetFrame(ThemeMode.Day) { CheckInSheetContent(HomePreviewData.checkInSheet(), {}) }

@Preview(name = "Check-in sheet, chosen, night", widthDp = 380)
@Composable
private fun CheckInSheetChosenPreview() =
    SheetFrame(ThemeMode.Night) { CheckInSheetContent(HomePreviewData.checkInSheet(mood = CheckInMood.MOSTLY), {}) }

@Preview(name = "Check-in confirmation, kept, day", widthDp = 380)
@Composable
private fun CheckInConfirmKeptPreview() =
    SheetFrame(ThemeMode.Day) {
        CheckInSheetContent(HomePreviewData.checkInSheet(CheckInMood.KEPT, CheckInConfirmation(CheckInMood.KEPT, 18, 15)), {})
    }

@Preview(name = "Check-in confirmation, mostly, night", widthDp = 380)
@Composable
private fun CheckInConfirmMostlyPreview() =
    SheetFrame(ThemeMode.Night) {
        CheckInSheetContent(HomePreviewData.checkInSheet(CheckInMood.MOSTLY, CheckInConfirmation(CheckInMood.MOSTLY, 18, 15)), {})
    }

@Preview(name = "Check-in confirmation, missed, night", widthDp = 380)
@Composable
private fun CheckInConfirmMissedPreview() =
    SheetFrame(ThemeMode.Night) {
        CheckInSheetContent(HomePreviewData.checkInSheet(CheckInMood.MISSED, CheckInConfirmation(CheckInMood.MISSED, 18, 14)), {})
    }

@Preview(name = "Day sheet, kept with note, day", widthDp = 380)
@Composable
private fun DayKeptPreview() =
    SheetFrame(ThemeMode.Day) {
        DayDetailSheetContent(HomePreviewData.dayDetail(DayState.KEPT, canChange = true, note = "Went to bed early."), {})
    }

@Preview(name = "Day sheet, missed read-only, night", widthDp = 380)
@Composable
private fun DayMissedPreview() = SheetFrame(ThemeMode.Night) { DayDetailSheetContent(HomePreviewData.dayDetail(DayState.MISSED), {}) }

@Preview(name = "Day sheet, today, night", widthDp = 380)
@Composable
private fun DayTodayPreview() =
    SheetFrame(ThemeMode.Night) { DayDetailSheetContent(HomePreviewData.dayDetail(DayState.TODAY, canChange = true), {}) }

@Preview(name = "Day sheet, future, day", widthDp = 380)
@Composable
private fun DayFuturePreview() = SheetFrame(ThemeMode.Day) { DayDetailSheetContent(HomePreviewData.dayDetail(DayState.UPCOMING), {}) }

@Composable
private fun SheetFrame(
    mode: ThemeMode,
    content: @Composable () -> Unit,
) = ResetTheme(mode) { Surface(color = ResetTheme.colors.sheetContainer, content = content) }
