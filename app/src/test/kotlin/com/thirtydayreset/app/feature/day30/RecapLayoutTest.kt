package com.thirtydayreset.app.feature.day30

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecapLayoutTest {
    @Test
    fun `thirty cells in five rows of six, all inside the card and not overlapping`() {
        val cells = RecapLayout.cells(30, width = 1080f, top = 800f, cell = 120f, gap = 20f)
        assertEquals(30, cells.size)
        assertTrue(cells.all { it.left >= 0f && it.right <= 1080f })
        assertEquals(5, cells.map { it.top }.distinct().size)
        assertEquals(6, cells.map { it.left }.distinct().size)
        assertTrue(cells.zipWithNext().filter { (a, b) -> a.top == b.top }.all { (a, b) -> a.right < b.left })
    }

    @Test
    fun `the grid is centred`() {
        val cells = RecapLayout.cells(30, 1080f, 0f, 96f, 16f)
        assertEquals(1080f - cells.last { it.top == cells[5].top }.right, cells.first().left, 0.01f)
    }
}
