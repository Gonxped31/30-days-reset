package com.thirtydayreset.core.remote

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InviteCodeTest {
    @Test
    fun `generated codes always match the rules regex`() {
        repeat(1_000) { assertTrue(InviteCode.isValid(InviteCode.generate())) }
    }

    @Test
    fun `normalize accepts lowercase, spaces and dashes`() {
        assertEquals("ABC234", InviteCode.normalize(" abc-234 "))
    }

    @Test
    fun `normalize rejects ambiguous characters`() {
        assertNull(InviteCode.normalize("ABC10O"))
    }

    @Test
    fun `normalize rejects L because it reads like 1`() {
        assertNull(InviteCode.normalize("ABCL23"))
    }

    @Test
    fun `alphabet has 31 unambiguous symbols`() {
        assertEquals(31, InviteCode.ALPHABET.toSet().size)
    }

    @Test
    fun `normalize rejects wrong length`() {
        assertNull(InviteCode.normalize("ABC23"))
    }
}
