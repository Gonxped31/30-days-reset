package com.thirtydayreset.app.reminders

import com.thirtydayreset.core.data.Letter
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class Day30ReminderTest {
    private val plan = ResetPlan(LocalDate.parse("2027-02-13"), 30, 15, ResetStatus.ACTIVE, null)
    private val letter = Letter(1, LetterKind.DAY1, "", 5, LocalDate.parse("2027-03-14"), null, emptyList())

    private fun at(
        text: String,
        zone: String = "America/Toronto",
    ) = LocalDateTime.parse(text).atZone(ZoneId.of(zone))

    private fun postAt(
        now: ZonedDateTime,
        plan: ResetPlan? = this.plan,
        letter: Letter? = this.letter,
        sentFor: Long = 0,
    ) = Day30Reminder.postAt(now, plan, letter, sentFor)

    @Test
    fun `it waits for 7 on day 30, also across the spring-forward night`() {
        assertEquals(at("2027-03-14T07:00"), postAt(at("2027-03-13T12:00")))
        assertEquals(at("2027-03-14T07:00"), postAt(at("2027-03-14T01:00")))
    }

    @Test
    fun `a late run posts at once during the day, on day 30 or later`() {
        for (now in listOf(at("2027-03-14T07:00"), at("2027-03-14T22:29"), at("2027-03-20T15:00"))) {
            assertEquals(now, postAt(now))
        }
    }

    @Test
    fun `a run at night waits for the next 7`() {
        assertEquals(at("2027-03-15T07:00"), postAt(at("2027-03-14T22:30")))
        assertEquals(at("2027-03-16T07:00"), postAt(at("2027-03-16T06:59")))
    }

    @Test
    fun `7 follows the zone the person is in now`() {
        assertEquals(at("2027-03-14T07:00", "Europe/Paris"), postAt(at("2027-03-13T12:00", "Europe/Paris")))
    }

    @Test
    fun `an ended reset still gets it`() {
        val now = at("2027-03-14T08:00")
        assertEquals(now, postAt(now, plan = plan.copy(status = ResetStatus.ENDED, endedAt = 1)))
    }

    @Test
    fun `nothing without a plan or letter, once opened, or once sent`() {
        val now = at("2027-03-14T08:00")
        assertNull(postAt(now, plan = null))
        assertNull(postAt(now, letter = null))
        assertNull(postAt(now, letter = letter.copy(openedAt = 9)))
        assertNull(postAt(now, sentFor = letter.createdAt))
    }

    @Test
    fun `only known targets are accepted, and Friends only when enabled`() {
        assertEquals(NotificationTarget.DAY30, NotificationTarget.parse("DAY30", friendsEnabled = false))
        assertEquals(NotificationTarget.FRIENDS, NotificationTarget.parse("FRIENDS", friendsEnabled = true))
        assertNull(NotificationTarget.parse("FRIENDS", friendsEnabled = false))
        assertNull(NotificationTarget.parse("day30/recap", friendsEnabled = true))
        assertNull(NotificationTarget.parse(null, friendsEnabled = true))
    }
}
