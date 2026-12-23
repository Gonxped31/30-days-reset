package com.thirtydayreset.app.feature.paywall

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.thirtydayreset.app.BuildConfig
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.settings.openUrl
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.Routes
import kotlinx.coroutines.launch

/**
 * PW-01. Reached after PERM-03 in onboarding, from Home's "Resubscribe" banner and from the Plan
 * row in Settings. Closing it (X, Back, "Back to the app") or finishing a purchase leaves the same
 * way: back to Settings or Home, or on to the next onboarding step. A closed paywall changes nothing about the subscription,
 * which is what letters-only mode means.
 */
fun NavGraphBuilder.paywallGraph(navController: NavController) {
    composable(Routes.PAYWALL) {
        PaywallRoute(
            onLeave = {
                // Two quick taps on close must not leave twice and pop the screen underneath.
                if (navController.currentDestination?.route != Routes.PAYWALL) return@PaywallRoute
                val exit =
                    paywallExit(
                        previousRoute = navController.previousBackStackEntry?.destination?.route,
                        homeInBackStack = runCatching { navController.getBackStackEntry(Routes.HOME) }.isSuccess,
                    )
                when (exit) {
                    PaywallExit.SETTINGS -> navController.popBackStack(Routes.SETTINGS, inclusive = false)
                    PaywallExit.HOME -> navController.popBackStack(Routes.HOME, inclusive = false)
                    PaywallExit.ONBOARDING ->
                        navController.navigate(OnboardingFlow.next(Routes.PAYWALL)) { popUpTo(Routes.PAYWALL) { inclusive = true } }
                }
            },
        )
    }
}

/** Where leaving the paywall goes. */
internal enum class PaywallExit { SETTINGS, HOME, ONBOARDING }

/** Settings sits on top of Home, so it is checked first: the person goes back to where they came from. */
internal fun paywallExit(
    previousRoute: String?,
    homeInBackStack: Boolean,
): PaywallExit =
    when {
        previousRoute == Routes.SETTINGS -> PaywallExit.SETTINGS
        homeInBackStack -> PaywallExit.HOME
        else -> PaywallExit.ONBOARDING
    }

@Composable
fun PaywallRoute(
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PaywallViewModel = viewModel(factory = PaywallViewModel.factory(LocalContext.current.applicationContext as ResetApp)),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val nothingFound = stringResource(R.string.pw01_restore_none)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                PaywallEffect.Leave -> onLeave()
                // Launched, so a "Leave" that follows does not wait for the snackbar to go.
                PaywallEffect.NothingToRestore -> launch { snackbar.showSnackbar(nothingFound) }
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
        snackbar = snackbar,
    )
}
