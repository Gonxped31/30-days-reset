package com.thirtydayreset.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import com.thirtydayreset.app.appearance.SharedPrefsThemeSettings
import com.thirtydayreset.app.appearance.ThemeSettings
import com.thirtydayreset.app.billing.CurrentActivity
import com.thirtydayreset.app.billing.FakeSubscriptionRepository
import com.thirtydayreset.app.billing.PlayBillingGateway
import com.thirtydayreset.app.billing.PlaySubscriptionRepository
import com.thirtydayreset.app.billing.SharedPrefsEntitlementStore
import com.thirtydayreset.app.billing.SubscriptionRepository
import com.thirtydayreset.app.feature.block.BlockActivity
import com.thirtydayreset.app.feature.friends.GroupStatusSync
import com.thirtydayreset.app.feature.friends.HeldInvite
import com.thirtydayreset.app.feature.friends.KindWordInbox
import com.thirtydayreset.app.feature.friends.LocalMyStatusSource
import com.thirtydayreset.app.feature.friends.MyStatusSource
import com.thirtydayreset.app.feature.friends.SharedPrefsInviteSlot
import com.thirtydayreset.app.feature.home.DeviceZoneClock
import com.thirtydayreset.app.reminders.Day30Reminder
import com.thirtydayreset.app.reminders.Notifications
import com.thirtydayreset.app.reminders.ReminderSettings
import com.thirtydayreset.app.reminders.SharedPrefsReminderSettings
import com.thirtydayreset.app.reminders.TimerAction
import com.thirtydayreset.app.reminders.TimerLogic
import com.thirtydayreset.app.reminders.TimerScheduler
import com.thirtydayreset.app.reminders.UnlockTimerLogic
import com.thirtydayreset.app.reminders.checkInReminder
import com.thirtydayreset.app.reminders.day30SentFor
import com.thirtydayreset.blocking.api.BlockConfig
import com.thirtydayreset.blocking.api.BlockScreenLauncher
import com.thirtydayreset.blocking.api.BlockingEngine
import com.thirtydayreset.blocking.impl.BlockingEngineFactory
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ResetData
import com.thirtydayreset.core.remote.FirestoreGroupRepository
import com.thirtydayreset.core.remote.GroupRepository
import com.thirtydayreset.core.remote.InMemoryGroupRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Manual dependency graph (ADR-0011). One instance, owned by ResetApp. ViewModels get their
 * dependencies from here through vmFactory { ... }. Tests build fakes
 * directly instead of going through this class.
 */
