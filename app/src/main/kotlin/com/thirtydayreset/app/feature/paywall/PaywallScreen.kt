package com.thirtydayreset.app.feature.paywall

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.SubscriptionConfig
import com.thirtydayreset.app.feature.home.HomeIcons
import com.thirtydayreset.app.feature.permissions.DayNightPreviews
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

/** PW-01 Paywall. Stateless: the route feeds it [PaywallUiState] and handles navigation events. */
@Composable
fun PaywallScreen(
    state: PaywallUiState,
    onEvent: (PaywallEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val spacing = ResetTheme.spacing
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = spacing.contentMaxWidth)
                    .fillMaxSize()
                    .padding(horizontal = spacing.screenMargin),
        ) {
            TopBar(onClose = { onEvent(PaywallEvent.Close) }, onRestore = { onEvent(PaywallEvent.RestoreClicked) }, enabled = !state.busy)
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Title(state)
                Intro(state)
                PlanCards(state, onSelect = { onEvent(PaywallEvent.SelectPlan(it)) })
                Explanation(state)
                NoteLine()
                Legal(state, onTerms = { onEvent(PaywallEvent.OpenTerms) }, onPrivacy = { onEvent(PaywallEvent.OpenPrivacy) })
            }
            SnackbarHost(snackbar)
            PrimaryButton(state, onClick = { onEvent(PaywallEvent.PrimaryClicked) })
        }
    }
}

@Composable
private fun TopBar(
    onClose: () -> Unit,
    onRestore: () -> Unit,
    enabled: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onClose) {
            Icon(Glyphs.Close, contentDescription = stringResource(R.string.pw01_close))
        }
        TextButton(onClick = onRestore, enabled = enabled, modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget)) {
            Text(stringResource(R.string.pw01_restore), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Title(state: PaywallUiState) {
    val days = state.trialDays
    Text(
        text =
            if (days != null) {
                pluralStringResource(R.plurals.pw01_title_trial, days, days)
            } else {
                stringResource(R.string.pw01_title_continue)
            },
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
    )
}

/** The intro line, or the banner that replaces it. */
@Composable
private fun Intro(state: PaywallUiState) {
    when (state.banner) {
        PaywallBanner.OFFLINE ->
            PaywallBannerCard(
                icon = PaywallIcons.CloudOff,
                text = stringResource(R.string.pw01_banner_offline),
                container = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
            )
        PaywallBanner.PAYMENT_PENDING ->
            PaywallBannerCard(
                icon = HomeIcons.Hourglass,
                text = stringResource(R.string.pw01_banner_pending),
                container = ResetTheme.colors.warnContainer,
                content = ResetTheme.colors.onWarnContainer,
            )
        null ->
            Text(
                text = stringResource(R.string.pw01_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }
}

@Composable
private fun PaywallBannerCard(
    icon: ImageVector,
    text: String,
    container: Color,
    content: Color,
) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = container) {
        Row(
            modifier = Modifier.padding(ResetTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = content)
        }
    }
}

@Composable
private fun PlanCards(
    state: PaywallUiState,
    onSelect: (Plan) -> Unit,
) {
    val loaded = state.prices as? PaywallPrices.Loaded
    val trial = state.trialDays
    val yearlyPrice = loaded?.yearly
    val monthlyPrice = loaded?.monthly
    val yearlySubtitle =
        if (trial != null) {
            pluralStringResource(R.plurals.pw01_yearly_trial_sub, trial, trial)
        } else {
            stringResource(R.string.pw01_yearly_paid_sub)
        }
    val yearlyDescription =
        when {
            yearlyPrice == null -> stringResource(R.string.pw01_tb_yearly_unavailable)
            trial != null -> pluralStringResource(R.plurals.pw01_tb_yearly_trial, trial, yearlyPrice, trial)
            else -> stringResource(R.string.pw01_tb_yearly, yearlyPrice)
        }
    val monthlyDescription =
        monthlyPrice?.let { stringResource(R.string.pw01_tb_monthly, it) } ?: stringResource(R.string.pw01_tb_monthly_unavailable)

    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm)) {
        PlanCard(
            title = stringResource(R.string.pw01_yearly),
            badge = stringResource(R.string.pw01_badge_best_value),
            subtitle = yearlySubtitle,
            price = yearlyPrice,
            pricesLoading = state.prices == PaywallPrices.Loading,
            per = stringResource(R.string.pw01_per_year),
            selected = state.selected == Plan.YEARLY,
            description = describe(yearlyDescription, state.selected == Plan.YEARLY, position = 1),
            onSelect = { onSelect(Plan.YEARLY) },
        )
        PlanCard(
            title = stringResource(R.string.pw01_monthly),
            badge = null,
            subtitle = stringResource(R.string.pw01_monthly_sub),
            price = monthlyPrice,
            pricesLoading = state.prices == PaywallPrices.Loading,
            per = stringResource(R.string.pw01_per_month),
            selected = state.selected == Plan.MONTHLY,
            description = describe(monthlyDescription, state.selected == Plan.MONTHLY, position = 2),
            onSelect = { onSelect(Plan.MONTHLY) },
        )
    }
}

