package com.thirtydayreset.core.remote

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InMemoryGroupRepositoryTest {
    private var clock = Instant.parse("2027-01-02T10:00:00Z")
    private var ids = 0
    private var codes = 0
    private val repo =
        InMemoryGroupRepository(
            now = { clock },
            newId = { "g${++ids}" },
            newCode = { "AAAA2${'A' + codes++}" },
        )

    private fun status(name: String = "Sam") =
        MemberStatus(name, "2027-01-02", currentDay = 1, daysKept = 0, lastCheckInEpochMs = null, state = MemberState.ACTIVE)

    @Test
    fun `creating a group makes me its only member with a fresh code`() =
        runTest {
            val id = repo.createGroup("Night Owls", status())
            val group = repo.observeMyGroups().first().single()
            assertEquals(id, group.id)
            assertEquals(listOf("me"), group.memberIds)
            assertTrue(InviteCode.isValid(group.inviteCode))
            assertEquals(1, repo.observeMembers(id).first().size)
        }

    @Test
    fun `a code shows the group name and size, then joining adds the member`() =
        runTest {
            val id = repo.createGroup("Night Owls", status())
            val code =
                repo
                    .observeMyGroups()
                    .first()
                    .single()
                    .inviteCode
            val preview = repo.lookupInvite(code)
            assertEquals(InvitePreview(id, "Night Owls", 1, clock.toEpochMilli() + InMemoryGroupRepository.INVITE_VALID_MS), preview)
            assertNull(repo.lookupInvite("ZZZZZZ"))
        }

    @Test
    fun `an expired code still previews, but its time has passed, and joining is refused`() =
        runTest {
            repo.createGroup("Night Owls", status())
            val code =
                repo
                    .observeMyGroups()
                    .first()
                    .single()
                    .inviteCode
            clock += Duration.ofDays(7)
            assertTrue(repo.lookupInvite(code)!!.expiresAtEpochMs <= clock.toEpochMilli())
            assertEquals(JoinResult.Expired, repo.joinGroup(code, status()))
        }

    @Test
    fun `joining my own group says already a member`() =
        runTest {
            repo.createGroup("Night Owls", status())
            val code =
                repo
                    .observeMyGroups()
                    .first()
                    .single()
                    .inviteCode
            assertEquals(JoinResult.AlreadyMember, repo.joinGroup(code, status()))
        }

    @Test
    fun `a wrong code is not found`() =
        runTest {
            assertEquals(JoinResult.NotFound, repo.joinGroup("ZZZZZZ", status()))
        }

    @Test
    fun `at most three groups`() =
        runTest {
            repeat(3) { repo.createGroup("G$it", status()) }
            val error = runCatching { repo.createGroup("G4", status()) }.exceptionOrNull()
            assertTrue(error is IllegalStateException)
        }

    @Test
    fun `joining someone else's group adds me, and the preview counts me`() =
        runTest {
            val group = repo.seedGroupOwnedBy("Friends", "ada", status("Ada"))
            assertEquals(JoinResult.Joined(group.id), repo.joinGroup(group.inviteCode, status()))
            assertEquals(2, repo.lookupInvite(group.inviteCode)?.memberCount)
            assertEquals(
                listOf("ada", "me"),
                repo
                    .observeMembers(group.id)
                    .first()
                    .map { it.uid }
                    .sorted(),
            )
        }

    @Test
    fun `a full group refuses a sixth person`() =
        runTest {
            val group = repo.seedGroupOwnedBy("Friends", "ada", status("Ada"))
            repeat(4) { repo.addFriend(group.id, "f$it", status("F$it")) }
            assertEquals(JoinResult.Full, repo.joinGroup(group.inviteCode, status()))
        }

    @Test
    fun `a fourth group is refused on join`() =
        runTest {
            repeat(3) { repo.createGroup("G$it", status()) }
            val group = repo.seedGroupOwnedBy("Friends", "ada", status("Ada"))
            assertEquals(JoinResult.TooManyGroups, repo.joinGroup(group.inviteCode, status()))
        }

    @Test
    fun `a new invite code replaces the old one`() =
        runTest {
            val id = repo.createGroup("Night Owls", status())
            val old =
                repo
                    .observeMyGroups()
                    .first()
                    .single()
                    .inviteCode
            val fresh = repo.newInviteCode(id)
            assertNotEquals(old, fresh)
            assertNull(repo.lookupInvite(old))
            assertEquals(id, repo.lookupInvite(fresh)?.groupId)
        }

    @Test
    fun `a new code restarts the seven days`() =
        runTest {
            val id = repo.createGroup("Night Owls", status())
            clock += Duration.ofDays(6)
            val fresh = repo.newInviteCode(id)
            clock += Duration.ofDays(6)
            assertEquals(id, repo.lookupInvite(fresh)?.groupId)
        }

    @Test
    fun `rename changes the name for the group`() =
        runTest {
            val id = repo.createGroup("Night Owls", status())
            repo.renameGroup(id, "Early Birds")
            assertEquals(
                "Early Birds",
                repo
                    .observeMyGroups()
                    .first()
                    .single()
                    .name,
            )
        }

    @Test
    fun `status updates replace my row only`() =
        runTest {
            val id = repo.createGroup("Night Owls", status())
            repo.addFriend(id, "f1", status("Ada"))
            repo.updateMyStatus(id, status().copy(daysKept = 3, currentDay = 4))
            val members = repo.observeMembers(id).first().associate { it.uid to it.status }
            assertEquals(3, members.getValue("me").daysKept)
            assertEquals(0, members.getValue("f1").daysKept)
        }

    @Test
    fun `one kind word per friend per day`() =
        runTest {
            val id = repo.createGroup("Night Owls", status())
            repo.addFriend(id, "f1", status("Ada"))
            assertTrue(repo.sendCheer(id, "f1", 2))
            assertFalse(repo.sendCheer(id, "f1", 1))
            clock += Duration.ofDays(1)
            assertTrue(repo.sendCheer(id, "f1", 1))
        }

    @Test
    fun `leaving as the last member removes the group, otherwise just me`() =
        runTest {
            val solo = repo.createGroup("Solo", status())
            repo.leaveGroup(solo)
            assertTrue(repo.observeMyGroups().first().isEmpty())

            val id = repo.createGroup("Night Owls", status())
            repo.addFriend(id, "f1", status("Ada"))
            repo.leaveGroup(id)
            assertTrue(repo.observeMyGroups().first().isEmpty())
            assertEquals(listOf("f1"), repo.observeMembers(id).first().map { it.uid })
        }

    @Test
    fun `deleteEverything leaves all my groups`() =
        runTest {
            repo.createGroup("A", status())
            repo.createGroup("B", status())
            repo.deleteEverything()
            assertTrue(repo.observeMyGroups().first().isEmpty())
        }

    @Test
    fun `names outside the limits are rejected`() =
        runTest {
            assertTrue(runCatching { repo.createGroup("", status()) }.isFailure)
            assertTrue(runCatching { repo.createGroup("x".repeat(31), status()) }.isFailure)
            assertTrue(runCatching { repo.createGroup("Ok", status("x".repeat(21))) }.isFailure)
        }
}
