package com.thirtydayreset.app.reminders

import com.thirtydayreset.core.data.Letter
import com.thirtydayreset.core.data.ResetPlan
import java.time.LocalTime
import java.time.ZonedDateTime

/** When "your letter is ready" may be posted. Ended resets count too: the letter keeps its date. */
object Day30Reminder {
    // Named by the spec, so it is earlier than the end of quiet hours on purpose.
    private val AT = LocalTime.of(7, 0)

    /**
     * The first moment from [now] on at which to post, or null if there is nothing to say.
     * [sentFor] is the creation time of the letter already announced.
     */
    fun postAt(
        now: ZonedDateTime,
        plan: ResetPlan?,
        letter: Letter?,
        sentFor: Long,
    ): ZonedDateTime? {
        if (plan == null || letter == null || letter.openedAt != null || letter.createdAt == sentFor) return null
        val first = ZonedDateTime.of(letter.unlockOn, AT, now.zone)
        val time = now.toLocalTime()
        return when {
            now.isBefore(first) -> first
            time >= AT && time < QuietHours.START -> now
            else -> ReminderSchedule.nextTrigger(now, AT)
        }
    }
}
