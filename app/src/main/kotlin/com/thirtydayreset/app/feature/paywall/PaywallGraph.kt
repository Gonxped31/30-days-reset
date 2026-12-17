package com.thirtydayreset.app.feature.paywall

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.thirtydayreset.app.BuildConfig
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.settings.openUrl
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.Routes

/**
 * PW-01. Reached after PERM-03 in onboarding, and from Home's "Resubscribe" banner. Closing it
 * (X, Back, "Back to the app") or finishing a purchase leaves the same way: on to the next
 * onboarding step, or back to Home. A closed paywall changes nothing about the subscription,
 * which is what letters-only mode means.
 */
fun NavGraphBuilder.paywallGraph(navController: NavController) {
    composable(Routes.PAYWALL) {
        PaywallRoute(
            onLeave = {
                val fromHome = runCatching { navController.getBackStackEntry(Routes.HOME) }.isSuccess
                if (fromHome) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                } else {
                    navController.navigate(OnboardingFlow.next(Routes.PAYWALL)) { popUpTo(Routes.PAYWALL) { inclusive = true } }
                }
            },
        )
    }
}

@Composable
fun PaywallRoute(
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PaywallViewModel = viewModel(factory = PaywallViewModel.factory(LocalContext.current.applicationContext as ResetApp)),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                PaywallEffect.Leave -> onLeave()
            }
        }
    }
    // Back is the same as the close button: the paywall can always be left.
    BackHandler { viewModel.onEvent(PaywallEvent.Close) }
    PaywallScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                PaywallEvent.OpenTerms -> context.openUrl("https://${BuildConfig.INVITE_HOST}/terms")
                PaywallEvent.OpenPrivacy -> context.openUrl("https://${BuildConfig.INVITE_HOST}/privacy")
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}
