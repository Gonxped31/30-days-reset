package com.thirtydayreset.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.thirtydayreset.app.BuildConfig
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.day30.day30Graph
import com.thirtydayreset.app.feature.friends.InviteLink
import com.thirtydayreset.app.feature.friends.friendsGraph
import com.thirtydayreset.app.feature.home.MainTab
import com.thirtydayreset.app.feature.home.homeGraph
import com.thirtydayreset.app.feature.home.navigateToTab
import com.thirtydayreset.app.feature.onboarding.onboardingGraph
import com.thirtydayreset.app.feature.pairing.pairingGraph
import com.thirtydayreset.app.feature.paywall.paywallGraph
import com.thirtydayreset.app.feature.permissions.permissionsGraph
import com.thirtydayreset.app.feature.settings.settingsGraph
import com.thirtydayreset.app.reminders.NotificationTarget

/**
 * Single NavHost for MainActivity. The block screen and the emergency unlock flow run in
 * BlockActivity, which has its own host, because they appear over other apps.
 *
 * [pendingInvite] is an opened invite link. It waits until the person is on a main tab (so during
 * onboarding it is held), then opens FR-05 with Friends underneath, and [onInviteOpened] clears it.
 * [pendingTarget], from a tapped notification, waits the same way. D30-01 opens with Today underneath.
 */
@Composable
fun ResetNavHost(
    startDestination: String,
    modifier: Modifier = Modifier,
    pendingInvite: InviteLink? = null,
    onInviteOpened: () -> Unit = {},
    pendingTarget: NotificationTarget? = null,
    onTargetOpened: () -> Unit = {},
) {
    val navController = rememberNavController()
    val route =
        navController
            .currentBackStackEntryAsState()
            .value
            ?.destination
            ?.route
    LaunchedEffect(pendingInvite, route) {
        if (pendingInvite == null) return@LaunchedEffect
        if (!BuildConfig.FRIENDS_ENABLED) {
            onInviteOpened()
        } else if (route in mainTabRoutes) {
            navController.navigateToTab(MainTab.FRIENDS)
            navController.navigate(Routes.friendsJoin(pendingInvite.code, pendingInvite.inviter))
            onInviteOpened()
        }
    }
    LaunchedEffect(pendingTarget, route) {
        if (pendingTarget == null) return@LaunchedEffect
        // Already there: holding it would open the screen a second time after "Later".
        if (pendingTarget == NotificationTarget.DAY30 && (route == Routes.DAY30 || route == Routes.DAY30_RECAP)) {
            onTargetOpened()
        } else if (route in mainTabRoutes) {
            when (pendingTarget) {
                NotificationTarget.DAY30 -> {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                    navController.navigate(Routes.DAY30)
                }
                NotificationTarget.FRIENDS -> navController.navigateToTab(MainTab.FRIENDS)
            }
            onTargetOpened()
        }
    }
    // Going back is instant: no fade, and no shrinking screen during the predictive back gesture.
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { ExitTransition.None },
    ) {
        onboardingGraph(navController)
        pairingGraph(navController)
        permissionsGraph(navController)
        paywallGraph(navController)
        homeGraph(navController)
        friendsGraph(navController)
        day30Graph(navController)
        settingsGraph(navController) { context -> (context.applicationContext as ResetApp).graph.reminderSettings }
    }
}

private val mainTabRoutes = setOf(Routes.HOME, Routes.LETTERS, Routes.FRIENDS, Routes.SETTINGS)
