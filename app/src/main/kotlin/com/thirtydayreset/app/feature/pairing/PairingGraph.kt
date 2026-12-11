package com.thirtydayreset.app.feature.pairing

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.Routes

/**
 * Owned by the pairing feature: ON-05 Pair sticker, ON-05b Where is it?, ON-06 QR code fallback.
 * Pairing is one onboarding step: the sticker (or the code) first, then where it lives, then
 * whatever [OnboardingFlow.next] says comes after.
 */
fun NavGraphBuilder.pairingGraph(navController: NavController) {
    composable(Routes.PAIR) {
        PairRoute(
            onOpenQr = { navController.navigate(Routes.PAIR_QR) },
            // Without NFC this screen has nothing to offer: replace it so Back never lands on a
            // screen that would send the person straight on again.
            onReplaceWithQr = {
                navController.navigate(Routes.PAIR_QR) { popUpTo(Routes.PAIR) { inclusive = true } }
            },
            onOpenWhere = { navController.openWhere() },
            onBack = { navController.popBackStack() },
        )
    }
    composable(Routes.PAIR_WHERE) {
        WhereRoute(
            onDone = { navController.navigate(OnboardingFlow.next(Routes.PAIR_WHERE)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable(Routes.PAIR_QR) {
        QrRoute(
            onDone = { navController.openWhere() },
            onBack = { navController.popBackStack() },
        )
    }
}

/** Leaves the sticker and QR screens behind: Back from "Where is it?" goes to the step before pairing. */
private fun NavController.openWhere() {
    val pairingBelow = runCatching { getBackStackEntry(Routes.PAIR) }.isSuccess
    navigate(Routes.PAIR_WHERE) {
        popUpTo(if (pairingBelow) Routes.PAIR else Routes.PAIR_QR) { inclusive = true }
    }
}
