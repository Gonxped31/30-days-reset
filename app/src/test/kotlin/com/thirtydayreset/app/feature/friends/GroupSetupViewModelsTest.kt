package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.remote.InMemoryGroupRepository
import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.Duration
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GroupSetupViewModelsTest {
    private val clock = FixedClock(Instant.parse("2027-01-10T12:00:00Z"))
    private val groups = InMemoryGroupRepository(now = { clock.now })
    private var hasReset = true
    private val myStatus =
        MyStatusSource { name -> if (hasReset) MemberStatus(name, "2027-01-02", 9, 8, null, MemberState.ACTIVE) else null }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun join(
        initial: String? = null,
        inviter: String? = null,
    ) = JoinViewModel(groups, myStatus, clock, initial, inviter)

    @Test
    fun `create needs both names, then makes the group and reports its id`() =
        runTest {
            val vm = CreateGroupViewModel(groups, myStatus)
            assertFalse(vm.state.value.canCreate)
            vm.onGroupName("Night Owls")
            vm.onMyName("Sam")
            assertTrue(vm.state.value.canCreate)
            var created: String? = null
            vm.create { created = it }
            assertEquals(
                groups
                    .observeMyGroups()
                    .first()
                    .single()
                    .id,
                created,
            )
            assertFalse(vm.state.value.failed)
        }

    @Test
    fun `names are cut to their limits`() {
        val vm = CreateGroupViewModel(groups, myStatus)
        vm.onGroupName("x".repeat(50))
        vm.onMyName("y".repeat(50))
        assertEquals(GROUP_NAME_MAX, vm.state.value.groupName.length)
        assertEquals(DISPLAY_NAME_MAX, vm.state.value.myName.length)
    }

    @Test
    fun `create without a reset to share fails softly`() =
        runTest {
            hasReset = false
            val vm = CreateGroupViewModel(groups, myStatus)
            vm.onGroupName("Night Owls")
            vm.onMyName("Sam")
            var created: String? = null
            vm.create { created = it }
            assertNull(created)
            assertTrue(vm.state.value.failed)
            assertTrue(groups.observeMyGroups().first().isEmpty())
        }

    @Test
    fun `a typed code is uppercased, stripped and capped at six`() {
        val vm = join()
        vm.onCode("k7m-2qx9")
        assertEquals("K7M2QX", vm.state.value.code)
    }

    @Test
    fun `a good code leads to the preview with the group name and size`() =
        runTest {
            val owner = groups.seedGroupOwnedBy("Night Owls", "ada", MemberStatus("Ada", "2027-01-02", 9, 8, null, MemberState.ACTIVE))
            val vm = join()
            vm.onCode(owner.inviteCode)
            vm.check()
            val preview = assertNotNull(vm.state.value.preview)
            assertEquals("Night Owls", preview.groupName)
            assertEquals(1, preview.memberCount)
            assertNull(vm.state.value.problem)
        }

    @Test
    fun `a code from a link goes straight to the preview and keeps the inviter`() =
        runTest {
            val owner = groups.seedGroupOwnedBy("Night Owls", "ada", MemberStatus("Ada", "2027-01-02", 9, 8, null, MemberState.ACTIVE))
            val vm = join(initial = owner.inviteCode, inviter = "Ada")
            val state = vm.state.value
            assertEquals("Night Owls", assertNotNull(state.preview).groupName)
            assertEquals("Ada", state.inviter)
            assertNull(state.problem)
        }

    @Test
    fun `a link code that is unknown shows the problem on FR-04`() =
        runTest {
            val vm = join(initial = "K7M2QX", inviter = "Ada")
            assertNull(vm.state.value.preview)
            assertEquals(JoinProblem.INVALID, vm.state.value.problem)
        }

    @Test
    fun `no initial code means nothing is checked`() {
        val vm = join()
        assertEquals("", vm.state.value.code)
        assertFalse(vm.state.value.checking)
        assertNull(vm.state.value.problem)
    }

    @Test
    fun `an unknown code is invalid`() =
        runTest {
            val vm = join()
            vm.onCode("ZZZZZZ")
            vm.check()
            assertEquals(JoinProblem.INVALID, vm.state.value.problem)
            assertNull(vm.state.value.preview)
        }

    @Test
    fun `an expired code says expired, not invalid`() =
        runTest {
            val owner = groups.seedGroupOwnedBy("Night Owls", "ada", MemberStatus("Ada", "2027-01-02", 9, 8, null, MemberState.ACTIVE))
            clock.now += Duration.ofDays(8)
            val vm = join(owner.inviteCode)
            vm.check()
            assertEquals(JoinProblem.EXPIRED, vm.state.value.problem)
        }

    @Test
    fun `a full group and a fourth group are reported before the name step`() =
        runTest {
            val full = groups.seedGroupOwnedBy("Full", "o", MemberStatus("O", "2027-01-02", 9, 8, null, MemberState.ACTIVE))
            repeat(4) { groups.addFriend(full.id, "f$it", MemberStatus("F$it", "2027-01-02", 9, 8, null, MemberState.ACTIVE)) }
            val vm = join(full.inviteCode)
            vm.check()
            assertEquals(JoinProblem.FULL, vm.state.value.problem)

            repeat(3) { groups.createGroup("G$it", MemberStatus("Sam", "2027-01-02", 9, 8, null, MemberState.ACTIVE)) }
            val open = groups.seedGroupOwnedBy("Open", "p", MemberStatus("P", "2027-01-02", 9, 8, null, MemberState.ACTIVE))
            val vm2 = join(open.inviteCode)
            vm2.check()
            assertEquals(JoinProblem.TOO_MANY_GROUPS, vm2.state.value.problem)
        }

    @Test
    fun `joining needs a name and then adds me to the group`() =
        runTest {
            val owner = groups.seedGroupOwnedBy("Night Owls", "ada", MemberStatus("Ada", "2027-01-02", 9, 8, null, MemberState.ACTIVE))
            val vm = join(owner.inviteCode)
            vm.check()
            assertFalse(vm.state.value.canJoin)
            vm.onMyName("Sam")
            var joined = false
            vm.join { joined = true }
            assertTrue(joined)
            val mine = groups.observeMyGroups().first().single()
            assertEquals(owner.id, mine.id)
            assertEquals(setOf("ada", "me"), mine.memberIds.toSet())
            assertIs<JoinUiState>(vm.state.value)
        }
}
