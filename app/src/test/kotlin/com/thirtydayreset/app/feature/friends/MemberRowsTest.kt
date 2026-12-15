package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class MemberRowsTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val today = LocalDate.of(2027, 1, 10)

    private fun at(
        date: LocalDate,
        hour: Int = 12,
    ) = date.atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun status(
        name: String = "Ada",
        day: Int = 5,
        kept: Int = 4,
        last: Long? = null,
        state: MemberState = MemberState.ACTIVE,
    ) = MemberStatus(name, "2027-01-06", day, kept, last, state)

    @Test
    fun `checked in today`() {
        assertEquals(MemberBadge.CHECKED_IN, badgeFor(status(last = at(today)), today, zone))
    }

    @Test
    fun `checked in yesterday only means not yet today`() {
        assertEquals(MemberBadge.NOT_YET, badgeFor(status(last = at(today.minusDays(1))), today, zone))
    }

    @Test
    fun `no check-in yesterday or today is missed yesterday`() {
        assertEquals(MemberBadge.MISSED_YESTERDAY, badgeFor(status(last = at(today.minusDays(2))), today, zone))
    }

    @Test
    fun `day one has no yesterday`() {
        assertEquals(MemberBadge.NOT_YET, badgeFor(status(day = 1, kept = 0, last = null), today, zone))
    }

    @Test
    fun `day two with no check-in at all is missed yesterday`() {
        assertEquals(MemberBadge.MISSED_YESTERDAY, badgeFor(status(day = 2, kept = 0, last = null), today, zone))
    }

    @Test
    fun `a check-in after midnight but before 4 a m counts for the evening before`() {
        val oneAm = at(today, hour = 1)
        assertEquals(MemberBadge.NOT_YET, badgeFor(status(last = oneAm), today, zone))
    }

    @Test
    fun `done and paused win over the derived badges`() {
        assertEquals(MemberBadge.DONE, badgeFor(status(day = 30, kept = 25, state = MemberState.DONE), today, zone))
        assertEquals(MemberBadge.PAUSED, badgeFor(status(state = MemberState.PAUSED, last = at(today.minusDays(5))), today, zone))
    }

    @Test
    fun `rows put me first, then names in order ignoring case`() {
        val rows =
            memberRows(
                listOf("u3" to status("zed"), "u2" to status("Bea"), "me" to status("Sam"), "u1" to status("ada")),
                myUid = "me",
                today = today,
                zone = zone,
            )
        assertEquals(listOf("Sam", "ada", "Bea", "zed"), rows.map { it.name })
        assertEquals(listOf(true, false, false, false), rows.map { it.isMe })
    }
}
