package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.remote.GroupRepository
import com.thirtydayreset.core.remote.InMemoryGroupRepository
import com.thirtydayreset.core.remote.InviteCode
import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import com.thirtydayreset.core.remote.Synced
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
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

    private fun TestScope.viewModel(repository: GroupRepository = groups): FriendsViewModel {
        val vm = FriendsViewModel(repository, myStatus, clock, ticks = emptyFlow())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
        return vm
    }

    private fun FriendsViewModel.groupsState() = assertIs<FriendsUiState.InGroups>(state.value)

    /** The in-memory groups behind a network that can be cut, and a sign-in or listener that can fail. */
    private inner class FlakyGroups : GroupRepository by groups {
        val offline = MutableStateFlow(false)
        var signInFails = false
        var loadFails = false
        var uncachedId: String? = null

        override suspend fun ensureSignedIn(): String = if (signInFails) throw IOException() else groups.ensureSignedIn()

        override fun observeMyGroupsSynced() =
            combine(groups.observeMyGroups(), offline) { list, cached ->
                if (loadFails) throw IOException()
                Synced(list, cached)
            }

        override fun observeMembersSynced(groupId: String) =
            combine(groups.observeMembers(groupId), offline) { list, cached ->
                Synced(if (cached && groupId == uncachedId) emptyList() else list, cached)
            }
    }

    @Test
    fun `a failed load shows the error, and pulling down loads again`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val flaky = FlakyGroups().apply { loadFails = true }
            val vm = viewModel(flaky)
            assertEquals(FriendsUiState.Error, vm.state.value)
            flaky.loadFails = false
            vm.onEvent(FriendsEvent.Retry)
            assertEquals("Night Owls", vm.groupsState().selected.name)
        }

    @Test
    fun `a failed sign-in shows the error, and coming back to the tab tries again`() =
        runTest {
            val flaky = FlakyGroups().apply { signInFails = true }
            val vm = viewModel(flaky)
            assertEquals(FriendsUiState.Error, vm.state.value)
            flaky.signInFails = false
            vm.onResume()
            assertEquals(FriendsUiState.Empty, vm.state.value)
        }

    @Test
    fun `offline keeps the cached group with the last server time, until back online`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val flaky = FlakyGroups()
            val vm = viewModel(flaky)
            val lastUpdate = clock.now
            clock.now = lastUpdate.plusSeconds(600)
            flaky.offline.value = true
            assertNull(vm.groupsState().offline) // cached data alone is normal for a moment
            advanceUntilIdle()
            assertEquals(OfflineNotice(lastUpdate), vm.groupsState().offline)
            flaky.offline.value = false
            assertNull(vm.groupsState().offline)
        }

    @Test
    fun `after a fresh start offline there is no last update time`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val vm = viewModel(FlakyGroups().apply { offline.value = true })
            assertNull(vm.groupsState().offline)
            advanceUntilIdle()
            assertEquals(OfflineNotice(null), vm.groupsState().offline)
        }

    @Test
    fun `an empty cache is loading then offline, never the empty tab`() =
        runTest {
            val vm = viewModel(FlakyGroups().apply { offline.value = true })
            assertEquals(FriendsUiState.Loading, vm.state.value)
            advanceUntilIdle()
            assertEquals(FriendsUiState.Offline, vm.state.value)
        }

    @Test
    fun `offline, a group with no cached members keeps the switcher`() =
        runTest {
            groups.createGroup("Night Owls", status("Sam"))
            val other = groups.createGroup("Cousins", status("Sam"))
            val flaky = FlakyGroups().apply { uncachedId = other }
            val vm = viewModel(flaky)
            flaky.offline.value = true
            vm.onEvent(FriendsEvent.SelectGroup(other))
            advanceUntilIdle()
            val s = vm.groupsState()
            assertEquals(2, s.groups.size)
            assertEquals(emptyList(), s.selected.members)
            assertEquals(OfflineNotice(null), s.offline)
        }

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
