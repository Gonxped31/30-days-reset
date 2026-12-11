package com.thirtydayreset.app.feature.onboarding

import com.thirtydayreset.app.feature.onboarding.letter.LetterText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LetterTextTest {
    @Test
    fun `letter needs forty characters and at most two thousand`() {
        assertFalse(LetterText.isLongEnough("x".repeat(39)))
        assertTrue(LetterText.isLongEnough("x".repeat(40)))
        assertFalse(LetterText.isLongEnough(" ".repeat(10) + "x".repeat(30)))
        assertFalse(LetterText.isOverLimit("x".repeat(2000)))
        assertTrue(LetterText.isOverLimit("x".repeat(2001)))
    }

    @Test
    fun `sentences split on punctuation and line breaks and skip the greeting`() {
        val body = "Dear me in March,\n\nI want my evenings back. I keep scrolling! Is that ok?\nNo full stop here"
        assertEquals(
            listOf("I want my evenings back.", "I keep scrolling!", "Is that ok?", "No full stop here"),
            LetterText.sentences(body, skip = "Dear me in March,"),
        )
    }

    @Test
    fun `sentences ignore fragments without letters`() {
        assertEquals(listOf("Hello there."), LetterText.sentences("...\n- - -\nHello there."))
    }

    @Test
    fun `a short sentence is shown as it is`() {
        val sentence = "x".repeat(140)
        assertEquals(sentence, LetterText.shown(sentence))
    }

    @Test
    fun `a long sentence is trimmed at a word with an ellipsis within the limit`() {
        val sentence = "word ".repeat(60).trim()
        val shown = LetterText.shown(sentence)
        assertTrue(shown.length <= LetterText.MAX_SHOWN_LINE_CHARS)
        assertTrue(shown.endsWith("…"))
        assertFalse(shown.dropLast(1).endsWith(" "))
        assertTrue(sentence.startsWith(shown.dropLast(1)))
    }

    @Test
    fun `edit seed fits the custom line limit`() {
        val seed = LetterText.editSeed("word ".repeat(60).trim())
        assertTrue(seed.length <= LetterText.MAX_CUSTOM_LINE_CHARS)
        assertTrue(seed.isNotEmpty())
    }

    @Test
    fun `starter goes on its own paragraph and is added once`() {
        assertEquals("Dear me,\n\nWhy: ", LetterText.withStarter("Dear me,", "Why: "))
        assertEquals("Dear me,\n\nWhy: ", LetterText.withStarter("Dear me,\n", "Why: ").replace("\n\n\n", "\n\n"))
        assertEquals("Why: ", LetterText.withStarter("", "Why: "))
        assertEquals("Dear me,\n\nWhy: more", LetterText.withStarter("Dear me,\n\nWhy: more", "Why: "))
    }
}
