package com.thirtydayreset.app.feature.settings

import com.thirtydayreset.core.data.FakeBlockedAppRepository
import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.KeyKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BlockedAppsViewModelTest : MainDispatcherTest() {
    private val blocked = FakeBlockedAppRepository()
    private val keys = FakeKeyRepository()
    private val reddit = InstalledApp("com.example.reddit", "Reddit")
    private val maps = InstalledApp("com.example.maps", "Maps")
    private val installed = InstalledApps { listOf(reddit, maps) }

    private suspend fun packages() = blocked.observePackages().first()

    @Test
    fun `lists installed apps as not blocked until they are added`() =
        runTest {
            val vm = BlockedAppsViewModel(blocked, keys, installed)
            keepActive(vm.state)
            assertFalse(vm.state.value.loading)
            assertEquals(listOf(maps, reddit), vm.state.value.notBlocked)
            assertEquals(emptyList(), vm.state.value.blocked)
        }

    @Test
    fun `adding an app is instant and needs no key`() =
        runTest {
            keys.pair(KeyKind.NFC_TAG, "abc123")
            val vm = BlockedAppsViewModel(blocked, keys, installed)
            keepActive(vm.state)
            vm.onAdd(reddit)
            assertEquals(setOf(reddit.packageName), packages())
            assertEquals(listOf(reddit), vm.state.value.blocked)
            assertEquals(listOf(maps), vm.state.value.notBlocked)
            assertNull(vm.state.value.gate)
        }

    @Test
    fun `removing an app opens the sheet and only the right key removes it`() =
        runTest {
            keys.pair(KeyKind.NFC_TAG, "abc123")
            blocked.add(reddit.packageName, reddit.label)
            val vm = BlockedAppsViewModel(blocked, keys, installed)
            keepActive(vm.state)

            vm.onRemove(reddit)
            assertNotNull(vm.state.value.gate)
            assertEquals("Reddit", vm.state.value.gateApp)
            assertEquals(setOf(reddit.packageName), packages())

            vm.onKeyRead("someone-elses-tag")
            assertEquals(setOf(reddit.packageName), packages())

            vm.onKeyRead("abc123")
            assertEquals(emptySet(), packages())
            assertNull(vm.state.value.gate)
        }

    @Test
    fun `cancelling the sheet keeps the app blocked`() =
        runTest {
            keys.pair(KeyKind.NFC_TAG, "abc123")
            blocked.add(reddit.packageName, reddit.label)
            val vm = BlockedAppsViewModel(blocked, keys, installed)
            keepActive(vm.state)
            vm.onRemove(reddit)
            vm.onGateCancel()
            assertEquals(setOf(reddit.packageName), packages())
            assertNull(vm.state.value.gate)
        }

    @Test
    fun `an app that is blocked but no longer installed is still listed`() =
        runTest {
            blocked.add("com.example.gone", "Gone App")
            val vm = BlockedAppsViewModel(blocked, keys, installed)
            keepActive(vm.state)
            assertEquals(
                listOf("Gone App"),
                vm.state.value.blocked
                    .map { it.label },
            )
        }

    @Test
    fun `without access the key sheet offers no emergency unlock`() =
        runTest {
            val access = MutableStateFlow(true)
            val vm = BlockedAppsViewModel(blocked, keys, installed, access)
            keepActive(vm.state)
            assertEquals(true, vm.state.value.showEmergency)

            access.value = false
            assertEquals(false, vm.state.value.showEmergency)
        }
}
