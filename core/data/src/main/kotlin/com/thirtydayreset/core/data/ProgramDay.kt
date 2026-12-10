package com.thirtydayreset.core.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Decides which program day a moment belongs to. Everything that asks "which day is it?"
 * (check-ins, days kept, day counter, reminders, widgets, emergency-unlock copy) must go through
 * [dateOf]. Don't call LocalDate.now() for program logic.
 */
object ProgramDay {
    /**
     * Local hour (0..23) at which a new program day starts.
     *
     * Decided 2026-12-07 (docs/product-spec.md, Q10): 4, so a check-in at 1 a.m. counts for the
     * evening before. Changing the rule is a one-line change here. Tests use explicit boundaries.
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
