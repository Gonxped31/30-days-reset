package com.thirtydayreset.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.thirtydayreset.app.feature.home.homeGraph
import com.thirtydayreset.app.feature.onboarding.onboardingGraph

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
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        onboardingGraph(navController)
        homeGraph(navController)
    }
}
