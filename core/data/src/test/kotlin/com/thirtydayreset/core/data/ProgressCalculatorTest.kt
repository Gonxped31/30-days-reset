package com.thirtydayreset.core.data

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProgressCalculatorTest {
    private val start = LocalDate.parse("2027-01-02")

    private fun day(n: Int) = start.plusDays((n - 1).toLong())

    private fun compute(
        todayDay: Int,
        vararg checkIns: Pair<Int, CheckInMood>,
    ) = ProgressCalculator.compute(start, checkIns.associate { day(it.first) to it.second }, day(todayDay))

    @Test
    fun `before the start nothing has happened`() {
        val p = ProgressCalculator.compute(start, emptyMap(), start.minusDays(1))
        assertEquals(0, p.currentDay)
        assertEquals(0, p.daysKept)
        assertTrue(p.days.all { it == DayState.UPCOMING })
        assertFalse(p.finished)
    }

    @Test
    fun `day one before checking in is today with nothing kept`() {
        val p = compute(1)
        assertEquals(1, p.currentDay)
        assertEquals(0, p.daysKept)
        assertEquals(DayState.TODAY, p.days[0])
        assertFalse(p.checkedInToday)
        assertFalse(p.missedYesterday)
    }

    @Test
    fun `kept and mostly both count as kept`() {
        val p = compute(3, 1 to CheckInMood.KEPT, 2 to CheckInMood.MOSTLY, 3 to CheckInMood.KEPT)
        assertEquals(3, p.daysKept)
        assertEquals(0, p.daysMissed)
        assertTrue(p.checkedInToday)
    }

    @Test
    fun `a past day without a check-in is missed and today is still open`() {
        val p = compute(3, 1 to CheckInMood.KEPT)
        assertEquals(listOf(DayState.KEPT, DayState.MISSED, DayState.TODAY), p.days.take(3))
        assertEquals(1, p.daysKept)
        assertEquals(1, p.daysMissed)
        assertTrue(p.missedYesterday)
    }

    @Test
    fun `a missed day resets nothing`() {
        val p = compute(10, 1 to CheckInMood.KEPT, 2 to CheckInMood.KEPT, 4 to CheckInMood.KEPT, 5 to CheckInMood.KEPT)
        assertEquals(10, p.currentDay)
        assertEquals(4, p.daysKept)
    }

    @Test
    fun `answering missed today marks today missed right away`() {
        val p = compute(5, 5 to CheckInMood.MISSED)
        assertEquals(DayState.MISSED, p.days[4])
        assertTrue(p.checkedInToday)
        assertEquals(0, p.daysKept)
    }

    @Test
    fun `missed yesterday is false when yesterday was kept`() {
        assertFalse(compute(4, 3 to CheckInMood.KEPT).missedYesterday)
    }

    @Test
    fun `days after today are upcoming`() {
        val p = compute(2)
        assertTrue(p.days.drop(2).all { it == DayState.UPCOMING })
        assertEquals(30, p.days.size)
    }

    @Test
    fun `the last day is not finished until it has passed`() {
        val p = compute(30, 30 to CheckInMood.KEPT)
        assertEquals(30, p.currentDay)
        assertFalse(p.finished)
    }

    @Test
    fun `after day 30 the reset is finished and stays at day 30`() {
        val p = compute(45, 1 to CheckInMood.KEPT, 30 to CheckInMood.KEPT)
        assertTrue(p.finished)
        assertEquals(30, p.currentDay)
        assertEquals(2, p.daysKept)
        assertEquals(28, p.daysMissed)
        assertFalse(p.checkedInToday)
        assertFalse(p.missedYesterday)
    }

    @Test
    fun `a reset runs until its last day is over and not once stopped`() {
        val plan = ResetPlan(start, 30, 15, ResetStatus.ACTIVE, null)
        assertTrue(plan.isRunning(day(30)))
        assertTrue(plan.copy(status = ResetStatus.PAUSED).isRunning(day(30)))
        assertFalse(plan.isRunning(day(31)))
        assertFalse(plan.copy(status = ResetStatus.COMPLETED).isRunning(day(2)))
        assertFalse(plan.copy(status = ResetStatus.ENDED).isRunning(day(2)))
    }

    @Test
    fun `check-ins outside the range are ignored`() {
        val p =
            ProgressCalculator.compute(
                start,
                mapOf(start.minusDays(3) to CheckInMood.KEPT, start.plusDays(40) to CheckInMood.KEPT),
                start.plusDays(5),
            )
        assertEquals(0, p.daysKept)
    }

    @Test
    fun `length is configurable and must be positive`() {
        assertEquals(3, ProgressCalculator.compute(start, emptyMap(), start, lengthDays = 3).days.size)
        assertFailsWith<IllegalArgumentException> { ProgressCalculator.compute(start, emptyMap(), start, lengthDays = 0) }
    }
}
