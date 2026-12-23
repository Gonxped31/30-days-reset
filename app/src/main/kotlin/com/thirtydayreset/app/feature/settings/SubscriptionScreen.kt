package com.thirtydayreset.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.R
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.feature.paywall.PaywallIcons
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.Instant

@Composable
internal fun SubscriptionRoute(
    viewModel: SubscriptionViewModel,
    onManage: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val nothingFound = stringResource(R.string.pw01_restore_none)
    LaunchedEffect(viewModel) {
        viewModel.nothingToRestore.collect { snackbar.showSnackbar(nothingFound) }
    }
    SubscriptionScreen(
        state,
        onManage = onManage,
        onRestore = viewModel::restore,
        onBack = onBack,
        modifier = modifier,
        snackbar = snackbar,
    )
}

/** ST-06. "Fix payment" and "Manage in Google Play" both lead to the subscription in Google Play. */
@Composable
internal fun SubscriptionScreen(
    state: SubscriptionUiState,
    onManage: () -> Unit,
    onRestore: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState? = null,
) {
    SettingsScaffold(
        title = stringResource(R.string.st06_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbar,
    ) {
        if (state.paymentProblem) {
            PaymentProblemCard(state.blockingOff, onManage)
        }
        if (state.restoreUnavailable) {
            InfoBanner(stringResource(R.string.pw01_banner_offline), PaywallIcons.CloudOff)
        }
        PlanCard(state)
        SettingsRow(
            title = stringResource(R.string.st06_manage),
            supporting = null,
            onClick = onManage,
            trailing = { Icon(SettingsIcons.ChevronRight, contentDescription = null) },
        )
        SettingsRow(title = stringResource(R.string.st06_restore), supporting = null, onClick = onRestore)
        Text(
            stringResource(R.string.st06_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** PW-03's payment problem, with "Fix payment". */
@Composable
private fun PaymentProblemCard(
    blockingOff: Boolean,
    onFixPayment: () -> Unit,
) {
    SettingsCard {
        val text = if (blockingOff) R.string.pw03_payment_hold else R.string.pw03_payment_problem
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onFixPayment) { Text(stringResource(R.string.pw03_fix_payment)) }
    }
}

/** Plan, price and renewal or end date, each only when known. No card when nothing is known. */
@Composable
private fun PlanCard(state: SubscriptionUiState) {
    // "{plan}, renews {date}" already names the plan, and a plan-only text is the title itself.
    val title = state.plan?.takeUnless { state.text is PlanText.Renews }?.let { stringResource(it.nameRes()) }
    val detail = if (state.text is PlanText.PlanName) null else planTextString(state.text)
    if (title == null && state.price == null && detail == null) return

    SettingsCard(Modifier.semantics(mergeDescendants = true) {}) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        if (state.price != null && state.plan != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xxs),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(state.price, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(if (state.plan == Plan.YEARLY) R.string.pw01_per_year else R.string.pw01_per_month),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Preview(state: SubscriptionUiState) {
    ResetTheme { Surface { SubscriptionScreen(state, {}, {}, {}) } }
}

private val PreviewDate: Instant = Instant.parse("2027-01-09T12:00:00Z")

@PreviewLightDark
@Composable
private fun SubscriptionTrialPreview() = Preview(SubscriptionUiState(Plan.YEARLY, "$29.99", PlanText.TrialEnds(PreviewDate)))

@PreviewLightDark
@Composable
private fun SubscriptionRenewsPreview() = Preview(SubscriptionUiState(Plan.MONTHLY, "$7.99", PlanText.Renews(Plan.MONTHLY, PreviewDate)))

@PreviewLightDark
@Composable
private fun SubscriptionActiveNoPricePreview() = Preview(SubscriptionUiState(Plan.YEARLY, text = PlanText.PlanName(Plan.YEARLY)))

@PreviewLightDark
@Composable
private fun SubscriptionUnknownPlanPreview() = Preview(SubscriptionUiState())

@PreviewLightDark
@Composable
private fun SubscriptionPaymentProblemPreview() =
    Preview(SubscriptionUiState(Plan.YEARLY, "$29.99", PlanText.PlanName(Plan.YEARLY), paymentProblem = true))

@PreviewLightDark
@Composable
private fun SubscriptionAccountHoldPreview() =
    Preview(
        SubscriptionUiState(Plan.YEARLY, "$29.99", PlanText.PlanName(Plan.YEARLY), paymentProblem = true, blockingOff = true),
    )

@PreviewLightDark
@Composable
private fun SubscriptionSubscribedPreview() = Preview(SubscriptionUiState(text = PlanText.Subscribed))

@PreviewLightDark
@Composable
private fun SubscriptionEndedPreview() = Preview(SubscriptionUiState(text = PlanText.NotSubscribed))

@PreviewLightDark
@Composable
private fun SubscriptionPendingPreview() = Preview(SubscriptionUiState(text = PlanText.Pending))

@PreviewLightDark
@Composable
private fun SubscriptionOfflinePreview() =
    Preview(SubscriptionUiState(Plan.YEARLY, text = PlanText.PlanName(Plan.YEARLY), restoreUnavailable = true))
