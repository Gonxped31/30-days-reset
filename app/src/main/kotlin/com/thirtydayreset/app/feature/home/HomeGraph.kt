package com.thirtydayreset.app.feature.home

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
import com.thirtydayreset.app.feature.letters.LettersRoute
import com.thirtydayreset.app.navigation.Routes

/**
 * Today (HM-01 with the HM-02 and HM-03 sheets) and Letters (LT-01). Settings screens are registered
 * by the settings feature: [Routes.SETTINGS] is only navigated to from here.
 */
fun NavGraphBuilder.homeGraph(navController: NavController) {
    composable(Routes.HOME) {
        HomeRoute(
            onOpenTab = navController::navigateToTab,
            onTurnBlockingBackOn = { navController.navigate(Routes.PERM_DISCLOSURE) },
            onOpenLetter = { navController.navigateToTab(MainTab.LETTERS) },
            // TODO(M2): EM-02 lives in BlockActivity's own host, so there is nothing to open from here yet.
            onOpenEmergencyWait = {},
        )
    }
    composable(Routes.LETTERS) {
        LettersRoute(
            onOpenTab = navController::navigateToTab,
            onTurnBlockingBackOn = { navController.navigate(Routes.PERM_DISCLOSURE) },
        )
    }
}

/** Switches between the main tabs. Friends has no destination yet. */
fun NavController.navigateToTab(tab: MainTab) {
    val route =
        when (tab) {
            MainTab.TODAY -> Routes.HOME
            MainTab.LETTERS -> Routes.LETTERS
            MainTab.SETTINGS -> Routes.SETTINGS
            // TODO(M2): Friends tab (FR-01..FR-09) is a later milestone.
            MainTab.FRIENDS -> return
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
                HomeEvent.OpenLetter -> onOpenLetter()
                HomeEvent.OpenEmergencyWait -> onOpenEmergencyWait()
                else -> viewModel.onEvent(event)
            }
        },
    )
}
