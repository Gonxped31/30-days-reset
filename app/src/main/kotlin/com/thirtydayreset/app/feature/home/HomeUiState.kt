package com.thirtydayreset.app.feature.home

import com.thirtydayreset.app.R
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.DayState
import java.time.LocalDate

/** HM-01 Today. Dates are program days (see ProgramDay), never raw calendar dates. */
sealed interface HomeUiState {
    /** First frame, before the local database answered. Rendered as an empty page, no spinner. */
    data object Loading : HomeUiState

    /** Reading local data failed. The data itself is safe. */
    data object Error : HomeUiState

    data class Content(
        val phase: HomePhase,
        val today: LocalDate,
        val startDate: LocalDate,
        val endDate: LocalDate,
        val lengthDays: Int,
        /** 1..lengthDays. Stays at the last day once the reset is over. */
        val currentDay: Int,
        val daysKept: Int,
        val days: List<DayState>,
        val checkedInToday: Boolean,
        /** True from 18:00 local, picks "Sleep well" over "Nice". */
        val isEvening: Boolean,
        val showMissedYesterday: Boolean,
        val blockingPaused: Boolean,
        /** Null when the reset asks for no blocking: during a break and after an ended reset. */
        val lockStatus: LockStatus?,
        val letter: LetterCardState?,
        /** The day the reset was ended, for the ended banner. Null unless [phase] is [HomePhase.ENDED]. */
        val endedOn: LocalDate?,
        /**
         * When the program day changes, only while it still lags the phone's date (between midnight
         * and the day boundary, so [today] is yesterday on the phone's calendar). Null otherwise.
         */
        val dayChangesAtMs: Long? = null,
        /** PW-03: the one subscription banner to show, if any. */
        val subscriptionBanner: SubscriptionBanner? = null,
        val sheet: HomeSheet = HomeSheet.None,
    ) : HomeUiState {
        val isDayOne: Boolean get() = phase == HomePhase.ACTIVE && currentDay == 1 && daysKept == 0
    }
}

/** Which PW-03 banner Today shows. A payment problem outranks the rest. */
enum class SubscriptionBanner {
    /** Never subscribed, so there is nothing to resubscribe to: the paywall's trial button. */
    NOT_STARTED,

    /** The subscription ended: "Resubscribe". */
    ENDED,

    /** Play's grace period, blocking still on: "Fix payment". */
    PAYMENT_PROBLEM,

    /** Play's account hold, blocking off: "Fix payment". */
    ACCOUNT_HOLD,
}

enum class HomePhase {
    /** Days 1..30. */
    ACTIVE,

    /** The last day has passed. The calendar is frozen. */
    FINISHED,

    /** "Keep blocking, no counting": locked as during a reset, without days, check-ins or calendar. */
    KEPT_BLOCKING,

    /** The person ended the reset after the 24 hour wait. */
    ENDED,
}

/** What the status card shows. */
sealed interface LockStatus {
    data class Locked(
        val appCount: Int,
        /** Where the key is hidden, or null when the person did not say. */
        val keyLocation: String?,
    ) : LockStatus

    data class Unlocked(
        val untilMs: Long,
        val minutesLeft: Int,
    ) : LockStatus

    data class EmergencyWait(
        val hours: Int,
        val minutes: Int,
    ) : LockStatus

    data class EndWait(
        val hours: Int,
        val minutes: Int,
        /** Letters-only mode: nothing is blocked during the wait. */
        val blockingOff: Boolean = false,
        val keptBlocking: Boolean = false,
    ) : LockStatus {
        private val keepsBlocking get() = keptBlocking && !blockingOff

        val title: Int get() = if (keepsBlocking) R.string.hm01_status_end_title_kept else R.string.hm01_status_end_title

        /** What the snackbar says after the wait is cancelled. */
        val cancelledText: Int get() =
            if (keepsBlocking) R.string.hm01_snackbar_blocking_stays else R.string.hm01_snackbar_reset_continues
    }

    /** Letters-only mode: nothing is locked. */
    data object Paused : LockStatus
}

/** The letter card below the fold. Never carries the letter text. */
sealed interface LetterCardState {
    /** Active reset, letter still sealed. */
    data class Sealed(
        val opensOn: LocalDate,
        val daysUntil: Int,
    ) : LetterCardState

    /** Reset ended before the letter's date. It stays sealed until [opensOn]. */
    data class SealedUntil(
        val opensOn: LocalDate,
    ) : LetterCardState

    /** The letter's date has come. */
    data class ReadAgain(
        val writtenOn: LocalDate,
    ) : LetterCardState
}

/** The bottom sheet on top of Today, if any. */
sealed interface HomeSheet {
    data object None : HomeSheet

    /** HM-02. [date] is the program day being checked in (today, or yesterday when changing it). */
    data class CheckIn(
        val date: LocalDate,
        val dayNumber: Int,
        val mood: CheckInMood?,
        val note: String,
        val saving: Boolean = false,
        val confirmation: CheckInConfirmation? = null,
    ) : HomeSheet {
        val canSubmit: Boolean get() = mood != null && !saving && confirmation == null
    }

    /** HM-03. */
    data class DayDetail(
        val date: LocalDate,
        val dayNumber: Int,
        val state: DayState,
        val mood: CheckInMood?,
        val checkedInAtMs: Long?,
        val note: String?,
        /** Only today and yesterday, while the reset runs. */
        val canChange: Boolean,
    ) : HomeSheet
}

/** What the sheet shows after saving, before it closes by itself. */
data class CheckInConfirmation(
    val mood: CheckInMood,
    val dayNumber: Int,
    val daysKept: Int,
)

const val NOTE_MAX_LENGTH = 140

enum class MainTab { TODAY, FRIENDS, LETTERS, SETTINGS }

sealed interface HomeEvent {
    data object OpenCheckIn : HomeEvent

    /** "Change" on the checked-in row. */
    data object ChangeTodayCheckIn : HomeEvent

    data class OpenDay(
        val date: LocalDate,
    ) : HomeEvent

    /** "Change check-in" in the day sheet. */
    data class ChangeCheckIn(
        val date: LocalDate,
    ) : HomeEvent

    data class SelectMood(
        val mood: CheckInMood,
    ) : HomeEvent

    data class ChangeNote(
        val note: String,
    ) : HomeEvent

    data object SubmitCheckIn : HomeEvent

    data object DismissSheet : HomeEvent

    data object DismissMissedYesterday : HomeEvent

    data object LockNow : HomeEvent

    data object CancelEnd : HomeEvent

    data object Retry : HomeEvent

    /** Navigation, handled by the route. */
    data class OpenTab(
        val tab: MainTab,
    ) : HomeEvent

    data object TurnBlockingBackOn : HomeEvent

    data object OpenEmergencyWait : HomeEvent

    data object OpenLetter : HomeEvent

    /** After day 30: opens D30-04. */
    data object StartAnotherReset : HomeEvent

    /** After an ended reset, or while blocking is kept: straight to the new letter. */
    data object StartNewReset : HomeEvent

    /** PW-03 "Resubscribe": opens the paywall. Handled by the route. */
    data object Resubscribe : HomeEvent

    /** PW-03 "Fix payment": opens Google Play subscriptions. Handled by the route. */
    data object FixPayment : HomeEvent
}