/** "Yearly, $29.99 per year, 7 days free, selected, 1 of 2". */
@Composable
private fun describe(
    base: String,
    selected: Boolean,
    position: Int,
): String =
    listOfNotNull(
        base,
        stringResource(R.string.pw01_tb_selected).takeIf { selected },
        stringResource(R.string.pw01_tb_position, position, PLAN_COUNT),
    ).joinToString(", ")

@Composable
private fun PlanCard(
    title: String,
    badge: String?,
    subtitle: String,
    price: String?,
    pricesLoading: Boolean,
    per: String,
    selected: Boolean,
    description: String,
    onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = ResetTheme.colors.paperCard,
        border = if (selected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = PLAN_CARD_MIN_HEIGHT)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                    .clearAndSetSemantics { contentDescription = description }
                    .padding(horizontal = ResetTheme.spacing.md, vertical = ResetTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
        ) {
            SelectionMark(selected)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    if (badge != null) {
                        Surface(shape = ResetShape.Badge, color = colors.secondaryContainer) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = ResetTheme.spacing.xs, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                when {
                    price != null -> Text(price, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    pricesLoading ->
                        Box(
                            modifier =
                                Modifier
                                    .size(width = 56.dp, height = 20.dp)
                                    .background(ResetTheme.colors.skeleton, ResetShape.Badge),
                        )
                    else ->
                        Text(
                            stringResource(R.string.pw01_price_unavailable),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                        )
                }
                Text(per, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** A filled circle with a check when selected, an empty ring otherwise: selection never relies on color alone. */
@Composable
private fun SelectionMark(selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    if (selected) {
        Box(modifier = Modifier.size(24.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Glyphs.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
        }
    } else {
        Box(
            modifier =
                Modifier
                    .size(24.dp)
                    .background(ResetTheme.colors.paperCard, CircleShape)
                    .padding(1.dp)
                    .background(colors.outline, CircleShape)
                    .padding(2.dp)
                    .background(ResetTheme.colors.paperCard, CircleShape),
        )
    }
}

/** The trial timeline, or the single billing sentence for the other cases. */
@Composable
private fun Explanation(state: PaywallUiState) {
    val loaded = state.prices as? PaywallPrices.Loaded
    val trial = state.trialDays
    when {
        state.selected == Plan.MONTHLY -> {
            val price = loaded?.monthly
            if (price != null) PlainSentence(stringResource(R.string.pw01_tl_monthly, price))
        }
        trial == null -> {
            val price = loaded?.yearly
            PlainSentence(
                if (price != null) stringResource(R.string.pw01_tl_yearly_paid, price) else stringResource(R.string.pw01_tl_charge_unknown),
            )
        }
        else -> {
            val chargeText =
                loaded?.yearly?.let { stringResource(R.string.pw01_tl_charge, it) } ?: stringResource(R.string.pw01_tl_charge_unknown)
            Timeline(
                listOf(
                    TimelineRow(Glyphs.Check, stringResource(R.string.pw01_tl_today), stringResource(R.string.pw01_tl_today_body)),
                    TimelineRow(
                        Glyphs.Notifications,
                        stringResource(R.string.pw01_tl_day, SubscriptionConfig.reminderDay(trial)),
                        stringResource(R.string.pw01_tl_reminder),
                    ),
                    TimelineRow(PaywallIcons.Payment, stringResource(R.string.pw01_tl_day, trial), chargeText),
                ),
            )
        }
    }
}

@Composable
private fun PlainSentence(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
}

private data class TimelineRow(
    val icon: ImageVector,
    val label: String,
    val text: String,
)

/** 24 dp circular icons joined by a 2 dp `outlineVariant` line (design-system "Timeline"). */
@Composable
private fun Timeline(rows: List<TimelineRow>) {
    Column {
        rows.forEachIndexed { index, row ->
            Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(24.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            row.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (index < rows.lastIndex) {
                        Box(modifier = Modifier.width(2.dp).weight(1f).background(MaterialTheme.colorScheme.outlineVariant))
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).padding(bottom = if (index < rows.lastIndex) ResetTheme.spacing.md else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(row.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(row.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun NoteLine() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm)) {
        Icon(Glyphs.Mail, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Text(stringResource(R.string.pw01_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Play's subscription disclosure. bodyMedium, never smaller. */
@Composable
private fun Legal(
    state: PaywallUiState,
    onTerms: () -> Unit,
    onPrivacy: () -> Unit,
) {
    val ending =
        when {
            state.trialApplies -> stringResource(R.string.pw01_legal_trial)
            state.selected == Plan.MONTHLY -> stringResource(R.string.pw01_legal_keep_month)
            else -> stringResource(R.string.pw01_legal_keep_period)
        }
    Column {
        Text(
            text = stringResource(R.string.pw01_legal_cancel) + " " + ending,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row {
            TextButton(onClick = onTerms, modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget)) {
                Text(stringResource(R.string.pw01_terms), style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = onPrivacy, modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget)) {
                Text(stringResource(R.string.pw01_privacy), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun PrimaryButton(
    state: PaywallUiState,
    onClick: () -> Unit,
) {
    val modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight)
    val primary = state.primary
    Column(modifier = Modifier.padding(vertical = ResetTheme.spacing.xs)) {
        when (primary) {
            PaywallPrimary.BackToApp ->
                FilledTonalButton(onClick = onClick, modifier = modifier) { ButtonLabel(stringResource(R.string.pw01_cta_back)) }
            PaywallPrimary.Loading ->
                Button(onClick = {}, enabled = false, modifier = modifier) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Box(Modifier.size(ResetTheme.spacing.xs))
                    ButtonLabel(stringResource(R.string.pw01_cta_loading))
                }
            PaywallPrimary.TryAgain ->
                Button(onClick = onClick, modifier = modifier) {
                    Icon(PaywallIcons.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                    Box(Modifier.size(ResetTheme.spacing.xs))
                    ButtonLabel(stringResource(R.string.pw01_cta_retry))
                }
            is PaywallPrimary.StartTrial ->
                Button(onClick = onClick, enabled = !state.busy, modifier = modifier) {
                    ButtonLabel(pluralStringResource(R.plurals.pw01_cta_trial, primary.days, primary.days))
                }
            is PaywallPrimary.Subscribe ->
                Button(onClick = onClick, enabled = !state.busy, modifier = modifier) {
                    ButtonLabel(
                        stringResource(
                            if (primary.plan == Plan.YEARLY) R.string.pw01_cta_subscribe_year else R.string.pw01_cta_subscribe_month,
                            primary.price,
                        ),
                    )
                }
        }
    }
}

@Composable
private fun ButtonLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}

private const val PLAN_COUNT = 2
private val PLAN_CARD_MIN_HEIGHT = 72.dp

// region previews

private fun previewLoaded(
    selected: Plan = Plan.YEARLY,
    trialDays: Int? = SubscriptionConfig.TRIAL_DAYS,
) = PaywallUiState(
    selected = selected,
    prices = PaywallPrices.Loaded(yearly = "\$29.99", monthly = "\$7.99"),
    trialDays = trialDays,
)

@DayNightPreviews
@Composable
private fun PaywallYearlyPreview() = ResetTheme { PaywallScreen(previewLoaded(), {}) }

@DayNightPreviews
@Composable
private fun PaywallMonthlyPreview() = ResetTheme { PaywallScreen(previewLoaded(Plan.MONTHLY), {}) }

@DayNightPreviews
@Composable
private fun PaywallLoadingPreview() = ResetTheme { PaywallScreen(PaywallUiState(trialDays = SubscriptionConfig.TRIAL_DAYS), {}) }

@DayNightPreviews
@Composable
private fun PaywallNotEligiblePreview() = ResetTheme { PaywallScreen(previewLoaded(trialDays = null), {}) }

@DayNightPreviews
@Composable
private fun PaywallOfflinePreview() =
    ResetTheme { PaywallScreen(PaywallUiState(prices = PaywallPrices.Unavailable, trialDays = SubscriptionConfig.TRIAL_DAYS), {}) }

@DayNightPreviews
@Composable
private fun PaywallPendingPreview() = ResetTheme { PaywallScreen(previewLoaded().copy(paymentPending = true), {}) }

@Preview(name = "Largest font", showBackground = true, widthDp = 360, heightDp = 780, fontScale = 2f)
@Composable
private fun PaywallLargeFontPreview() = ResetTheme { PaywallScreen(previewLoaded(), {}) }

// endregion
