package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.remote.InMemoryGroupRepository
import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GroupSyncTest {
    private val groups = InMemoryGroupRepository()
    private var kept = 3
    private val myStatus = MyStatusSource { name -> MemberStatus(name, "2027-01-02", 5, kept, 1L, MemberState.ACTIVE) }

    private fun status(name: String) = MemberStatus(name, "2027-01-02", 1, 0, null, MemberState.ACTIVE)

    @Test
    fun `publishing updates my row in every group under each group's name`() =
        runTest {
            val a = groups.createGroup("Night Owls", status("Sam"))
            val other = groups.seedGroupOwnedBy("Cousins", "c1", status("Cleo"))
            groups.joinGroup(other.inviteCode, status("Sammy"))
            GroupStatusSync(groups, myStatus).publishAll()
            val inA =
                groups
                    .observeMembers(a)
                    .first()
                    .single { it.uid == "me" }
                    .status
            val inB =
                groups
                    .observeMembers(other.id)
                    .first()
                    .single { it.uid == "me" }
                    .status
            assertEquals("Sam", inA.displayName)
            assertEquals("Sammy", inB.displayName)
            assertEquals(3, inA.daysKept)
            assertEquals(3, inB.daysKept)
            assertEquals(5, inA.currentDay)
        }

    @Test
    fun `a later change is published again`() =
        runTest {
            val a = groups.createGroup("Night Owls", status("Sam"))
            val sync = GroupStatusSync(groups, myStatus)
            sync.publishAll()
            kept = 4
            sync.publishAll()
            assertEquals(
                4,
                groups
                    .observeMembers(a)
                    .first()
                    .single { it.uid == "me" }
                    .status.daysKept,
            )
        }

    @Test
    fun `without a reset to share nothing is published`() =
        runTest {
            val a = groups.createGroup("Night Owls", status("Sam"))
            GroupStatusSync(groups, { null }).publishAll()
            assertEquals(
                1,
                groups
                    .observeMembers(a)
                    .first()
                    .single { it.uid == "me" }
                    .status.currentDay,
            )
        }

    @Test
    fun `received kind words carry the sender's name and preset, once`() =
        runTest {
            val id = groups.createGroup("Night Owls", status("Sam"))
            groups.addFriend(id, "u2", status("Ada"))
            groups.seedCheerForMe(id, "u2", 2)
            val inbox = KindWordInbox(groups)
            assertEquals(listOf(ReceivedKindWord("Ada", 2)), inbox.collect())
            assertTrue(inbox.collect().isEmpty())
        }
}
