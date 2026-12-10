package com.thirtydayreset.core.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnlockWindowTest {
    @Test
    fun `ends after the chosen minutes`() {
        assertEquals(1_000 + 15 * 60_000L, UnlockWindow.endsAtMs(1_000, 15))
    }

    @Test
    fun `only 5, 15 and 30 minutes are allowed`() {
        assertFailsWith<IllegalArgumentException> { UnlockWindow.endsAtMs(0, 10) }
        assertTrue(UnlockWindow.DEFAULT_MINUTES in UnlockWindow.ALLOWED_MINUTES)
    }

    @Test
    fun `open until the end instant, closed at it`() {
        assertTrue(UnlockWindow.isOpen(2_000, 1_999))
        assertFalse(UnlockWindow.isOpen(2_000, 2_000))
        assertFalse(UnlockWindow.isOpen(null, 0))
    }

    @Test
    fun `remaining time never goes below zero`() {
        assertEquals(500, UnlockWindow.remainingMs(2_000, 1_500))
        assertEquals(0, UnlockWindow.remainingMs(2_000, 3_000))
        assertEquals(0, UnlockWindow.remainingMs(null, 3_000))
    }
}
