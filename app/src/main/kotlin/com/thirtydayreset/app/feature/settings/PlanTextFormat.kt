package com.thirtydayreset.app.feature.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.thirtydayreset.app.R
import com.thirtydayreset.app.billing.Plan
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@StringRes
internal fun Plan.nameRes(): Int =
    when (this) {
        Plan.YEARLY -> R.string.pw01_yearly
        Plan.MONTHLY -> R.string.pw01_monthly
    }

/** The words for [text], or null when there is nothing truthful to say. */
@Composable
internal fun planTextString(text: PlanText): String? =
    when (text) {
        is PlanText.TrialEnds -> stringResource(R.string.st06_trial_ends, planDate(text.endsAt))
        is PlanText.Renews -> stringResource(R.string.st06_renews, stringResource(text.plan.nameRes()), planDate(text.at))
        is PlanText.PlanName -> stringResource(text.plan.nameRes())
        PlanText.NotSubscribed -> stringResource(R.string.st01_plan_value)
        PlanText.Pending -> stringResource(R.string.pw01_banner_pending)
        PlanText.Subscribed -> stringResource(R.string.st06_subscribed)
        PlanText.Unknown -> null
    }

@Composable
private fun planDate(instant: Instant): String =
    DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(LocalConfiguration.current.locales[0])
        .format(instant.atZone(ZoneId.systemDefault()))
