package com.thirtydayreset.app.feature.home

import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.SubscriptionStatus
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.DayState
import com.thirtydayreset.core.data.FakeBlockedAppRepository
import com.thirtydayreset.core.data.FakeCheckInRepository
import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.FakeLetterRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.FakeUnlockRepository
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.UnlockSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.thirtydayreset.app.R.string as S

private class MutableClock(
    var now: Instant,
    private val zone: ZoneId = ZoneOffset.UTC,
) : Clock() {
    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)

    override fun instant(): Instant = now
}

private class FakeDeviceClock(
    var elapsed: Long = 0L,
    var boot: Int = 1,
) : DeviceClock {
    override fun elapsedRealtimeMs(): Long = elapsed

    override fun bootCount(): Int = boot
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val start = LocalDate.parse("2027-01-02")
    private val noon = Instant.parse("2027-01-02T12:00:00Z")

    private val reset = FakeResetRepository()
    private val checkIns = FakeCheckInRepository()
    private val letters = FakeLetterRepository()
    private val keys = FakeKeyRepository()
    private val apps = FakeBlockedAppRepository()
    private val unlocks = FakeUnlockRepository()
    private val clock = MutableClock(noon)
    private val device = FakeDeviceClock()
    private var blockingOn = true

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        resetRepo: ResetRepository = reset,
        subscription: Flow<SubscriptionStatus> = flowOf(SubscriptionStatus.None),
        access: Flow<Boolean> = flowOf(true),
    ): HomeViewModel {
        val vm =
            HomeViewModel(
                reset = resetRepo,
                checkIns = checkIns,
                letters = letters,
                keys = keys,
                blockedApps = apps,
                unlocks = unlocks,
                blocking = { blockingOn },
                device = device,
                clock = clock,
                ticks = emptyFlow(),
                subscription = subscription,
                access = access,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
        return vm
    }

    private fun HomeViewModel.content(): HomeUiState.Content = assertIs<HomeUiState.Content>(state.value)

    private suspend fun startOn(
        date: LocalDate,
        unlockMinutes: Int = 15,
    ) = reset.startPlan(date, unlockMinutes)

    @Test
    fun `before a plan exists the screen stays on the empty first frame`() =
        runTest {
            val vm = viewModel()
            assertEquals(HomeUiState.Loading, vm.state.value)
        }

    @Test
    fun `day one shows the welcome state with no days kept`() =
        runTest {
            startOn(start)
            val state = viewModel().content()
            assertEquals(HomePhase.ACTIVE, state.phase)
            assertEquals(1, state.currentDay)
            assertEquals(0, state.daysKept)
            assertTrue(state.isDayOne)
            assertFalse(state.checkedInToday)
            assertEquals(DayState.TODAY, state.days.first())
        }

    @Test
    fun `a check-in before the 4 am boundary counts for the evening before`() =
        runTest {
            startOn(start)
            clock.now = Instant.parse("2027-01-04T01:00:00Z")
            val vm = viewModel()
            vm.onEvent(HomeEvent.OpenCheckIn)
            vm.onEvent(HomeEvent.SelectMood(CheckInMood.KEPT))
            vm.onEvent(HomeEvent.SubmitCheckIn)
            assertEquals(CheckInMood.KEPT, checkIns.get(LocalDate.parse("2027-01-03"))?.mood)
            assertNull(checkIns.get(LocalDate.parse("2027-01-04")))
            assertEquals(2, vm.content().currentDay)
        }

    @Test
    fun `between midnight and the day change Today says when the day changes`() =
        runTest {
            startOn(start)
            clock.now = Instant.parse("2027-01-04T01:00:00Z")
            val state = viewModel().content()
            assertEquals(LocalDate.parse("2027-01-03"), state.today)
            assertEquals(Instant.parse("2027-01-04T04:00:00Z").toEpochMilli(), state.dayChangesAtMs)
        }

    @Test
    fun `outside those hours there is no day change notice`() =
        runTest {
            startOn(start)
            for (time in listOf("2027-01-03T04:00:00Z", "2027-01-03T12:00:00Z", "2027-01-03T23:59:00Z")) {
                clock.now = Instant.parse(time)
                assertNull(viewModel().content().dayChangesAtMs, time)
            }
        }

    @Test
    fun `mostly counts as kept and the confirmation says how many are kept so far`() =
        runTest {
            startOn(start)
            val vm = viewModel()
            vm.onEvent(HomeEvent.OpenCheckIn)
            vm.onEvent(HomeEvent.SelectMood(CheckInMood.MOSTLY))
            vm.onEvent(HomeEvent.ChangeNote("slow evening"))
            vm.onEvent(HomeEvent.SubmitCheckIn)

            val state = vm.content()
            assertEquals(1, state.daysKept)
            assertTrue(state.checkedInToday)
            val sheet = assertIs<HomeSheet.CheckIn>(state.sheet)
            assertEquals(CheckInConfirmation(CheckInMood.MOSTLY, dayNumber = 1, daysKept = 1), sheet.confirmation)
            assertEquals("slow evening", checkIns.get(start)?.note)

            vm.onEvent(HomeEvent.DismissSheet)
            assertEquals(HomeSheet.None, vm.content().sheet)
        }

    @Test
    fun `check-in needs a choice and the note stops at 140 characters`() =
        runTest {
            startOn(start)
            val vm = viewModel()
            vm.onEvent(HomeEvent.OpenCheckIn)
            vm.onEvent(HomeEvent.SubmitCheckIn)
            assertNull(checkIns.get(start))

            vm.onEvent(HomeEvent.ChangeNote("x".repeat(200)))
            val sheet = assertIs<HomeSheet.CheckIn>(vm.content().sheet)
            assertEquals(NOTE_MAX_LENGTH, sheet.note.length)
            assertFalse(sheet.canSubmit)
        }

    @Test
    fun `a blank note is saved as no note`() =
        runTest {
            startOn(start)
            val vm = viewModel()
            vm.onEvent(HomeEvent.OpenCheckIn)
            vm.onEvent(HomeEvent.SelectMood(CheckInMood.MISSED))
            vm.onEvent(HomeEvent.ChangeNote("   "))
            vm.onEvent(HomeEvent.SubmitCheckIn)
            assertNull(checkIns.get(start)?.note)
            assertEquals(DayState.MISSED, vm.content().days.first())
        }

    @Test
    fun `changing today's check-in starts from the saved answer`() =
        runTest {
            startOn(start)
            checkIns.checkIn(start, CheckInMood.MISSED, "rough")
            val vm = viewModel()
            vm.onEvent(HomeEvent.ChangeTodayCheckIn)
            val sheet = assertIs<HomeSheet.CheckIn>(vm.content().sheet)
            assertEquals(CheckInMood.MISSED, sheet.mood)
            assertEquals("rough", sheet.note)
        }

    @Test
    fun `missed yesterday shows a calm card once and Okay dismisses it`() =
        runTest {
            startOn(start)
            clock.now = Instant.parse("2027-01-04T12:00:00Z") // day 3, day 2 had no check-in
            val vm = viewModel()
            assertTrue(vm.content().showMissedYesterday)
            assertEquals(3, vm.content().currentDay)
            vm.onEvent(HomeEvent.DismissMissedYesterday)
            assertFalse(vm.content().showMissedYesterday)
        }

    @Test
    fun `there is no card when yesterday was kept`() =
        runTest {
            startOn(start)
            checkIns.checkIn(start, CheckInMood.MOSTLY)
            clock.now = Instant.parse("2027-01-03T12:00:00Z")
            assertFalse(viewModel().content().showMissedYesterday)
        }

    @Test
    fun `the status card shows locked apps and where the sticker is`() =
        runTest {
            startOn(start)
            apps.add("a.b", "A")
            apps.add("c.d", "C")
            keys.pair(KeyKind.NFC_TAG, "abc")
            keys.setLocationLabel("kitchen drawer")
            val status = viewModel().content().lockStatus
            assertEquals(LockStatus.Locked(appCount = 2, keyLocation = "kitchen drawer"), status)
        }

    @Test
    fun `unlocked shows the minutes left and Lock now closes the window`() =
        runTest {
            startOn(start)
            val now = noon.toEpochMilli()
            unlocks.startUnlock(now - 3 * 60_000L, now + 12 * 60_000L + 1, UnlockSource.KEY)
            val vm = viewModel()
            assertEquals(LockStatus.Unlocked(untilMs = now + 12 * 60_000L + 1, minutesLeft = 13), vm.content().lockStatus)

            vm.onEvent(HomeEvent.LockNow)
            assertIs<LockStatus.Locked>(vm.content().lockStatus)
        }

    private suspend fun keepBlockingAfterDay30() {
        startOn(start)
        apps.add("a.b", "A")
        reset.markKeptBlocking()
        clock.now = Instant.parse("2027-02-05T12:00:00Z")
    }

    @Test
    fun `keeping blocking shows the lock and the warnings without counting days`() =
        runTest {
            keepBlockingAfterDay30()
            blockingOn = false
            val state = viewModel(subscription = flowOf(SubscriptionStatus.Expired)).content()
            assertEquals(HomePhase.KEPT_BLOCKING, state.phase)
            assertIs<LockStatus.Locked>(state.lockStatus)
            assertTrue(state.blockingPaused)
            assertEquals(SubscriptionBanner.ENDED, state.subscriptionBanner)
            assertFalse(state.showMissedYesterday)
        }

    @Test
    fun `after day 30 the lock and the warnings stay until a choice is made`() =
        runTest {
            startOn(start)
            apps.add("a.b", "A")
            clock.now = Instant.parse("2027-02-05T12:00:00Z")
            blockingOn = false
            val state = viewModel(subscription = flowOf(SubscriptionStatus.Expired)).content()
            assertEquals(HomePhase.FINISHED, state.phase)
            assertIs<LockStatus.Locked>(state.lockStatus)
            assertTrue(state.blockingPaused)
            assertEquals(SubscriptionBanner.ENDED, state.subscriptionBanner)
        }

    @Test
    fun `without access kept blocking reads as paused`() =
        runTest {
            keepBlockingAfterDay30()
            assertEquals(LockStatus.Paused, viewModel(access = flowOf(false)).content().lockStatus)
        }

    @Test
    fun `an open unlock window shows while blocking is kept`() =
        runTest {
            keepBlockingAfterDay30()
            val now = clock.millis()
            unlocks.startUnlock(now, now + 60_000, UnlockSource.KEY)
            assertIs<LockStatus.Unlocked>(viewModel().content().lockStatus)
        }

    @Test
    fun `ending my reset also ends kept blocking`() =
        runTest {
            keepBlockingAfterDay30()
            device.elapsed = 500_000_000L
            reset.requestEnd(clock.millis() - CoolingOff.WAIT_MS - 1_000L, device.elapsed - CoolingOff.WAIT_MS - 1_000L, device.boot)
            assertEquals(HomePhase.ENDED, viewModel().content().phase)
            assertEquals(ResetStatus.ENDED, reset.getPlan()?.status)
        }

    @Test
    fun `taking a break shows the finished 30 days`() =
        runTest {
            keepBlockingAfterDay30()
            reset.markCompleted(clock.millis())
            val state = viewModel().content()
            assertEquals(HomePhase.FINISHED, state.phase)
            assertNull(state.lockStatus)
        }

    @Test
    fun `an emergency wait shows the remaining hours and minutes`() =
        runTest {
            startOn(start)
            val now = noon.toEpochMilli()
            val requestedAt = now - (5 * 60 + 30) * 60_000L // 5 h 30 min ago
            device.elapsed = 100_000_000L
            unlocks.requestEmergency(requestedAt, device.elapsed - (5 * 60 + 30) * 60_000L, device.boot, requestedAt + CoolingOff.WAIT_MS)
            assertEquals(LockStatus.EmergencyWait(hours = 18, minutes = 30), viewModel().content().lockStatus)
        }

    @Test
    fun `a pending end request shows the wait and Cancel brings the normal card back`() =
        runTest {
            startOn(start)
            apps.add("a.b", "A")
            val now = noon.toEpochMilli()
            device.elapsed = 50_000_000L
            reset.requestEnd(now - 60 * 60_000L, device.elapsed - 60 * 60_000L, device.boot)
            val vm = viewModel()
            assertEquals(LockStatus.EndWait(hours = 23, minutes = 0), vm.content().lockStatus)

            vm.onEvent(HomeEvent.CancelEnd)
            assertIs<LockStatus.Locked>(vm.content().lockStatus)
            assertEquals(ResetStatus.ACTIVE, reset.getPlan()?.status)
        }

    @Test
    fun `when the end wait is over the reset ends and Today says so`() =
        runTest {
            startOn(start)
            val now = noon.toEpochMilli()
            device.elapsed = 500_000_000L
            reset.requestEnd(now - CoolingOff.WAIT_MS - 1_000L, device.elapsed - CoolingOff.WAIT_MS - 1_000L, device.boot)
            val state = viewModel().content()
            assertEquals(HomePhase.ENDED, state.phase)
            assertEquals(ResetStatus.ENDED, reset.getPlan()?.status)
            assertEquals(LocalDate.parse("2027-01-02"), state.endedOn)
        }

    @Test
    fun `changing the phone clock does not shorten the end wait`() =
        runTest {
            startOn(start)
            val now = noon.toEpochMilli()
            device.elapsed = 500_000_000L
            // The wall clock says 2 days passed, the monotonic clock says 1 hour.
            reset.requestEnd(now - 2 * CoolingOff.WAIT_MS, device.elapsed - 60 * 60_000L, device.boot)
            val state = viewModel().content()
            assertEquals(HomePhase.ACTIVE, state.phase)
            assertIs<LockStatus.EndWait>(state.lockStatus)
        }

    @Test
    fun `an ended reset shows the letter as sealed until its date`() =
        runTest {
            startOn(start)
            letters.save(LetterKind.DAY1, "private words", start.plusDays(29), listOf("a line"))
            reset.markEnded(noon.toEpochMilli())
            val state = viewModel().content()
            assertEquals(HomePhase.ENDED, state.phase)
            assertEquals(LetterCardState.SealedUntil(start.plusDays(29)), state.letter)
        }

    @Test
    fun `the letter card counts the days and never carries the text`() =
        runTest {
            startOn(start)
            letters.save(LetterKind.DAY1, "private words that stay sealed", start.plusDays(29), listOf("a line"))
            val state = viewModel().content()
            assertEquals(LetterCardState.Sealed(start.plusDays(29), daysUntil = 29), state.letter)
            assertFalse(state.toString().contains("private words"))
        }

    @Test
    fun `after the last day the calendar is frozen and the letter can be read again`() =
        runTest {
            startOn(start)
            letters.save(LetterKind.DAY1, "text", start.plusDays(29), listOf("a line"))
            clock.now = Instant.parse("2027-02-05T12:00:00Z")
            val state = viewModel().content()
            assertEquals(HomePhase.FINISHED, state.phase)
            assertIs<LetterCardState.ReadAgain>(state.letter)
            assertEquals(30, state.currentDay)
        }

    @Test
    fun `blocking paused follows the engine and is re-read on resume`() =
        runTest {
            startOn(start)
            val vm = viewModel()
            assertFalse(vm.content().blockingPaused)
            blockingOn = false
            vm.onResume()
            assertTrue(vm.content().blockingPaused)
            blockingOn = true
            vm.onResume()
            assertFalse(vm.content().blockingPaused)
        }

    @Test
    fun `the subscription banner follows the subscription state`() =
        runTest {
            startOn(start)
            val expectations =
                mapOf(
                    SubscriptionStatus.None to null,
                    SubscriptionStatus.Pending to null,
                    SubscriptionStatus.Trial(Plan.YEARLY, noon.plusSeconds(60)) to null,
                    SubscriptionStatus.Active(Plan.MONTHLY, noon.plusSeconds(60)) to null,
                    SubscriptionStatus.Expired to SubscriptionBanner.ENDED,
                    SubscriptionStatus.GracePeriod(Plan.YEARLY) to SubscriptionBanner.PAYMENT_PROBLEM,
                    SubscriptionStatus.OnHold(Plan.YEARLY) to SubscriptionBanner.ACCOUNT_HOLD,
                )
            for ((status, banner) in expectations) {
                assertEquals(banner, viewModel(subscription = flowOf(status)).content().subscriptionBanner, status.toString())
            }
        }

    @Test
    fun `someone who never subscribed is told how to turn blocking on`() =
        runTest {
            startOn(start)
            val vm = viewModel(subscription = flowOf(SubscriptionStatus.None), access = flowOf(false))
            assertEquals(SubscriptionBanner.NOT_STARTED, vm.content().subscriptionBanner)
        }

    @Test
    fun `the evening line depends on the local time`() =
        runTest {
            startOn(start)
            clock.now = Instant.parse("2027-01-02T19:00:00Z")
            assertTrue(viewModel().content().isEvening)
            clock.now = Instant.parse("2027-01-02T10:00:00Z")
            assertFalse(viewModel().content().isEvening)
        }

    @Test
    fun `tapping a day opens its sheet, and only today and yesterday can change`() =
        runTest {
            startOn(start)
            checkIns.checkIn(start, CheckInMood.KEPT, "first night")
            clock.now = Instant.parse("2027-01-05T12:00:00Z") // day 4
            val vm = viewModel()

            vm.onEvent(HomeEvent.OpenDay(start))
            val old = assertIs<HomeSheet.DayDetail>(vm.content().sheet)
            assertEquals(DayState.KEPT, old.state)
            assertEquals("first night", old.note)
            assertFalse(old.canChange)

            vm.onEvent(HomeEvent.OpenDay(LocalDate.parse("2027-01-04")))
            assertTrue(assertIs<HomeSheet.DayDetail>(vm.content().sheet).canChange)

            vm.onEvent(HomeEvent.OpenDay(LocalDate.parse("2027-01-05")))
            assertTrue(assertIs<HomeSheet.DayDetail>(vm.content().sheet).canChange)

            vm.onEvent(HomeEvent.OpenDay(LocalDate.parse("2027-01-20")))
            val future = assertIs<HomeSheet.DayDetail>(vm.content().sheet)
            assertEquals(DayState.UPCOMING, future.state)
            assertFalse(future.canChange)
            assertEquals(19, future.dayNumber)
        }

    @Test
    fun `changing yesterday's check-in saves it for yesterday`() =
        runTest {
            startOn(start)
            clock.now = Instant.parse("2027-01-03T12:00:00Z") // day 2
            val vm = viewModel()
            vm.onEvent(HomeEvent.OpenDay(start))
            vm.onEvent(HomeEvent.ChangeCheckIn(start))
            vm.onEvent(HomeEvent.SelectMood(CheckInMood.KEPT))
            vm.onEvent(HomeEvent.SubmitCheckIn)
            assertEquals(CheckInMood.KEPT, checkIns.get(start)?.mood)
            assertNull(checkIns.get(LocalDate.parse("2027-01-03")))
            assertEquals(1, vm.content().daysKept)
        }

    @Test
    fun `a failure reading local data shows the error state and never throws`() =
        runTest {
            val failing =
                object : ResetRepository by FakeResetRepository() {
                    override fun observePlan(): Flow<com.thirtydayreset.core.data.ResetPlan?> = flow { throw IOException("disk") }
                }
            assertEquals(HomeUiState.Error, viewModel(failing).state.value)
        }

    @Test
    fun `without access Today says blocking is paused and locks nothing`() =
        runTest {
            startOn(start)
            apps.add("a.b", "A")
            blockingOn = false
            val access = MutableStateFlow(false)
            val vm = viewModel(subscription = flowOf(SubscriptionStatus.Expired), access = access)

            val state = vm.content()
            assertEquals(LockStatus.Paused, state.lockStatus)
            assertEquals(SubscriptionBanner.ENDED, state.subscriptionBanner)
            // The permission banner would promise blocking that turning it on cannot bring back.
            assertFalse(state.blockingPaused)

            access.value = true
            assertIs<LockStatus.Locked>(vm.content().lockStatus)
            assertTrue(vm.content().blockingPaused)
        }

    @Test
    fun `without access an open window and an emergency wait read as paused`() =
        runTest {
            startOn(start)
            val now = noon.toEpochMilli()
            unlocks.startUnlock(now - 60_000L, now + 60_000L, UnlockSource.KEY)
            unlocks.requestEmergency(now, device.elapsed, device.boot, now + CoolingOff.WAIT_MS)
            val access = MutableStateFlow(false)
            val vm = viewModel(access = access)
            assertEquals(LockStatus.Paused, vm.content().lockStatus)

            unlocks.endUnlock(now)
            access.value = true
            assertIs<LockStatus.EmergencyWait>(vm.content().lockStatus)
        }

    @Test
    fun `without access the end wait can still be cancelled and check-ins still work`() =
        runTest {
            startOn(start)
            val now = noon.toEpochMilli()
            device.elapsed = 50_000_000L
            reset.requestEnd(now - 60 * 60_000L, device.elapsed - 60 * 60_000L, device.boot)
            val vm = viewModel(access = flowOf(false))
            assertEquals(LockStatus.EndWait(hours = 23, minutes = 0, blockingOff = true), vm.content().lockStatus)

            vm.onEvent(HomeEvent.CancelEnd)
            assertEquals(LockStatus.Paused, vm.content().lockStatus)

            vm.onEvent(HomeEvent.OpenCheckIn)
            vm.onEvent(HomeEvent.SelectMood(CheckInMood.KEPT))
            vm.onEvent(HomeEvent.SubmitCheckIn)
            assertEquals(CheckInMood.KEPT, checkIns.get(start)?.mood)
        }

    @Test
    fun `only kept blocking with access changes what the end wait says`() =
        runTest {
            startOn(start)
            reset.requestEnd(noon.toEpochMilli(), device.elapsed, device.boot)
            val access = MutableStateFlow(true)
            val vm = viewModel(access = access)

            fun texts() = (vm.content().lockStatus as LockStatus.EndWait).let { listOf(it.title, it.cancelledText) }
            val usual = listOf(S.hm01_status_end_title, S.hm01_snackbar_reset_continues)

            assertEquals(usual, texts())
            access.value = false
            assertEquals(usual, texts())
            reset.markKeptBlocking()
            assertEquals(usual, texts())
            access.value = true
            assertEquals(listOf(S.hm01_status_end_title_kept, S.hm01_snackbar_blocking_stays), texts())
        }
}
