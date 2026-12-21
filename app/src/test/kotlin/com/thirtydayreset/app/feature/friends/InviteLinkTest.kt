package com.thirtydayreset.app.feature.friends

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InviteLinkTest {
    private val host = "example.test"

    private fun parse(link: String) = parseInviteLink(link, host)

    @Test
    fun `a valid link gives the code`() {
        assertEquals(InviteLink("K7M2QX"), parse("https://example.test/join/K7M2QX"))
    }

    @Test
    fun `a lowercase code is uppercased`() {
        assertEquals(InviteLink("K7M2QX"), parse("https://example.test/join/k7m2qx"))
    }

    @Test
    fun `a trailing slash is fine`() {
        assertEquals(InviteLink("K7M2QX"), parse("https://example.test/join/K7M2QX/"))
    }

    @Test
    fun `the host is matched in any case`() {
        assertEquals(InviteLink("K7M2QX"), parse("HTTPS://Example.Test/join/K7M2QX"))
    }

    @Test
    fun `the inviter name is read, decoded and trimmed`() {
        assertEquals("Ada L", parse("https://example.test/join/K7M2QX?from=%20Ada%20L%20")?.inviter)
        assertEquals("Ada L", parse("https://example.test/join/K7M2QX?x=1&from=Ada+L")?.inviter)
    }

    @Test
    fun `a missing or blank name means no name`() {
        assertNull(parse("https://example.test/join/K7M2QX")?.inviter)
        assertNull(parse("https://example.test/join/K7M2QX?from=")?.inviter)
        assertNull(parse("https://example.test/join/K7M2QX?from=%20%0A")?.inviter)
    }

    @Test
    fun `a long name is cut and control characters are dropped`() {
        val name = parse("https://example.test/join/K7M2QX?from=${"a".repeat(50)}%07b")?.inviter
        assertEquals(DISPLAY_NAME_MAX, name?.length)
        assertEquals("a".repeat(DISPLAY_NAME_MAX), name)
    }

    @Test
    fun `another path is ignored`() {
        assertNull(parse("https://example.test/joins/K7M2QX"))
        assertNull(parse("https://example.test/privacy"))
        assertNull(parse("https://example.test/join/"))
        assertNull(parse("https://example.test/join"))
        assertNull(parse("https://example.test/x/join/K7M2QX"))
        assertNull(parse("https://example.test/join/K7M2QX/extra"))
    }

    @Test
    fun `another host, scheme, port or user info is ignored`() {
        assertNull(parse("https://evil.test/join/K7M2QX"))
        assertNull(parse("https://example.test.evil.test/join/K7M2QX"))
        assertNull(parse("http://example.test/join/K7M2QX"))
        assertNull(parse("https://example.test:8443/join/K7M2QX"))
        assertNull(parse("https://example.test@evil.test/join/K7M2QX"))
        assertNull(parse("https://user@example.test/join/K7M2QX"))
    }

    @Test
    fun `a code that cannot exist is ignored`() {
        assertNull(parse("https://example.test/join/K7M2Q")) // too short
        assertNull(parse("https://example.test/join/K7M2QXA")) // too long
        assertNull(parse("https://example.test/join/K7M0QX")) // 0 is not in the alphabet
        assertNull(parse("https://example.test/join/K7MOQX")) // O
        assertNull(parse("https://example.test/join/K7M1QX")) // 1
        assertNull(parse("https://example.test/join/K7M-QX")) // dash
        assertNull(parse("https://example.test/join/K7M%202QX")) // encoded space
    }

    @Test
    fun `garbage gives null and never throws`() {
        assertNull(parse(""))
        assertNull(parse("   "))
        assertNull(parse("not a url"))
        assertNull(parse("https://"))
        assertNull(parse("https://example.test/join/%ZZ%ZZ"))
        assertNull(parse("K7M2QX"))
        assertNull(parse("content://example.test/join/K7M2QX"))
        assertNull(parse("\u0000\uFFFF://[::"))
    }
}
