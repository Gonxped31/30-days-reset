package com.thirtydayreset.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.billing.SubscriptionStatus
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.data.BlockedApp
import com.thirtydayreset.core.data.BlockedAppRepository
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.CheckInRepository
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.EmergencyRequest
import com.thirtydayreset.core.data.EndRequest
import com.thirtydayreset.core.data.KeyRepository
import com.thirtydayreset.core.data.Letter
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.PairedKey
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ProgressCalculator
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.UnlockRepository
import com.thirtydayreset.core.data.UnlockWindow
import com.thirtydayreset.core.data.blocks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * State and actions for HM-01 Today and its two sheets. Every "what day is it" question goes
 * through [ProgramDay.dateOf] on the injected [clock]. Nothing here logs notes or letter text.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val reset: ResetRepository,
    private val checkIns: CheckInRepository,
    private val letters: LetterRepository,
    keys: KeyRepository,
    blockedApps: BlockedAppRepository,
    private val unlocks: UnlockRepository,
    private val blocking: BlockingStatus,
    private val device: DeviceClock,
    private val clock: Clock,
    ticks: Flow<Unit> = minuteTicks(),
    subscription: Flow<SubscriptionStatus> = flowOf(SubscriptionStatus.None),
    access: Flow<Boolean> = flowOf(true),
) : ViewModel() {
    private val sheet = MutableStateFlow<HomeSheet>(HomeSheet.None)
    private val missedYesterdayDismissedFor = MutableStateFlow<LocalDate?>(null)
    private val resumes = MutableStateFlow(0)
    private val retries = MutableStateFlow(0)

    // Latest values, so saving a check-in can say "That's {kept} so far." without waiting for the database.
    private var lastPlan: ResetPlan? = null
    private var lastCheckIns: Map<LocalDate, CheckInMood> = emptyMap()

    private val pulse: Flow<Unit> =
        combine(ticks.onStart { emit(Unit) }, resumes) { _, _ -> }

    private val content: Flow<HomeUiState> =
        combine(
            combine(reset.observePlan(), checkIns.observeAll(), reset.observeEndRequest(), letters.observe(LetterKind.DAY1)) {
                plan,
                done,
                endRequest,
                letter,
                ->
                CoreData(plan, done, endRequest, letter)
            },
            combine(
                keys.observeKey(),
                blockedApps.observeApps(),
                unlocks.observeUnlockedUntil(),
                unlocks.observeEmergency(),
                combine(subscription, access, ::Paid),
            ) {
                key,
                apps,
                unlockedUntil,
                emergency,
                paid,
                ->
                DeviceData(key, apps, unlockedUntil, emergency, paid.status, paid.hasAccess)
            },
            pulse,
            sheet,
            missedYesterdayDismissedFor,
        ) { core, devices, _, currentSheet, dismissedFor ->
            build(core, devices, currentSheet, dismissedFor)
        }

    val state: StateFlow<HomeUiState> =
        retries
            .flatMapLatest { content.catch { emit(HomeUiState.Error) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState.Loading)

    /** Call from ON_RESUME: the Accessibility service can be turned off while the app is away. */
    fun onResume() {
        resumes.update { it + 1 }
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.OpenCheckIn, HomeEvent.ChangeTodayCheckIn -> openCheckIn(todayDate())
            is HomeEvent.ChangeCheckIn -> openCheckIn(event.date)
            is HomeEvent.OpenDay -> openDay(event.date)
            is HomeEvent.SelectMood -> updateCheckInSheet { it.copy(mood = event.mood) }
            is HomeEvent.ChangeNote -> updateCheckInSheet { it.copy(note = event.note.take(NOTE_MAX_LENGTH)) }
            HomeEvent.SubmitCheckIn -> submitCheckIn()
            HomeEvent.DismissSheet -> sheet.value = HomeSheet.None
            HomeEvent.DismissMissedYesterday -> missedYesterdayDismissedFor.value = todayDate()
            HomeEvent.LockNow -> lockNow()
            HomeEvent.CancelEnd -> viewModelScope.launch { reset.cancelEnd() }
            HomeEvent.Retry -> retries.update { it + 1 }
            // Navigation is handled by the route.
            is HomeEvent.OpenTab,
            HomeEvent.TurnBlockingBackOn,
            HomeEvent.OpenEmergencyWait,
            HomeEvent.OpenLetter,
            HomeEvent.StartAnotherReset,
            HomeEvent.StartNewReset,
            HomeEvent.Resubscribe,
            HomeEvent.FixPayment,
            -> Unit
        }
    }

    private fun todayDate(): LocalDate = ProgramDay.dateOf(clock.instant(), clock.zone)

    private fun openCheckIn(date: LocalDate) {
        val plan = lastPlan ?: return
        viewModelScope.launch {
            val existing = checkIns.get(date)
            sheet.value =
                HomeSheet.CheckIn(
                    date = date,
                    dayNumber = dayNumber(plan, date),
                    mood = existing?.mood,
                    note = existing?.note.orEmpty(),
                )
        }
    }

    private fun openDay(date: LocalDate) {
        val plan = lastPlan ?: return
        val today = todayDate()
        val progress = ProgressCalculator.compute(plan.startDate, lastCheckIns, today, plan.lengthDays)
        val index = ChronoUnit.DAYS.between(plan.startDate, date).toInt()
        if (index !in progress.days.indices) return
        viewModelScope.launch {
            val existing = checkIns.get(date)
            val running = !progress.finished && plan.status != ResetStatus.ENDED && plan.status != ResetStatus.COMPLETED
            sheet.value =
                HomeSheet.DayDetail(
                    date = date,
                    dayNumber = index + 1,
                    state = progress.days[index],
                    mood = existing?.mood,
                    checkedInAtMs = existing?.checkedInAt,
                    note = existing?.note?.takeIf { it.isNotBlank() },
                    canChange = running && (date == today || date == today.minusDays(1)),
                )
        }
    }

    private fun updateCheckInSheet(change: (HomeSheet.CheckIn) -> HomeSheet.CheckIn) {
        sheet.update { current -> if (current is HomeSheet.CheckIn && current.confirmation == null) change(current) else current }
    }

    private fun submitCheckIn() {
        val current = sheet.value as? HomeSheet.CheckIn ?: return
        val mood = current.mood
        val plan = lastPlan
        if (!current.canSubmit || mood == null || plan == null) return
        sheet.value = current.copy(saving = true)
        viewModelScope.launch {
            checkIns.checkIn(current.date, mood, current.note.trim().ifBlank { null })
            val kept =
                ProgressCalculator
                    .compute(plan.startDate, lastCheckIns + (current.date to mood), todayDate(), plan.lengthDays)
                    .daysKept
            sheet.value =
                current.copy(saving = false, confirmation = CheckInConfirmation(mood, current.dayNumber, kept))
        }
    }

    private fun lockNow() {
        viewModelScope.launch {
            unlocks.endUnlock(clock.millis())
        }
    }

    private suspend fun build(
        core: CoreData,
        devices: DeviceData,
        currentSheet: HomeSheet,
        dismissedFor: LocalDate?,
    ): HomeUiState {
        val plan = core.plan
        lastPlan = plan
        lastCheckIns = core.checkIns
        if (plan == null) return HomeUiState.Loading

        val now = clock.instant()
        val nowMs = now.toEpochMilli()
        val zone = clock.zone
        val today = ProgramDay.dateOf(now, zone)
        val progress = ProgressCalculator.compute(plan.startDate, core.checkIns, today, plan.lengthDays)

        val running = plan.status != ResetStatus.ENDED && plan.status != ResetStatus.COMPLETED
        val endState =
            core.endRequest?.let {
                CoolingOff.state(
                    CoolingOff.Request(it.requestedAtMs, it.requestedElapsedRealtimeMs, it.requestedBootCount),
                    nowMs,
                    device.elapsedRealtimeMs(),
                    device.bootCount(),
                )
            }
        val endReady = running && endState is CoolingOff.State.Ready
        if (endReady) {
            // The 24 hour wait is over: finish the reset. The plan flow emits again with ENDED.
            reset.markEnded(nowMs)
        }
        val phase =
            when {
                plan.status == ResetStatus.ENDED || endReady -> HomePhase.ENDED
                plan.status == ResetStatus.KEPT_BLOCKING -> HomePhase.KEPT_BLOCKING
                plan.status == ResetStatus.COMPLETED || progress.finished -> HomePhase.FINISHED
                else -> HomePhase.ACTIVE
            }

        // The lock and its warnings are shown, also after day 30 until a choice is made.
        val guarding = phase == HomePhase.ACTIVE || (plan.status.blocks && phase != HomePhase.ENDED)
        val lock =
            if (guarding) {
                lockStatus(
                    devices,
                    endState,
                    nowMs,
                    phase == HomePhase.KEPT_BLOCKING,
                )
            } else {
                null
            }

        return HomeUiState.Content(
            phase = phase,
            today = today,
            startDate = plan.startDate,
            endDate = plan.startDate.plusDays(plan.lengthDays - 1L),
            lengthDays = plan.lengthDays,
            currentDay = progress.currentDay.coerceAtLeast(1),
            daysKept = progress.daysKept,
            days = progress.days,
            checkedInToday = progress.checkedInToday,
            isEvening = now.atZone(zone).hour >= EVENING_HOUR,
            showMissedYesterday = phase == HomePhase.ACTIVE && progress.missedYesterday && dismissedFor != today,
            // Without access the permission is beside the point: turning it on would not bring blocking back.
            blockingPaused =
                guarding && plan.status.blocks && devices.hasAccess && !blocking.isOn(),
            lockStatus = lock,
            letter = core.letter?.let { letterCard(it, phase, today, zone) },
            endedOn =
                (plan.endedAt ?: nowMs).takeIf { phase == HomePhase.ENDED }?.let {
                    ProgramDay.dateOf(
                        Instant.ofEpochMilli(it),
                        zone,
                    )
                },
            dayChangesAtMs = dayChangesAtMs(now, zone, today).takeIf { phase == HomePhase.ACTIVE },
            subscriptionBanner = subscriptionBanner(devices).takeIf { guarding },
            sheet = currentSheet,
        )
    }

    private fun subscriptionBanner(devices: DeviceData): SubscriptionBanner? =
        when (devices.subscription) {
            SubscriptionStatus.Expired -> SubscriptionBanner.ENDED
            is SubscriptionStatus.GracePeriod -> SubscriptionBanner.PAYMENT_PROBLEM
            is SubscriptionStatus.OnHold -> SubscriptionBanner.ACCOUNT_HOLD
            // A build without billing has access although nothing was ever bought.
            SubscriptionStatus.None -> SubscriptionBanner.NOT_STARTED.takeUnless { devices.hasAccess }
            SubscriptionStatus.Pending, is SubscriptionStatus.Trial, is SubscriptionStatus.Active -> null
        }

    /** The next day change, or null when [today] is already the phone's calendar date. */
    private fun dayChangesAtMs(
        now: Instant,
        zone: ZoneId,
        today: LocalDate,
    ): Long? {
        val phoneDate = now.atZone(zone).toLocalDate()
        if (phoneDate == today) return null
        return phoneDate
            .atTime(ProgramDay.DAY_BOUNDARY_HOUR, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    private fun lockStatus(
        devices: DeviceData,
        endState: CoolingOff.State?,
        nowMs: Long,
        keptBlocking: Boolean,
    ): LockStatus {
        if (endState is CoolingOff.State.Waiting) {
            val (hours, minutes) = hoursAndMinutes(endState.remainingMs)
            return LockStatus.EndWait(hours, minutes, blockingOff = !devices.hasAccess, keptBlocking = keptBlocking)
        }
        if (!devices.hasAccess) return LockStatus.Paused
        if (UnlockWindow.isOpen(devices.unlockedUntil, nowMs)) {
            val until = checkNotNull(devices.unlockedUntil)
            return LockStatus.Unlocked(until, minutesCeil(UnlockWindow.remainingMs(until, nowMs)))
        }
        val emergency = devices.emergency
        if (emergency != null && emergency.isOpen) {
            val waiting =
                CoolingOff.state(
                    CoolingOff.Request(emergency.requestedAtMs, emergency.requestedElapsedRealtimeMs, emergency.requestedBootCount),
                    nowMs,
                    device.elapsedRealtimeMs(),
                    device.bootCount(),
                )
            if (waiting is CoolingOff.State.Waiting) {
                val (hours, minutes) = hoursAndMinutes(waiting.remainingMs)
                return LockStatus.EmergencyWait(hours, minutes)
            }
        }
        return LockStatus.Locked(devices.apps.size, devices.key?.locationLabel)
    }

    private fun letterCard(
        letter: Letter,
        phase: HomePhase,
        today: LocalDate,
        zone: java.time.ZoneId,
    ): LetterCardState {
        val sealed = today.isBefore(letter.unlockOn)
        return when {
            !sealed -> LetterCardState.ReadAgain(ProgramDay.dateOf(Instant.ofEpochMilli(letter.createdAt), zone))
            phase == HomePhase.ENDED -> LetterCardState.SealedUntil(letter.unlockOn)
            else -> LetterCardState.Sealed(letter.unlockOn, ChronoUnit.DAYS.between(today, letter.unlockOn).toInt())
        }
    }

    private fun dayNumber(
        plan: ResetPlan,
        date: LocalDate,
    ): Int = ChronoUnit.DAYS.between(plan.startDate, date).toInt() + 1

    private class CoreData(
        val plan: ResetPlan?,
        val checkIns: Map<LocalDate, CheckInMood>,
        val endRequest: EndRequest?,
        val letter: Letter?,
    )

    private class DeviceData(
        val key: PairedKey?,
        val apps: List<BlockedApp>,
        val unlockedUntil: Long?,
        val emergency: EmergencyRequest?,
        val subscription: SubscriptionStatus,
        val hasAccess: Boolean,
    )

    /** The subscription for the banner, and whether blocking runs. */
    private class Paid(
        val status: SubscriptionStatus,
        val hasAccess: Boolean,
    )

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val EVENING_HOUR = 18

        fun factory(app: ResetApp): ViewModelProvider.Factory =
            vmFactory {
                val graph = app.graph
                HomeViewModel(
                    reset = graph.data.reset,
                    checkIns = graph.data.checkIns,
                    letters = graph.data.letters,
                    keys = graph.data.keys,
                    blockedApps = graph.data.blockedApps,
                    unlocks = graph.data.unlocks,
                    blocking = graph.blockingEngine.asStatus(),
                    device = AndroidDeviceClock(app),
                    clock = DeviceZoneClock(),
                    subscription = graph.subscriptions.status,
                    access = graph.access,
                )
            }
    }
}

/** Whole hours and minutes, rounding the remaining time up so a fresh 24 hour wait reads "24 h 0 min". */
internal fun hoursAndMinutes(remainingMs: Long): Pair<Int, Int> {
    val total = minutesCeil(remainingMs)
    return total / 60 to total % 60
}

internal fun minutesCeil(ms: Long): Int = ((ms.coerceAtLeast(0) + 59_999L) / 60_000L).toInt()
