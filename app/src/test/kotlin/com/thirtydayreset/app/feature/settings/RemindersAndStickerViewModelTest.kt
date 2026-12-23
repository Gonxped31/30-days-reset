package com.thirtydayreset.app.feature.settings

import app.cash.turbine.test
import com.thirtydayreset.app.reminders.FakeReminderSettings
import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.KeyKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RemindersViewModelTest : MainDispatcherTest() {
    private val settings = FakeReminderSettings()

    @Test
    fun `defaults to 20 00 and on`() =
        runTest {
            val vm = RemindersViewModel(settings)
            keepActive(vm.state)
            assertEquals(LocalTime.of(20, 0), vm.state.value.time)
            assertTrue(vm.state.value.enabled)
        }

    @Test
    fun `changing the time keeps the switch and the other way round`() =
        runTest {
            val vm = RemindersViewModel(settings)
            keepActive(vm.state)
            vm.onEnabledChange(false)
            vm.onTimeChange(LocalTime.of(21, 30))
            assertEquals(LocalTime.of(21, 30), settings.time.first())
            assertFalse(settings.enabled.first())
            vm.onEnabledChange(true)
            assertEquals(LocalTime.of(21, 30), settings.time.first())
            assertTrue(settings.enabled.first())
        }

    @Test
    fun `each notification switch changes only its own setting`() =
        runTest {
            val vm = RemindersViewModel(settings)
            keepActive(vm.state)
            vm.onHeadsUpChange(false)
            assertFalse(vm.state.value.headsUp)
            assertTrue(vm.state.value.encouragement)
            vm.onEncouragementChange(false)
            vm.onHeadsUpChange(true)
            assertTrue(vm.state.value.headsUp)
            assertFalse(vm.state.value.encouragement)
            assertTrue(vm.state.value.enabled)
            assertEquals(LocalTime.of(20, 0), vm.state.value.time)
        }

    @Test
    fun `reports when notifications are switched off in the system`() =
        runTest {
            val vm = RemindersViewModel(settings)
            keepActive(vm.state)
            vm.onNotificationsChecked(false)
            assertFalse(vm.state.value.notificationsAllowed)
            vm.onNotificationsChecked(true)
            assertTrue(vm.state.value.notificationsAllowed)
        }
}

class StickerViewModelTest : MainDispatcherTest() {
    private val keys = FakeKeyRepository()

    @Test
    fun `saves the location label`() =
        runTest {
            keys.pair(KeyKind.NFC_TAG, "abc")
            val vm = StickerViewModel(keys, ZoneOffset.UTC)
            keepActive(vm.state)
            vm.onSaveLocation("  Bookshelf ")
            assertEquals("Bookshelf", vm.state.value.location)
            assertNotNull(vm.state.value.pairedOn)
        }

    @Test
    fun `emergency unlock is hidden without access`() =
        runTest {
            val access = MutableStateFlow(false)
            val vm = StickerViewModel(keys, ZoneOffset.UTC, access)
            assertFalse(vm.state.value.showEmergency)
            keepActive(vm.state)
            assertFalse(vm.state.value.showEmergency)
            access.value = true
            assertTrue(vm.state.value.showEmergency)
        }

    @Test
    fun `re-pairing needs the current key`() =
        runTest {
            keys.pair(KeyKind.NFC_TAG, "abc")
            val vm = StickerViewModel(keys, ZoneOffset.UTC)
            keepActive(vm.state)
            vm.effects.test {
                vm.onRePair(RePair.STICKER)
                assertNotNull(vm.state.value.gate)
                vm.onKeyRead("wrong")
                expectNoEvents()
                vm.onKeyRead("abc")
                assertEquals(StickerEffect.StartPairing(RePair.STICKER), awaitItem())
            }
        }

    @Test
    fun `with no key paired re-pairing starts at once`() =
        runTest {
            val vm = StickerViewModel(keys, ZoneOffset.UTC)
            vm.effects.test {
                vm.onRePair(RePair.QR)
                assertEquals(StickerEffect.StartPairing(RePair.QR), awaitItem())
            }
        }

    @Test
    fun `cancelling the sheet starts nothing`() =
        runTest {
            keys.pair(KeyKind.QR_CODE, "abc")
            val vm = StickerViewModel(keys, ZoneOffset.UTC)
            keepActive(vm.state)
            vm.effects.test {
                vm.onRePair(RePair.STICKER)
                vm.onGateCancel()
                expectNoEvents()
            }
        }
}