class AppGraph(
    context: Context,
) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Encrypted on-device storage. One instance; the database opens lazily on first use. */
    val data: ResetData = ResetData.create(appContext)

    /** Resolves to whichever engine module Gradle bundled (-Preset.blocking=...). */
    val blockingEngine: BlockingEngine = BlockingEngineFactory.create(appContext)

    private val currentActivity = CurrentActivity()

    /** Null while the build flag is off. Asks Play what is owned as soon as it is built. */
    private val playSubscriptions: PlaySubscriptionRepository? =
        if (BuildConfig.PLAY_BILLING_ENABLED) {
            PlaySubscriptionRepository(
                gateway = PlayBillingGateway(appContext) { currentActivity.activity },
                store = SharedPrefsEntitlementStore(appContext),
                scope = appScope,
            ).also { it.refreshPurchases() }
        } else {
            null
        }

    /**
     * Subscription state: Google Play when `PLAY_BILLING_ENABLED`, otherwise a fake that grants a
     * purchase at once and forgets it on restart.
     */
    val subscriptions: SubscriptionRepository = playSubscriptions ?: FakeSubscriptionRepository()

    /**
     * False in letters-only mode. Everything that pauses without a subscription reads this, never the
     * status or the build flag. Declared, like the billing objects above, before [blockConfig], which
     * is collected on another thread while this class is still being built.
     */
    val access: StateFlow<Boolean> = accessState(BuildConfig.PLAY_BILLING_ENABLED, subscriptions.status, appScope)

    /**
     * Derived from the database. Inactive until the first emission, so nothing is blocked by mistake.
     * The flow is built inside [flow], so opening the database (Keystore, native library) happens
     * off the main thread instead of in Application.onCreate.
     */
    val blockConfig: StateFlow<BlockConfig> =
        flow { emitAll(blockConfigFlow(data.reset, data.blockedApps, data.unlocks, access)) }
            .flowOn(Dispatchers.IO)
            .stateIn(appScope, SharingStarted.Eagerly, BlockConfig.Inactive)

    /** Whether there is anything to unlock, for the emergency unlock entries. */
    val blockingRuns: StateFlow<Boolean> =
        blockConfig.map { it.resetActive }.stateIn(appScope, SharingStarted.Eagerly, blockConfig.value.resetActive)

    /**
     * Books the background checks for the two 24-hour waits whenever a request appears or changes:
     * the "emergency unlock is ready" notification and the final end of the reset. WorkManager keeps
     * them across reboots. A wait that is already over at startup is not announced again.
     * The day-30 notification is booked here too, which also covers plans made before it existed.
     */
    @OptIn(FlowPreview::class)
    fun startTimers() {
        appScope.launch {
            combine(reminderSettings.time, reminderSettings.enabled, data.reset.observePlan()) { time, enabled, plan ->
                checkInReminder(time, enabled, plan, ProgramDay.dateOf(Instant.now(), ZoneId.systemDefault()))
            }.distinctUntilChanged().collect { reminder ->
                if (reminder == null) {
                    TimerScheduler.cancelDailyReminder(appContext)
                } else {
                    TimerScheduler.scheduleDailyReminder(appContext, reminder.first)
                }
            }
        }
        appScope.launch {
            data.unlocks.observeEmergency().distinctUntilChanged().collect { request ->
                when (val action = TimerLogic.emergency(request, System.currentTimeMillis(), SystemClock.elapsedRealtime(), bootCount())) {
                    is TimerAction.RunAgainIn -> TimerScheduler.scheduleEmergencyCheck(appContext, action.delayMs)
                    else -> TimerScheduler.cancelEmergencyCheck(appContext)
                }
            }
        }
        appScope.launch {
            // While an unlock window is open: the ongoing "Unlocked until" notification and the heads-up
            // one minute before it ends. A closed window ("Lock now" or the end) clears both, and so does
            // every state where nothing is going to lock. Not read from [blockingRuns]: its first value
            // is false, and that would cancel the heads-up that may have started this process.
            combine(data.unlocks.observeUnlockedUntil(), data.reset.observePlan(), access) { until, plan, hasAccess ->
                until.takeIf { blockingRuns(plan, hasAccess) }
            }.distinctUntilChanged()
                .collect { until ->
                    val now = System.currentTimeMillis()
                    if (until != null && UnlockTimerLogic.isOpen(until, now)) {
                        Notifications.postUnlocked(appContext, until, now)
                        val delay = UnlockTimerLogic.headsUpDelayMs(until, now)
                        if (delay !=
                            null
                        ) {
                            TimerScheduler.scheduleRelockHeadsUp(appContext, delay)
                        } else {
                            TimerScheduler.cancelRelockHeadsUp(appContext)
                        }
                    } else {
                        Notifications.cancelUnlocked(appContext)
                        Notifications.cancelRelockHeadsUp(appContext)
                        TimerScheduler.cancelRelockHeadsUp(appContext)
                    }
                }
        }
        appScope.launch {
            combine(data.reset.observePlan(), data.letters.observe(LetterKind.DAY1), ::Pair)
                .distinctUntilChanged()
                .collect { (plan, letter) ->
                    val now = ZonedDateTime.now()
                    val at = Day30Reminder.postAt(now, plan, letter, appContext.day30SentFor)
                    TimerScheduler.scheduleDay30(appContext, at, now)
                }
        }
        if (BuildConfig.FRIENDS_ENABLED) {
            TimerScheduler.scheduleKindWordsCheck(appContext)
            // Whenever my progress changes (a check-in, a paused or ended reset, access ending or
            // returning), my groups see it.
            appScope.launch {
                combine(data.reset.observePlan(), data.checkIns.observeAll(), access, ::Triple)
                    .distinctUntilChanged()
                    .debounce(PUBLISH_DEBOUNCE_MS)
                    .collect { runCatching { groupSync.publishAll() } }
            }
        }
        appScope.launch {
            data.reset.observeEndRequest().distinctUntilChanged().collect { request ->
                when (val action = TimerLogic.endReset(request, System.currentTimeMillis(), SystemClock.elapsedRealtime(), bootCount())) {
                    is TimerAction.RunAgainIn -> TimerScheduler.scheduleEndResetCheck(appContext, action.delayMs)
                    TimerAction.EndReset -> TimerScheduler.scheduleEndResetCheck(appContext, 0)
                    else -> TimerScheduler.cancelEndResetCheck(appContext)
                }
            }
        }
    }

    /**
     * Groups live on Firestore. Debug builds without the emulator use an in-memory stand-in instead,
     * because the debug build ships a placeholder google-services.json (nothing to talk to).
     */
    val groups: GroupRepository =
        if (BuildConfig.DEBUG && !BuildConfig.USE_FIREBASE_EMULATOR) InMemoryGroupRepository() else FirestoreGroupRepository()

    /** What a group may see of this person. The only bridge from `:core:data` to `:core:remote`. */
    val myStatus: MyStatusSource = LocalMyStatusSource(data.reset, data.checkIns, DeviceZoneClock(), access)

    val groupSync = GroupStatusSync(groups, myStatus)

    val kindWords = KindWordInbox(groups)

    /** The activity the purchase sheet opens over; a resume also re-reads what is owned. */
    fun onActivityResumed(activity: Activity) {
        currentActivity.resumed(activity)
        playSubscriptions?.onResume()
    }

    fun onActivityPaused(activity: Activity) {
        currentActivity.paused(activity)
        playSubscriptions?.onPause()
    }

    val reminderSettings: ReminderSettings = SharedPrefsReminderSettings(appContext)

    val themeSettings: ThemeSettings = SharedPrefsThemeSettings(appContext)

    internal val heldInvite = HeldInvite(SharedPrefsInviteSlot(appContext), BuildConfig.INVITE_HOST, BuildConfig.FRIENDS_ENABLED)

    private fun bootCount(): Int = Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, 0)

    val blockScreenLauncher =
        BlockScreenLauncher { blockedPackage, relocked ->
            appContext.startActivity(
                Intent(appContext, BlockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(BlockActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage)
                    .putExtra(BlockActivity.EXTRA_RELOCKED, relocked),
            )
        }

    private companion object {
        const val PUBLISH_DEBOUNCE_MS = 2_000L
    }
}
