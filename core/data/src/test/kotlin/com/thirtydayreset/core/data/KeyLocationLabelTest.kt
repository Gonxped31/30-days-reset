package com.thirtydayreset.core.data

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class KeyLocationLabelTest {
    @Test
    fun `a label is trimmed and saved on the paired key`() =
        runTest {
            val keys = FakeKeyRepository()
            keys.pair(KeyKind.NFC_TAG, "abc")
            keys.setLocationLabel("  Kitchen drawer ")
            assertEquals("Kitchen drawer", keys.getKey()?.locationLabel)
        }

    @Test
    fun `a blank label clears it`() =
        runTest {
            val keys = FakeKeyRepository()
            keys.pair(KeyKind.NFC_TAG, "abc")
            keys.setLocationLabel("Hallway")
            keys.setLocationLabel("   ")
            assertNull(keys.getKey()?.locationLabel)
        }

    @Test
    fun `thirty characters are fine and thirty one are refused`() {
        assertEquals("x".repeat(30), normalizeLocationLabel("x".repeat(30)))
        assertFailsWith<IllegalArgumentException> { normalizeLocationLabel("x".repeat(31)) }
    }

    @Test
    fun `pairing again forgets the old label and with no key nothing happens`() =
        runTest {
            val keys = FakeKeyRepository()
            keys.setLocationLabel("Hallway")
            assertNull(keys.getKey())
            keys.pair(KeyKind.QR_CODE, "abc")
            keys.setLocationLabel("Hallway")
            keys.pair(KeyKind.QR_CODE, "def")
            assertNull(keys.getKey()?.locationLabel)
        }
}
