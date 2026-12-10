package com.thirtydayreset.core.data

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MappingTest {
    @Test
    fun `string list json round-trips awkward text`() {
        val lines =
            listOf(
                "plain",
                "quote \" and backslash \\",
                "line\nbreak\tand\rreturn",
                "unicode \u00e9 \u2014 \uD83D\uDE00",
                "control \u0001 char",
                "",
                "[brackets], {braces}, \"commas\",",
            )
        assertEquals(lines, StringListJson.decode(StringListJson.encode(lines)))
    }

    @Test
    fun `string list json handles empty list and whitespace`() {
        assertEquals("[]", StringListJson.encode(emptyList()))
        assertEquals(emptyList(), StringListJson.decode("[]"))
        assertEquals(listOf("a", "b"), StringListJson.decode(" [ \"a\" , \"b\" ] "))
    }

    @Test
    fun `malformed json decodes to an empty list instead of throwing`() {
        listOf("", "nope", "[", "[\"a\"", "[\"a\",]", "[1]", "[\"\\u12\"]").forEach {
            assertEquals(emptyList(), StringListJson.decode(it), it)
        }
    }

    @Test
    fun `date converter uses iso strings`() {
        val converters = Converters()
        val date = LocalDate.of(2026, 12, 7)
        assertEquals("2026-12-07", converters.dateToString(date))
        assertEquals(date, converters.stringToDate("2026-12-07"))
        assertNull(converters.dateToString(null))
        assertNull(converters.stringToDate(null))
    }

    @Test
    fun `letter entity maps block screen lines back to a list`() {
        val entity =
            LetterEntity(
                id = 3,
                kind = LetterKind.DAY1,
                body = "body",
                createdAt = 10,
                unlockOn = LocalDate.of(2027, 1, 1),
                openedAt = null,
                blockScreenLines = StringListJson.encode(listOf("a", "b")),
            )
        val letter = entity.toModel()
        assertEquals(listOf("a", "b"), letter.blockScreenLines)
        assertEquals(3L, letter.id)
        assertNull(letter.openedAt)
    }

    @Test
    fun `emergency entity maps every raw field`() {
        val model =
            EmergencyRequestEntity(
                requestedAt = 1,
                requestedElapsedRealtime = 2,
                requestedBootCount = 3,
                readyAt = 4,
                cancelledAt = null,
                consumedAt = 6,
            ).toModel()
        assertEquals(EmergencyRequest(1, 2, 3, 4, null, 6), model)
        assertFalse(model.isOpen)
    }

    @Test
    fun `end request entity maps every raw field`() {
        assertEquals(EndRequest(1, 2, 3), EndRequestEntity(requestedAt = 1, requestedElapsedRealtime = 2, requestedBootCount = 3).toModel())
    }

    @Test
    fun `fingerprints compare case-insensitively`() {
        assertTrue(fingerprintsMatch("AbCd01", "abcd01"))
        assertFalse(fingerprintsMatch("abcd01", "abcd02"))
        assertFalse(fingerprintsMatch("abcd01", "abcd0"))
    }
}
