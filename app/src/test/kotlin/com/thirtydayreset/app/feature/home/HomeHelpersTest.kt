package com.thirtydayreset.app.feature.home

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeHelpersTest {
    @Test
    fun `every icon path parses`() {
        // A malformed path string would throw when the object is created, so building the list is the test.
        val icons = HomeIcons.all
        assertEquals(11, icons.size)
        assertTrue(icons.all { it.root.size > 0 })
    }

    @Test
    fun `remaining time is rounded up to whole minutes`() {
        assertEquals(24 to 0, hoursAndMinutes(24L * 60 * 60_000))
        assertEquals(0 to 1, hoursAndMinutes(1))
        assertEquals(1 to 0, hoursAndMinutes(60 * 60_000L))
        assertEquals(0 to 0, hoursAndMinutes(0))
        assertEquals(0 to 0, hoursAndMinutes(-5))
        assertEquals(5 to 31, hoursAndMinutes((5 * 60 + 30) * 60_000L + 1))
    }
}
