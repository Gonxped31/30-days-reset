package com.thirtydayreset.app.reminders

import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class ReminderScheduleTest {
    private val toronto = ZoneId.of("America/Toronto")
    private val nine = LocalTime.of(21, 0)

    private fun at(text: String) = ZonedDateTime.parse("$text[America/Toronto]")

    @Test
    fun `before the reminder time it fires today`() {
        assertEquals(at("2027-01-10T21:00:00-05:00"), ReminderSchedule.nextTrigger(at("2027-01-10T18:00:00-05:00"), nine))
    }

    @Test
    fun `at or after the reminder time it fires tomorrow`() {
        assertEquals(at("2027-01-11T21:00:00-05:00"), ReminderSchedule.nextTrigger(at("2027-01-10T21:00:00-05:00"), nine))
        assertEquals(at("2027-01-11T21:00:00-05:00"), ReminderSchedule.nextTrigger(at("2027-01-10T23:30:00-05:00"), nine))
    }

    @Test
    fun `a time that does not exist on the spring-forward day moves to the next valid minute`() {
        val next = ReminderSchedule.nextTrigger(at("2027-03-14T00:30:00-05:00"), LocalTime.of(2, 30))
        assertEquals(toronto, next.zone)
        assertEquals(3, next.hour)
    }

    @Test
    fun `the delay is the time until the next trigger`() {
        assertEquals(3 * 3_600_000L, ReminderSchedule.delayUntilNext(at("2027-01-10T18:00:00-05:00"), nine).toMillis())
    }
}
