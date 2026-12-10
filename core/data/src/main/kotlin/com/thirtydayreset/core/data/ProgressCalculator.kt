package com.thirtydayreset.core.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How the person answered "How did today go?". */
enum class CheckInMood { KEPT, MOSTLY, MISSED }

/** One cell of the 30-day calendar. */
enum class DayState { KEPT, MISSED, TODAY, UPCOMING }

data class Progress(
    val lengthDays: Int,
    /** 1..lengthDays while the reset runs, 0 before it starts. Stays at lengthDays afterwards. */
    val currentDay: Int,
    /** The main number. There is no streak or consecutive-run counter, and a missed day resets nothing. */
    val daysKept: Int,
    val daysMissed: Int,
    val days: List<DayState>,
    val checkedInToday: Boolean,
    val missedYesterday: Boolean,
    /** True once the last day has passed. */
    val finished: Boolean,
)

/**
 * Pure progress logic (docs/product-spec.md, Q1). Dates are program days: build them with
 * [ProgramDay.dateOf] so the 4 a.m. boundary applies. A day counts as kept when the person checked
 * in "Kept it" or "Mostly" (docs/design/screens.md). A past day without a check-in is missed.
 * Check-ins outside the reset's range are ignored.
 */
object ProgressCalculator {
    fun compute(
        startDate: LocalDate,
        checkIns: Map<LocalDate, CheckInMood>,
        today: LocalDate,
        lengthDays: Int = 30,
    ): Progress {
        require(lengthDays > 0) { "lengthDays must be positive, was $lengthDays" }
        val offset = ChronoUnit.DAYS.between(startDate, today).toInt()

        val days =
            List(lengthDays) { index ->
                val mood = checkIns[startDate.plusDays(index.toLong())]
                val kept = mood == CheckInMood.KEPT || mood == CheckInMood.MOSTLY
                when {
                    index > offset -> DayState.UPCOMING
                    kept -> DayState.KEPT
                    index < offset || mood == CheckInMood.MISSED -> DayState.MISSED
                    else -> DayState.TODAY
                }
            }

        val yesterdayIndex = offset - 1
        return Progress(
            lengthDays = lengthDays,
            currentDay = (offset + 1).coerceIn(0, lengthDays),
            daysKept = days.count { it == DayState.KEPT },
            daysMissed = days.count { it == DayState.MISSED },
            days = days,
            checkedInToday = checkIns.containsKey(today) && offset in 0 until lengthDays,
            missedYesterday = yesterdayIndex in 0 until lengthDays && days[yesterdayIndex] == DayState.MISSED,
            finished = offset >= lengthDays,
        )
    }
}
