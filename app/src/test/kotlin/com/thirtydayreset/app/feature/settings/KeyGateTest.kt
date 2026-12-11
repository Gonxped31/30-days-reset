package com.thirtydayreset.app.feature.settings

import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.KeyKind
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeyGateTest {
    private suspend fun pairedKeys(): FakeKeyRepository =
        FakeKeyRepository().also {
            it.pair(KeyKind.NFC_TAG, "abc123")
            it.setLocationLabel("kitchen drawer")
        }

    @Test
    fun `with no key paired the action may run at once and no sheet opens`() =
        runTest {
            val gate = KeyGate<String>(FakeKeyRepository())
            assertTrue(gate.request("remove"))
            assertNull(gate.prompt.value)
        }

    @Test
    fun `with a key paired the sheet opens with the key kind and where it is`() =
        runTest {
            val gate = KeyGate<String>(pairedKeys())
            assertFalse(gate.request("remove"))
            val prompt = assertNotNull(gate.prompt.value)
            assertEquals(KeyKind.NFC_TAG, prompt.kind)
            assertEquals("kitchen drawer", prompt.location)
            assertFalse(prompt.wrong)
        }

    @Test
    fun `the right key returns the action and closes the sheet`() =
        runTest {
            val gate = KeyGate<String>(pairedKeys())
            gate.request("remove")
            assertEquals("remove", gate.onRead("ABC123"))
            assertNull(gate.prompt.value)
        }

    @Test
    fun `a wrong key keeps the sheet open, marks it wrong and asks for another read`() =
        runTest {
            val gate = KeyGate<String>(pairedKeys())
            gate.request("remove")
            val first = assertNotNull(gate.prompt.value)
            assertNull(gate.onRead("not-it"))
            val retry = assertNotNull(gate.prompt.value)
            assertTrue(retry.wrong)
            assertEquals(first.id, retry.id)
            assertEquals(first.attempt + 1, retry.attempt)
        }

    @Test
    fun `cancelling reading closes the sheet without the action`() =
        runTest {
            val gate = KeyGate<String>(pairedKeys())
            gate.request("remove")
            assertNull(gate.onRead(null))
            assertNull(gate.prompt.value)
        }

    @Test
    fun `a read with no open sheet does nothing`() =
        runTest {
            val gate = KeyGate<String>(pairedKeys())
            assertNull(gate.onRead("abc123"))
        }
}
