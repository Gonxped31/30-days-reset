package com.thirtydayreset.app.feature.onboarding

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.onboarding.apps.PickAppsRoute
import com.thirtydayreset.app.feature.onboarding.letter.PickLineRoute
import com.thirtydayreset.app.feature.onboarding.letter.SealRoute
import com.thirtydayreset.app.feature.onboarding.letter.WriteLetterRoute
import com.thirtydayreset.app.feature.onboarding.letter.rememberLetterFlow
import com.thirtydayreset.app.feature.onboarding.welcome.HowItWorksRoute
import com.thirtydayreset.app.feature.onboarding.welcome.WelcomeRoute
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.Routes

/**
 * Onboarding destinations owned here: ON-01 Welcome, ON-02 How it works, ON-03 Pick apps,
 * ON-07 Write your letter, ON-08 Pick your line and ON-09 Seal. Pairing (ON-05..06) and the
 * permission steps are registered by their own features. Each screen asks [OnboardingFlow] for
 * the next route.
 */
fun NavGraphBuilder.onboardingGraph(navController: NavController) {
    fun next(current: String) = navController.navigate(OnboardingFlow.next(current))

    composable(Routes.ON_WELCOME) {
        val heldInvite = (LocalContext.current.applicationContext as ResetApp).graph.heldInvite
        WelcomeRoute(
            onBegin = {
                heldInvite.dropCodeRequest()
                next(Routes.ON_WELCOME)
            },
            onHaveInviteCode = {
                heldInvite.askForCode()
                next(Routes.ON_WELCOME)
            },
        )
    }
    composable(Routes.ON_HOW) {
        HowItWorksRoute(
            onBack = { navController.popBackStack() },
            onContinue = { next(Routes.ON_HOW) },
        )
    }
    composable(Routes.ON_APPS) {
        PickAppsRoute(
            onBack = { navController.popBackStack() },
            onContinue = { next(Routes.ON_APPS) },
        )
    }
    // ON-07, ON-08 and ON-09 share one ViewModel scoped to the ON-07 entry, so the letter survives back navigation.
    composable(Routes.ON_LETTER) { entry ->
        val app = LocalContext.current.applicationContext as ResetApp
        WriteLetterRoute(
            viewModel = rememberLetterFlow(app, entry),
            onNext = { next(Routes.ON_LETTER) },
            onBack = { navController.popBackStack() },
        )
    }
    composable(Routes.ON_LINE) {
        val app = LocalContext.current.applicationContext as ResetApp
        val letterEntry = remember(it) { navController.getBackStackEntry(Routes.ON_LETTER) }
        PickLineRoute(
            viewModel = rememberLetterFlow(app, letterEntry),
            onUse = { next(Routes.ON_LINE) },
            onBack = { navController.popBackStack() },
        )
    }
    composable(Routes.ON_SEAL) {
        val app = LocalContext.current.applicationContext as ResetApp
        val letterEntry = remember(it) { navController.getBackStackEntry(Routes.ON_LETTER) }
        SealRoute(
            viewModel = rememberLetterFlow(app, letterEntry),
            onContinue = {
                // The letter is sealed: leave the writing screens, so back never reopens it.
                navController.navigate(OnboardingFlow.next(Routes.ON_SEAL)) {
                    popUpTo(Routes.ON_LETTER) { inclusive = true }
                }
            },
        )
    }
}
