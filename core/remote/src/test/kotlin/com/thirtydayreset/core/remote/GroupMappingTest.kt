package com.thirtydayreset.core.remote

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GroupMappingTest {
    @Test
    fun `a group document maps to a group`() {
        val group = GroupMapping.group("g1", mapOf("name" to "Night Owls", "inviteCode" to "K7M2QX", "memberIds" to listOf("a", "b")))
        assertEquals(Group("g1", "Night Owls", "K7M2QX", listOf("a", "b")), group)
    }

    @Test
    fun `a group document missing a field is skipped, not guessed`() {
        assertNull(GroupMapping.group("g1", mapOf("name" to "x", "memberIds" to listOf("a"))))
    }

    @Test
    fun `member fields are exactly the six the rules allow, and round-trip`() {
        val me = MemberStatus("Sam", "2027-01-02", 5, 4, 1_000L, MemberState.PAUSED)
        val fields = GroupMapping.memberFields(me, lastCheckIn = "ts")
        assertEquals(setOf("displayName", "startDate", "currentDay", "daysKept", "lastCheckIn", "status"), fields.keys)
        assertEquals("paused", fields["status"])
        assertEquals(me, GroupMapping.memberStatus(fields + ("currentDay" to 5L) + ("daysKept" to 4L), 1_000L))
    }

    @Test
    fun `no check-in yet is stored as null`() {
        val fields = GroupMapping.memberFields(MemberStatus("Sam", "2027-01-02", 1, 0, null, MemberState.ACTIVE), lastCheckIn = null)
        assertNull(fields["lastCheckIn"])
    }

    @Test
    fun `an unknown status value is rejected`() {
        val data = mapOf("displayName" to "A", "startDate" to "2027-01-02", "currentDay" to 1, "daysKept" to 0, "status" to "ended")
        assertNull(GroupMapping.memberStatus(data, null))
    }

    @Test
    fun `the wire values match the rules`() {
        assertEquals(listOf("active", "paused", "done"), MemberState.entries.map { GroupMapping.wire(it) })
        MemberState.entries.forEach { assertEquals(it, GroupMapping.state(GroupMapping.wire(it))) }
    }

    @Test
    fun `an invite document maps to a preview with its expiry`() {
        val data = mapOf("groupId" to "g1", "groupName" to "Night Owls", "memberCount" to 3L)
        assertEquals(InvitePreview("g1", "Night Owls", 3, 42L), GroupMapping.invitePreview(data, 42L))
    }

    @Test
    fun `cheer ids are day, sender, recipient`() {
        assertEquals("2027-01-10_a_b", GroupMapping.cheerId("2027-01-10", "a", "b"))
    }
}
