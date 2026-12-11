package com.thirtydayreset.app.feature.permissions

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.Routes

/**
 * Owned by the permissions feature: PERM-01 Accessibility disclosure (with the PERM-01b sheet),
 * PERM-02 System settings hand-off and PERM-03 Notifications.
 *
 * The order is fixed: disclosure, then an explicit "Agree and continue" tap, and only then the
 * system Accessibility settings. PERM-02 refuses to open unless it was reached from PERM-01.
 *
 * Reached from Home (the "Blocking is paused" banner), the same screens run again and finish by
 * going back to Home instead of on to the next onboarding step.
 */
fun NavGraphBuilder.permissionsGraph(navController: NavController) {
    composable(Routes.PERM_DISCLOSURE) {
        DisclosureRoute(
            onAgree = { navController.navigate(Routes.PERM_SETTINGS) },
            onContinueWithoutBlocking = { navController.finishPermissionStep(Routes.PERM_DISCLOSURE) },
            onServiceAlreadyOn = { navController.finishPermissionStep(Routes.PERM_DISCLOSURE) },
            onOpenPrivacyPolicy = {
                // The privacy policy screen is registered by the settings feature.
                if (navController.graph.findNode(Routes.SETTINGS_PRIVACY) != null) {
                    navController.navigate(Routes.SETTINGS_PRIVACY)
                }
            },
            onBack = { navController.popBackStack() },
        )
    }
    composable(Routes.PERM_SETTINGS) {
        val afterDisclosure =
            remember { navController.previousBackStackEntry?.destination?.route == Routes.PERM_DISCLOSURE }
        if (afterDisclosure) {
            SettingsHandoffRoute(
                onDone = { navController.finishPermissionStep(Routes.PERM_SETTINGS) },
                onDoThisLater = { navController.finishPermissionStep(Routes.PERM_SETTINGS) },
                onBack = { navController.popBackStack() },
            )
        } else {
            // Not reached through the consent tap: send the person to the disclosure first.
            LaunchedEffect(Unit) {
                navController.navigate(Routes.PERM_DISCLOSURE) { popUpTo(Routes.PERM_SETTINGS) { inclusive = true } }
            }
        }
    }
    composable(Routes.PERM_NOTIFICATIONS) {
        NotificationsRoute(
            onDone = {
                navController.navigate(OnboardingFlow.next(Routes.PERM_NOTIFICATIONS)) {
                    popUpTo(Routes.PERM_NOTIFICATIONS) { inclusive = true }
                }
            },
        )
    }
}

/**
 * Ends the Accessibility part: back to Home when the person came from the "Blocking is paused"
 * banner, otherwise on to the next onboarding step. Either way both screens leave the back stack.
 */
private fun NavController.finishPermissionStep(from: String) {
    val fromHome = runCatching { getBackStackEntry(Routes.HOME) }.isSuccess
    if (fromHome) {
        popBackStack(Routes.HOME, inclusive = false)
    } else {
        navigate(OnboardingFlow.next(from)) { popUpTo(Routes.PERM_DISCLOSURE) { inclusive = true } }
    }
}
