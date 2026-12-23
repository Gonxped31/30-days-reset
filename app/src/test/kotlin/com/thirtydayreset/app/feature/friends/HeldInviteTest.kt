package com.thirtydayreset.app.feature.friends

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val HOST = "example.com"
private const val LINK = "https://$HOST/join/ABC234?from=Sam"

class HeldInviteTest {
    private val slot =
        object : InviteSlot {
            override var text: String? = null
        }

    /** A new instance each time, as after the app is killed and started again. */
    private fun held(enabled: Boolean = true) = HeldInvite(slot, HOST, enabled)

    private val fromSam = HeldJoin(InviteLink("ABC234", "Sam"))
    private val codeRequest = HeldJoin(link = null)

    @Test
    fun `an opened link is held and read back after a restart`() {
        val first = held()
        first.openLink(LINK)
        assertEquals(fromSam, first.pending.value)
        assertEquals(fromSam, held().pending.value)
    }

    @Test
    fun `asking for a code is held too`() {
        held().askForCode()
        assertEquals(codeRequest, held().pending.value)
    }

    @Test
    fun `a link wins over asking for a code, whichever came first`() {
        held().askForCode()
        held().openLink(LINK)
        held().askForCode()
        assertEquals(fromSam, held().pending.value)
    }

    @Test
    fun `a newer link replaces an older one`() {
        held().openLink(LINK)
        held().openLink("https://$HOST/join/XYZ789")
        assertEquals(HeldJoin(InviteLink("XYZ789")), held().pending.value)
    }

    @Test
    fun `a link that is not an invite changes nothing`() {
        held().openLink(LINK)
        held().openLink("https://elsewhere.com/join/XYZ789")
        assertEquals(fromSam, held().pending.value)
    }

    @Test
    fun `dropping the code request keeps a link`() {
        held().askForCode()
        held().dropCodeRequest()
        assertNull(held().pending.value)

        held().openLink(LINK)
        held().dropCodeRequest()
        assertEquals(fromSam, held().pending.value)
    }

    @Test
    fun `once used it never opens again`() {
        val first = held()
        first.openLink(LINK)
        first.used()
        assertNull(first.pending.value)
        assertNull(held().pending.value)
    }

    @Test
    fun `damaged stored values are ignored`() {
        listOf("", "ABC234", "https://$HOST/join/ABC10O", "https://elsewhere.com/join/ABC234").forEach {
            slot.text = it
            assertNull(held().pending.value, it)
        }
    }

    @Test
    fun `nothing is held or opened while Friends is off`() {
        held(enabled = false).openLink(LINK)
        held(enabled = false).askForCode()
        assertNull(slot.text)

        slot.text = LINK
        assertNull(held(enabled = false).pending.value)
    }
}
