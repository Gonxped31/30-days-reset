package com.thirtydayreset.app.reminders

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

/** When the daily check-in reminder fires next. Pure, so DST and time-zone cases are unit-tested. */
object ReminderSchedule {
    /** The next occurrence of [time] strictly after [now], in [now]'s zone. */
    fun nextTrigger(
        now: ZonedDateTime,
        time: LocalTime,
    ): ZonedDateTime {
        val today = ZonedDateTime.of(now.toLocalDate(), time, now.zone)
        return if (today.isAfter(now)) today else ZonedDateTime.of(now.toLocalDate().plusDays(1), time, now.zone)
    }

    fun delayUntilNext(
        now: ZonedDateTime,
        time: LocalTime,
    ): Duration = Duration.between(now, nextTrigger(now, time))
}
