package com.thirtydayreset.app.feature.home

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.block.BlockActivity
import com.thirtydayreset.app.feature.letters.LetterRoute
import com.thirtydayreset.app.feature.letters.LettersRoute
import com.thirtydayreset.app.feature.settings.PLAY_SUBSCRIPTIONS_URL
import com.thirtydayreset.app.feature.settings.openUrl
import com.thirtydayreset.app.navigation.Routes

/**
 * Today (HM-01 with the HM-02 and HM-03 sheets) and Letters (LT-01). Settings screens are registered
 * by the settings feature: [Routes.SETTINGS] is only navigated to from here.
 */
fun NavGraphBuilder.homeGraph(navController: NavController) {
    composable(Routes.HOME) {
        val context = LocalContext.current
        HomeRoute(
            onOpenTab = navController::navigateToTab,
            onTurnBlockingBackOn = { navController.navigate(Routes.PERM_DISCLOSURE) },
            onOpenLetter = { navController.navigateToTab(MainTab.LETTERS) },
            onOpenDay30 = { navController.navigate(Routes.DAY30) },
            onStartAnotherReset = { navController.navigate(Routes.DAY30_NEXT) },
            onStartNewReset = { navController.navigate(Routes.NEW_LETTER) },
            onResubscribe = { navController.navigate(Routes.PAYWALL) },
            onFixPayment = { context.openUrl(PLAY_SUBSCRIPTIONS_URL) },
            // EM-02 lives in BlockActivity's own host; the extra skips BL-01 and goes to the emergency flow.
            onOpenEmergencyWait = {
                context.startActivity(
                    Intent(context, BlockActivity::class.java).putExtra(BlockActivity.EXTRA_OPEN_EMERGENCY, true),
                )
            },
        )
    }
    composable(Routes.LETTERS) {
        LettersRoute(
            onOpenTab = navController::navigateToTab,
            onTurnBlockingBackOn = { navController.navigate(Routes.PERM_DISCLOSURE) },
            onOpenLetter = { navController.navigate(Routes.letter(it)) },
        )
    }
    composable(Routes.LETTER) { entry ->
        val id = entry.arguments?.getString(Routes.ARG_LETTER_ID)?.toLongOrNull() ?: 0L
        LetterRoute(id, onBack = { navController.popBackStack(Routes.LETTER, inclusive = true) })
    }
}

/** Switches between the main tabs. */
fun NavController.navigateToTab(tab: MainTab) {
    val route =
        when (tab) {
            MainTab.TODAY -> Routes.HOME
            MainTab.LETTERS -> Routes.LETTERS
            MainTab.SETTINGS -> Routes.SETTINGS
            MainTab.FRIENDS -> Routes.FRIENDS
        }
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun HomeRoute(
    onOpenTab: (MainTab) -> Unit,
    onTurnBlockingBackOn: () -> Unit,
    onOpenLetter: () -> Unit,
    onOpenDay30: () -> Unit,
    onStartAnotherReset: () -> Unit,
    onStartNewReset: () -> Unit,
    onResubscribe: () -> Unit,
    onFixPayment: () -> Unit,
    onOpenEmergencyWait: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory(LocalContext.current.applicationContext as ResetApp)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    HomeScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is HomeEvent.OpenTab -> onOpenTab(event.tab)
                HomeEvent.TurnBlockingBackOn -> onTurnBlockingBackOn()
                // Once the letter's date has come, its card opens the Day 30 flow; before that it opens the Letters tab.
                HomeEvent.OpenLetter ->
                    if ((state as? HomeUiState.Content)?.letter is LetterCardState.ReadAgain) onOpenDay30() else onOpenLetter()
                HomeEvent.OpenEmergencyWait -> onOpenEmergencyWait()
                HomeEvent.StartAnotherReset -> onStartAnotherReset()
                HomeEvent.StartNewReset -> onStartNewReset()
                HomeEvent.Resubscribe -> onResubscribe()
                HomeEvent.FixPayment -> onFixPayment()
                else -> viewModel.onEvent(event)
            }
        },
    )
}
