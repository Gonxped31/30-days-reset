package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.remote.InMemoryGroupRepository
import com.thirtydayreset.core.remote.InviteCode
import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class FixedClock(
    var now: Instant,
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}

@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModelTest {
    private val clock = FixedClock(Instant.parse("2027-01-10T12:00:00Z"))
    private val groups = InMemoryGroupRepository(now = { clock.now })

    private fun status(
        name: String,
        day: Int = 9,
        kept: Int = 8,
    ) = MemberStatus(name, "2027-01-02", day, kept, null, MemberState.ACTIVE)

    private val myStatus = MyStatusSource { name -> status(name) }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): FriendsViewModel {
        val vm = FriendsViewModel(groups, myStatus, clock, ticks = emptyFlow())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
        return vm
    }

    private fun FriendsViewModel.groupsState() = assertIs<FriendsUiState.InGroups>(state.value)

    @Test
    fun `without a group the tab is empty`() =
        runTest {
            assertEquals(FriendsUiState.Empty, viewModel().state.value)
        }

    @Test
    fun `after creating a group I am its only member and it is solo`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val s = viewModel().groupsState()
            assertEquals("Night Owls", s.selected.name)
            assertTrue(s.selected.isSolo)
            assertEquals(listOf("Sam"), s.selected.members.map { it.name })
            assertTrue(s.canAddGroup)
        }

    @Test
    fun `the group switcher lists every group and selecting one shows its members`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val other = groups.seedGroupOwnedBy("Cousins", "c1", status("Cleo"))
            groups.joinGroup(other.inviteCode, status("Sam"))
            val vm = viewModel()
            assertEquals(2, vm.groupsState().groups.size)
            vm.onEvent(FriendsEvent.SelectGroup(other.id))
            val s = vm.groupsState()
            assertEquals("Cousins", s.selected.name)
            assertEquals(listOf("Sam", "Cleo"), s.selected.members.map { it.name })
        }

    @Test
    fun `at three groups there is no add-another entry`() =
        runTest {
            repeat(3) { groups.createGroup("G$it", status("Sam")) }
            assertEquals(false, viewModel().groupsState().canAddGroup)
        }

    @Test
    fun `a kind word is sent once, then the sheet closes and a second try reports sent today`() =
        runTest {
            val id = groups.createGroup("Night Owls", status("Sam"))
            groups.addFriend(id, "u2", status("Ada", day = 9, kept = 7))
            val vm = viewModel()
            vm.onEvent(FriendsEvent.OpenCheer("u2"))
            assertEquals("Ada", assertIs<FriendsSheet.Cheer>(vm.groupsState().sheet).toName)
            vm.onEvent(FriendsEvent.SendCheer)
            assertEquals(FriendsSheet.Cheer("u2", "Ada"), vm.groupsState().sheet) // no preset picked yet: nothing sent
            vm.onEvent(FriendsEvent.PickPreset(1))
            vm.onEvent(FriendsEvent.SendCheer)
            assertEquals(FriendsSheet.None, vm.groupsState().sheet)
            vm.onEvent(FriendsEvent.OpenCheer("u2"))
            vm.onEvent(FriendsEvent.PickPreset(2))
            vm.onEvent(FriendsEvent.SendCheer)
            // The second one the same day is refused by the repository: the sheet stays, marked as sent today.
            assertTrue(assertIs<FriendsSheet.Cheer>(vm.groupsState().sheet).sentToday)
        }

    @Test
    fun `I can not send a kind word to myself`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val vm = viewModel()
            vm.onEvent(FriendsEvent.OpenCheer("me"))
            assertEquals(FriendsSheet.None, vm.groupsState().sheet)
        }

    @Test
    fun `leaving the only group returns to the empty tab`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val vm = viewModel()
            vm.onEvent(FriendsEvent.AskLeave)
            assertEquals(FriendsSheet.ConfirmLeave, vm.groupsState().sheet)
            vm.onEvent(FriendsEvent.ConfirmLeave)
            assertEquals(FriendsUiState.Empty, vm.state.value)
        }

    @Test
    fun `a new code replaces the shown one`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val vm = viewModel()
            val before = vm.groupsState().selected.inviteCode
            vm.onEvent(FriendsEvent.GetNewCode)
            val after = vm.groupsState().selected.inviteCode
            assertTrue(before != after && InviteCode.isValid(after))
        }

    @Test
    fun `rename saves a trimmed name and closes the sheet`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val vm = viewModel()
            vm.onEvent(FriendsEvent.OpenRename)
            vm.onEvent(FriendsEvent.RenameText("  Early Birds "))
            vm.onEvent(FriendsEvent.SaveRename)
            assertEquals("Early Birds", vm.groupsState().selected.name)
            assertEquals(FriendsSheet.None, vm.groupsState().sheet)
        }

    @Test
    fun `my row is refreshed from the local progress on resume`() =
        runTest {
            val id = groups.createGroup("Night Owls", status("Sam", day = 2, kept = 1))
            val vm = viewModel()
            vm.onResume()
            val me =
                vm
                    .groupsState()
                    .selected.members
                    .single { it.isMe }
            assertEquals(9, me.day)
            assertEquals(8, me.daysKept)
            assertEquals(id, vm.groupsState().selected.id)
        }
}
