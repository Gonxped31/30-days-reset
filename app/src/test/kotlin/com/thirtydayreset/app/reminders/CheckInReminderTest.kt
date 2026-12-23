package com.thirtydayreset.app.reminders

import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetStatus
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CheckInReminderTest {
    private val start = LocalDate.parse("2027-01-02")
    private val plan = ResetPlan(start, 30, 15, ResetStatus.ACTIVE, null)
    private val time = LocalTime.of(21, 0)

    private fun reminder(
        day: Long,
        plan: ResetPlan? = this.plan,
        enabled: Boolean = true,
    ) = checkInReminder(time, enabled, plan, start.plusDays(day - 1))

    @Test
    fun `it runs through day 30 and stops the day after, even with no choice made`() {
        assertNotNull(reminder(day = 30))
        assertNull(reminder(day = 31))
    }

    @Test
    fun `a new reset books it again`() {
        val next = plan.copy(startDate = start.plusDays(40))
        assertNotNull(reminder(day = 41, plan = next))
        assertNotEquals(reminder(day = 1), reminder(day = 41, plan = next))
    }

    @Test
    fun `none without a running reset or with reminders off`() {
        assertNull(reminder(day = 2, plan = null))
        assertNull(reminder(day = 2, plan = plan.copy(status = ResetStatus.ENDED)))
        assertNull(reminder(day = 31, plan = plan.copy(status = ResetStatus.KEPT_BLOCKING)))
        assertNull(reminder(day = 31, plan = plan.copy(status = ResetStatus.COMPLETED)))
        assertNull(reminder(day = 2, enabled = false))
    }
}
