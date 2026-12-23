package com.thirtydayreset.app.feature.settings

import com.thirtydayreset.app.appearance.FakeThemeSettings
import com.thirtydayreset.app.billing.FakeSubscriptionRepository
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.SubscriptionRepository
import com.thirtydayreset.app.billing.SubscriptionStatus
import com.thirtydayreset.app.reminders.FakeReminderSettings
import com.thirtydayreset.core.data.FakeBlockedAppRepository
import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.thirtydayreset.app.R.string as S

class SettingsViewModelTest : MainDispatcherTest() {
    private val reset = FakeResetRepository()
    private val apps = FakeBlockedAppRepository()
    private val keys = FakeKeyRepository()
    private val reminders = FakeReminderSettings()
    private val theme = FakeThemeSettings()
    private val clock = FakeSettingsClock()
    private var permissionOn = true

    private fun viewModel(subscription: SubscriptionRepository? = null) =
        SettingsViewModel(reset, apps, keys, reminders, theme, clock, OneTick, "1.2.3", subscription) { permissionOn }

    @Test
    fun `without Play Billing the Plan row has nothing to say or open`() =
        runTest {
            val vm = viewModel()
            keepActive(vm.state)
            assertNull(vm.state.value.plan)
        }

    @Test
    fun `the Plan row follows the subscription`() =
        runTest {
            val subscription = FakeSubscriptionRepository(initialStatus = SubscriptionStatus.Active(Plan.YEARLY, null))
            val vm = viewModel(subscription)
            keepActive(vm.state)
            assertEquals(PlanSummary(PlanText.PlanName(Plan.YEARLY), PlanDestination.DETAILS), vm.state.value.plan)

            subscription.setStatus(SubscriptionStatus.Expired)
            assertEquals(PlanSummary(PlanText.NotSubscribed, PlanDestination.PAYWALL), vm.state.value.plan)
        }

    @Test
    fun `the theme row follows the saved choice`() =
        runTest {
            val vm = viewModel()
            keepActive(vm.state)
            assertEquals(ThemeMode.System, vm.state.value.themeMode)

            theme.set(ThemeMode.Night)
            assertEquals(ThemeMode.Night, vm.state.value.themeMode)
        }

    @Test
    fun `summarises the reset, apps, key and reminder`() =
        runTest {
            reset.startPlan(LocalDate.of(2027, 1, 2), unlockMinutes = 30)
            apps.add("a.b", "A")
            apps.add("c.d", "C")
            keys.pair(KeyKind.NFC_TAG, "abc")
            keys.setLocationLabel("hallway")
            reminders.set(LocalTime.of(21, 0), enabled = true)

            val vm = viewModel()
            keepActive(vm.state)
            val state = vm.state.value
            assertEquals(30, state.unlockMinutes)
            assertEquals(2, state.blockedAppCount)
            assertEquals(StickerSummary.Paired("hallway"), state.sticker)
            assertEquals(LocalTime.of(21, 0), state.reminderTime)
            assertTrue(state.remindersEnabled)
            assertNull(state.endWait)
            assertTrue(state.showEndReset)
            assertEquals("1.2.3", state.versionName)
        }

    @Test
    fun `shows the time left while the end of the reset is waiting`() =
        runTest {
            reset.startPlan(LocalDate.of(2027, 1, 2), unlockMinutes = 15)
            reset.requestEnd(clock.now, clock.elapsed, clock.boot)
            clock.advance(60 * 60_000L)
            val vm = viewModel()
            keepActive(vm.state)
            assertEquals(WaitRemaining(23, 0), vm.state.value.endWait)
        }

    @Test
    fun `keeps End my reset while blocking is kept`() =
        runTest {
            reset.startPlan(LocalDate.of(2027, 1, 2), unlockMinutes = 15)
            reset.markKeptBlocking()
            val vm = viewModel()
            keepActive(vm.state)
            assertTrue(vm.state.value.showEndReset)
        }

    @Test
    fun `hides End my reset once the reset has ended`() =
        runTest {
            reset.startPlan(LocalDate.of(2027, 1, 2), unlockMinutes = 15)
            reset.markEnded(atMs = 1)
            val vm = viewModel()
            keepActive(vm.state)
            assertFalse(vm.state.value.showEndReset)
        }

    @Test
    fun `re-reads the blocking permission when the screen resumes`() =
        runTest {
            val vm = viewModel()
            keepActive(vm.state)
            assertTrue(vm.state.value.accessibilityOn)
            permissionOn = false
            vm.onResumed()
            assertFalse(vm.state.value.accessibilityOn)
        }

    @Test
    fun `each state gets its own End my reset texts`() =
        runTest {
            reset.startPlan(LocalDate.of(2027, 1, 2), unlockMinutes = 15)
            val access = MutableStateFlow(true)
            val vm = SettingsViewModel(reset, apps, keys, reminders, theme, clock, OneTick, "1.2.3", access = access) { true }
            keepActive(vm.state)

            fun texts() = vm.state.value.let { listOf(it.endValue, it.endCancelledText) }

            assertEquals(listOf(S.st01_end_value, S.st11_cancelled), texts())
            access.value = false
            assertEquals(listOf(S.st01_end_value_off, S.st11_cancelled), texts())
            reset.markKeptBlocking()
            assertEquals(listOf(S.st01_end_value_off_kept, S.st11_cancelled), texts())
            access.value = true
            assertEquals(listOf(S.st01_end_value, S.st11_cancelled_kept), texts())
        }
}
