package com.thirtydayreset.app.feature.onboarding.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.thirtydayreset.app.BuildConfig

/** ON-01 wired up. [invite] is set when the app was opened from an invite link. */
@Composable
internal fun WelcomeRoute(
    onBegin: () -> Unit,
    onHaveInviteCode: () -> Unit,
    modifier: Modifier = Modifier,
    invite: WelcomeInvite? = null,
) {
    val state =
        remember(invite) {
            WelcomeUiState(
                invite = invite,
                termsUrl = "https://${BuildConfig.INVITE_HOST}/terms",
                privacyUrl = "https://${BuildConfig.INVITE_HOST}/privacy",
            )
        }
    WelcomeScreen(state = state, onBegin = onBegin, onHaveInviteCode = onHaveInviteCode, modifier = modifier)
}

/** ON-02 wired up. */
@Composable
internal fun HowItWorksRoute(
    onBack: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HowItWorksScreen(onBack = onBack, onContinue = onContinue, modifier = modifier)
}
