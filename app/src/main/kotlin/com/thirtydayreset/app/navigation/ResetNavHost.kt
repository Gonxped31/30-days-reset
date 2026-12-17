package com.thirtydayreset.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.day30.day30Graph
import com.thirtydayreset.app.feature.friends.friendsGraph
import com.thirtydayreset.app.feature.home.homeGraph
import com.thirtydayreset.app.feature.onboarding.onboardingGraph
import com.thirtydayreset.app.feature.pairing.pairingGraph
import com.thirtydayreset.app.feature.paywall.paywallGraph
import com.thirtydayreset.app.feature.permissions.permissionsGraph
import com.thirtydayreset.app.feature.settings.settingsGraph

/**
 * Single NavHost for MainActivity. The block screen and the emergency unlock flow run in
 * BlockActivity, which has its own host, because they appear over other apps.
 */
@Composable
fun ResetNavHost(
    startDestination: String,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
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
