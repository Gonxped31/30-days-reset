package com.thirtydayreset.app.feature.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.thirtydayreset.app.AppGraph
import com.thirtydayreset.app.BuildConfig
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.navigateToTab
import com.thirtydayreset.app.navigation.Routes
import com.thirtydayreset.app.reminders.FakeReminderSettings
import com.thirtydayreset.app.reminders.ReminderSettings
import com.thirtydayreset.app.vmFactory

/** Result flag ST-11 leaves on ST-01's saved state so ST-01 can say "Your reset continues." */
private const val RESULT_END_CANCELLED = "st11_end_cancelled"

// Placeholder until the lead passes the real implementation to settingsGraph. Nothing is scheduled.
private val placeholderReminders by lazy { FakeReminderSettings() }

private fun Context.graph(): AppGraph = (applicationContext as ResetApp).graph

/**
 * Settings: ST-01 to ST-11. ST-06 is reachable only with `PLAY_BILLING_ENABLED`.
 *
 * [reminderSettings] supplies the real reminder store. The default is an in-memory stand-in that
 * schedules nothing, so pass the real one from the app graph.
 */
fun NavGraphBuilder.settingsGraph(
    navController: NavController,
    reminderSettings: (Context) -> ReminderSettings = { placeholderReminders },
) {
    composable(Routes.SETTINGS) { entry ->
        val context = LocalContext.current.applicationContext
        val graph = context.graph()
        val viewModel: SettingsViewModel =
            viewModel(
                factory =
                    vmFactory {
                        SettingsViewModel(
                            reset = graph.data.reset,
                            blockedApps = graph.data.blockedApps,
                            keys = graph.data.keys,
                            reminders = reminderSettings(context),
                            theme = graph.themeSettings,
                            clock = AndroidSettingsClock(context),
                            ticker = periodicTicker(),
                            versionName = BuildConfig.VERSION_NAME,
                            subscription = graph.subscriptions.takeIf { BuildConfig.PLAY_BILLING_ENABLED },
                            access = graph.access,
                            isBlockingPermissionOn = {
                                graph.blockingEngine.requirements.all { graph.blockingEngine.isMet(it) }
                            },
                        )
                    },
            )
        val cancelled by entry.savedStateHandle.getStateFlow(RESULT_END_CANCELLED, false).collectAsStateWithLifecycle()
        SettingsRoute(
            viewModel = viewModel,
            actions =
                SettingsActions(
                    onUnlockDuration = { navController.navigate(Routes.SETTINGS_UNLOCK_DURATION) },
                    onBlockedApps = { navController.navigate(Routes.SETTINGS_BLOCKED_APPS) },
                    onSticker = { navController.navigate(Routes.SETTINGS_STICKER) },
                    onReminders = { navController.navigate(Routes.SETTINGS_REMINDERS) },
                    onAppearance = { navController.navigate(Routes.SETTINGS_APPEARANCE) },
                    onEndReset = { navController.navigate(Routes.SETTINGS_END_RESET) },
                    onPrivacy = { navController.navigate(Routes.SETTINGS_PRIVACY) },
                    onAccount = { navController.navigate(Routes.SETTINGS_ACCOUNT) },
                    onTurnOnBlocking = { navController.navigate(Routes.PERM_DISCLOSURE) },
                    onPlan = { destination ->
                        navController.navigate(
                            when (destination) {
                                PlanDestination.PAYWALL -> Routes.PAYWALL
                                PlanDestination.DETAILS -> Routes.SETTINGS_SUBSCRIPTION
                            },
                        )
                    },
                ),
            endCancelled = cancelled,
            onEndCancelledShown = { entry.savedStateHandle[RESULT_END_CANCELLED] = false },
            onOpenTab = navController::navigateToTab,
        )
    }

    composable(Routes.SETTINGS_UNLOCK_DURATION) {
        val graph = LocalContext.current.graph()
        val viewModel: UnlockDurationViewModel =
            viewModel(factory = vmFactory { UnlockDurationViewModel(graph.data.reset, graph.data.keys) })
        UnlockDurationRoute(viewModel, onBack = { navController.popBackStack() })
    }

    composable(Routes.SETTINGS_BLOCKED_APPS) {
        val context = LocalContext.current
        val graph = context.graph()
        val viewModel: BlockedAppsViewModel =
            viewModel(
                factory =
                    vmFactory {
                        BlockedAppsViewModel(
                            graph.data.blockedApps,
                            graph.data.keys,
                            PackageManagerInstalledApps(context),
                            graph.blockingRuns,
                        )
                    },
            )
        BlockedAppsRoute(
            viewModel = viewModel,
            onEmergency = { context.startActivity(emergencyIntent(context)) },
            onBack = { navController.popBackStack() },
        )
    }

    composable(Routes.SETTINGS_STICKER) {
        val context = LocalContext.current
        val graph = context.graph()
        val viewModel: StickerViewModel =
            viewModel(factory = vmFactory { StickerViewModel(graph.data.keys, blockingRuns = graph.blockingRuns) })
        StickerRoute(
            viewModel = viewModel,
            onStartPairing = { how ->
                navController.navigate(if (how == RePair.QR) Routes.PAIR_QR else Routes.PAIR)
            },
            onEmergency = { context.startActivity(emergencyIntent(context)) },
            onBack = { navController.popBackStack() },
        )
    }

    composable(Routes.SETTINGS_REMINDERS) {
        val context = LocalContext.current.applicationContext
        val viewModel: RemindersViewModel =
            viewModel(factory = vmFactory { RemindersViewModel(reminderSettings(context)) })
        RemindersRoute(viewModel, onBack = { navController.popBackStack() })
    }

    composable(Routes.SETTINGS_APPEARANCE) {
        val graph = LocalContext.current.graph()
        val viewModel: AppearanceViewModel =
            viewModel(factory = vmFactory { AppearanceViewModel(graph.themeSettings) })
        AppearanceRoute(viewModel, onBack = { navController.popBackStack() })
    }

    composable(Routes.SETTINGS_ACCOUNT) {
        AccountScreen(
            onDelete = { navController.navigate(Routes.SETTINGS_DELETE) },
            onBack = { navController.popBackStack() },
        )
    }

    composable(Routes.SETTINGS_DELETE) {
        val context = LocalContext.current.applicationContext
        val viewModel: DeleteDataViewModel =
            viewModel(
                factory =
                    vmFactory {
                        val groups = (context as ResetApp).graph.groups
                        DeleteDataViewModel(AndroidLocalWipe(context), AndroidAppRestart(context), remote = { groups.deleteEverything() })
                    },
            )
        DeleteDataRoute(
            viewModel = viewModel,
            onManageSubscription = { context.openUrl(PLAY_SUBSCRIPTIONS_URL) },
            onBack = { navController.popBackStack() },
        )
    }

    composable(Routes.SETTINGS_SUBSCRIPTION) {
        val context = LocalContext.current
        val graph = context.graph()
        val viewModel: SubscriptionViewModel =
            viewModel(factory = vmFactory { SubscriptionViewModel(graph.subscriptions) })
        SubscriptionRoute(
            viewModel = viewModel,
            onManage = { context.openUrl(manageSubscriptionUrl(BuildConfig.APPLICATION_ID)) },
            onBack = { navController.popBackStack() },
        )
    }

    composable(Routes.SETTINGS_PRIVACY) {
        val context = LocalContext.current
        PrivacyScreen(
            onReadPolicy = { context.openUrl("https://${BuildConfig.INVITE_HOST}/privacy") },
            onBack = { navController.popBackStack() },
        )
    }

    composable(Routes.SETTINGS_END_RESET) {
        val graph = LocalContext.current.graph()
        val context = LocalContext.current.applicationContext
        val viewModel: EndResetViewModel =
            viewModel(
                factory =
                    vmFactory {
                        EndResetViewModel(
                            graph.data.reset,
                            graph.data.letters,
                            AndroidSettingsClock(context),
                            periodicTicker(),
                            access = graph.access,
                        )
                    },
            )
        EndResetRoute(
            viewModel = viewModel,
            onCancelled = {
                navController.previousBackStackEntry?.savedStateHandle?.set(RESULT_END_CANCELLED, true)
                navController.popBackStack()
            },
            onBack = { navController.popBackStack() },
        )
    }
}
