package com.thirtydayreset.core.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Decides which program day a moment belongs to. Everything that asks "which day is it?"
 * (check-ins, streaks, day counter, reminders, widgets, emergency-unlock copy) must go through
 * [dateOf]. Don't call LocalDate.now() for program logic.
 */
object ProgramDay {
    /**
     * Local hour (0..23) at which a new program day starts.
     *
     * OPEN QUESTION (docs/product-spec.md, Q10): the approved design uses 4 (a check-in at
     * 1 a.m. counts for the evening before). The earlier spec used 0 (midnight). Changing the
     * rule is a one-line change here. Tests use explicit boundaries, so they keep passing.
     */
    const val DAY_BOUNDARY_HOUR: Int = 4

    fun dateOf(
        instant: Instant,
        zone: ZoneId,
        boundaryHour: Int = DAY_BOUNDARY_HOUR,
    ): LocalDate {
        require(boundaryHour in 0..23) { "boundaryHour must be 0..23, was $boundaryHour" }
        val local = instant.atZone(zone).toLocalDateTime()
        return if (local.hour < boundaryHour) local.toLocalDate().minusDays(1) else local.toLocalDate()
    }
}
