package com.thirtydayreset.app.reminders

import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QuietHoursTest {
    @Test
    fun `quiet from 22 30 until 8`() {
        assertTrue(QuietHours.isQuiet(LocalTime.of(22, 30)))
        assertTrue(QuietHours.isQuiet(LocalTime.of(23, 59)))
        assertTrue(QuietHours.isQuiet(LocalTime.of(0, 0)))
        assertTrue(QuietHours.isQuiet(LocalTime.of(7, 59)))
    }

    @Test
    fun `not quiet during the day`() {
        assertFalse(QuietHours.isQuiet(LocalTime.of(8, 0)))
        assertFalse(QuietHours.isQuiet(LocalTime.of(12, 0)))
        assertFalse(QuietHours.isQuiet(LocalTime.of(22, 29)))
    }
}
