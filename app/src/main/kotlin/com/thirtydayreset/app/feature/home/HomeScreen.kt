package com.thirtydayreset.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.thirtydayreset.app.R
import com.thirtydayreset.app.billing.SubscriptionConfig
import com.thirtydayreset.app.feature.permissions.DayNightPreviews
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode
import kotlinx.coroutines.launch

/** HM-01 Today. Stateless: everything comes from [state], everything the person does goes to [onEvent]. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val endWait = (state as? HomeUiState.Content)?.lockStatus as? LockStatus.EndWait
    val cancelledText = stringResource(endWait?.cancelledText ?: R.string.hm01_snackbar_reset_continues)
    val handle: (HomeEvent) -> Unit = { event ->
        if (event == HomeEvent.CancelEnd) scope.launch { snackbarHostState.showSnackbar(cancelledText) }
        onEvent(event)
    }
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { MainTabBar(selected = MainTab.TODAY, onSelect = { handle(HomeEvent.OpenTab(it)) }) },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when (state) {
                // First frame comes from the local database: an empty page, never a spinner.
                HomeUiState.Loading -> Unit
                HomeUiState.Error -> ErrorContent(onRetry = { handle(HomeEvent.Retry) })
                is HomeUiState.Content -> HomeContent(state, handle)
            }
        }
    }
    if (state is HomeUiState.Content) HomeSheetHost(state.sheet, handle)
}

@Composable
private fun ErrorContent(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(ResetTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.hm01_error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRetry, modifier = Modifier.heightIn(min = ResetTheme.spacing.buttonHeight)) {
            Text(stringResource(R.string.hm01_error_retry))
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState.Content,
    onEvent: (HomeEvent) -> Unit,
) {
    val spacing = ResetTheme.spacing
    val locale = rememberLocale()
    Column(
        modifier =
            Modifier
                .widthIn(max = spacing.contentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenMargin, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        // One banner at a time. Priority: payment problem > blocking off > no subscription.
        val banner = state.subscriptionBanner
        when {
            banner == SubscriptionBanner.PAYMENT_PROBLEM || banner == SubscriptionBanner.ACCOUNT_HOLD ->
                WarnBanner(
                    icon = HomeIcons.Hourglass,
                    text =
                        stringResource(
                            if (banner == SubscriptionBanner.ACCOUNT_HOLD) {
                                R.string.pw03_payment_hold
                            } else {
                                R.string.pw03_payment_problem
                            },
                        ),
                    actionLabel = stringResource(R.string.pw03_fix_payment),
                    onAction = { onEvent(HomeEvent.FixPayment) },
                )
            state.blockingPaused ->
                WarnBanner(
                    icon = HomeIcons.LockOpen,
                    text = stringResource(R.string.global_blocking_off),
                    actionLabel = stringResource(R.string.global_blocking_off_action),
                    onAction = { onEvent(HomeEvent.TurnBlockingBackOn) },
                )
            banner == SubscriptionBanner.NOT_STARTED ->
                WarnBanner(
                    icon = HomeIcons.LockOpen,
                    text = stringResource(R.string.pw03_not_started),
                    actionLabel =
                        pluralStringResource(R.plurals.pw01_cta_trial, SubscriptionConfig.TRIAL_DAYS, SubscriptionConfig.TRIAL_DAYS),
                    onAction = { onEvent(HomeEvent.Resubscribe) },
                )
            banner == SubscriptionBanner.ENDED ->
                WarnBanner(
                    icon = HomeIcons.LockOpen,
                    text = stringResource(R.string.pw03_ended),
                    actionLabel = stringResource(R.string.pw03_resubscribe),
                    onAction = { onEvent(HomeEvent.Resubscribe) },
                )
        }

        Header(state, locale)

        if (state.phase == HomePhase.ENDED) {
            EndedBanner(state, locale, onEvent)
        }
        if (state.showMissedYesterday) {
            MissedYesterdayCard(state.currentDay, onOkay = { onEvent(HomeEvent.DismissMissedYesterday) })
        }
        if (state.phase == HomePhase.ACTIVE) {
            CheckInCard(state, onEvent)
        }
        if (state.phase != HomePhase.KEPT_BLOCKING) {
            CalendarCard(state = state, onOpenDay = { onEvent(HomeEvent.OpenDay(it)) })
        }
        if (state.phase == HomePhase.ACTIVE || state.phase == HomePhase.KEPT_BLOCKING) {
            StatusCard(state.lockStatus, onEvent)
        }
        state.letter?.let { LetterCard(it, locale, onClick = { onEvent(HomeEvent.OpenLetter) }) }
        if (state.phase == HomePhase.FINISHED || state.phase == HomePhase.KEPT_BLOCKING) {
            TonalAction(R.string.hm01_finished_action) {
                onEvent(if (state.phase == HomePhase.FINISHED) HomeEvent.StartAnotherReset else HomeEvent.StartNewReset)
            }
        }
    }
}

@Composable
private fun Header(
    state: HomeUiState.Content,
    locale: java.util.Locale,
) {
    val title =
        when (state.phase) {
            HomePhase.ACTIVE -> stringResource(R.string.hm01_title, state.currentDay, state.lengthDays)
            HomePhase.FINISHED, HomePhase.KEPT_BLOCKING -> stringResource(R.string.hm01_title_finished)
            HomePhase.ENDED -> stringResource(R.string.hm01_title_ended)
        }
    Column(verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xxs)) {
        Text(
            text = HomeFormat.weekdayAndDate(state.today, locale),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.dayChangesAtMs?.let { changesAt ->
            Text(
                text = stringResource(R.string.hm01_day_notice, HomeFormat.weekday(state.today, locale), rememberTimeText(changesAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs)) {
            if (state.isDayOne) {
                StatusChip(Glyphs.Check, stringResource(R.string.hm01_chip_day_one))
            } else {
                StatusChip(Glyphs.Check, pluralStringResource(R.plurals.hm01_chip_kept, state.daysKept, state.daysKept))
                if (state.phase != HomePhase.ACTIVE && state.phase != HomePhase.ENDED) {
                    StatusChip(HomeIcons.Today, stringResource(R.string.hm01_chip_of_total, state.lengthDays))
                }
            }
        }
    }
}

@Composable
private fun EndedBanner(
    state: HomeUiState.Content,
    locale: java.util.Locale,
    onEvent: (HomeEvent) -> Unit,
) {
    val endedOn = state.endedOn ?: return
    PaperCard {
        Text(
            text = stringResource(R.string.hm01_ended_banner, HomeFormat.fullDate(endedOn, locale)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        TonalAction(R.string.hm01_ended_action) { onEvent(HomeEvent.StartNewReset) }
    }
}

@Composable
private fun TonalAction(
    label: Int,
    onClick: () -> Unit,
) {
    FilledTonalButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget)) {
        Text(text = stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun MissedYesterdayCard(
    currentDay: Int,
    onOkay: () -> Unit,
) {
    PaperCard {
        IconTextRow(
            icon = HomeIcons.Moon,
            title = stringResource(R.string.hm01_missed_yesterday_body, currentDay),
            iconTint = MaterialTheme.colorScheme.tertiary,
        )
        TextButton(onClick = onOkay, modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget)) {
            Text(stringResource(R.string.hm01_missed_yesterday_action))
        }
    }
}

@Composable
private fun CheckInCard(
    state: HomeUiState.Content,
    onEvent: (HomeEvent) -> Unit,
) {
    if (state.checkedInToday) {
        PaperCard {
            IconTextRow(
                icon = Glyphs.Check,
                title =
                    stringResource(
                        if (state.isEvening) R.string.hm01_checked_in_evening else R.string.hm01_checked_in_day,
                    ),
                trailing = {
                    TextButton(
                        onClick = { onEvent(HomeEvent.ChangeTodayCheckIn) },
                        modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget),
                    ) {
                        Text(stringResource(R.string.hm01_checked_in_change))
                    }
                },
            )
        }
    } else {
        PaperCard {
            Text(
                text = stringResource(R.string.hm01_checkin_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text =
                    stringResource(
                        if (state.isDayOne) R.string.hm01_checkin_body_day_one else R.string.hm01_checkin_body,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { onEvent(HomeEvent.OpenCheckIn) },
                modifier = Modifier.padding(top = ResetTheme.spacing.sm).heightIn(min = ResetTheme.spacing.smallButtonHeight),
            ) {
                Text(text = stringResource(R.string.hm01_checkin_action), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun StatusCard(
    status: LockStatus,
    onEvent: (HomeEvent) -> Unit,
) {
    when (status) {
        is LockStatus.Locked ->
            PaperCard {
                IconTextRow(
                    icon = Glyphs.Lock,
                    title = pluralStringResource(R.plurals.hm01_status_locked, status.appCount, status.appCount),
                    body =
                        status.keyLocation?.let { stringResource(R.string.hm01_status_sticker_location, it) }
                            ?: stringResource(R.string.hm01_status_tap_sticker),
                    // TODO(M2): up to three friend avatars (taps open Friends), placeholder circles while loading.
                )
            }
        is LockStatus.Unlocked ->
            PaperCard {
                IconTextRow(
                    icon = HomeIcons.LockOpen,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    title = pluralStringResource(R.plurals.hm01_status_unlocked, status.minutesLeft, status.minutesLeft),
                    body = stringResource(R.string.hm01_status_locks_again, rememberTimeText(status.untilMs)),
                    trailing = {
                        TextButton(
                            onClick = { onEvent(HomeEvent.LockNow) },
                            modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget),
                        ) {
                            Text(stringResource(R.string.hm01_status_lock_now))
                        }
                    },
                )
            }
        is LockStatus.EmergencyWait ->
            PaperCard(onClick = { onEvent(HomeEvent.OpenEmergencyWait) }) {
                IconTextRow(
                    icon = HomeIcons.Key,
                    title = stringResource(R.string.hm01_status_emergency_title, status.hours, status.minutes),
                    body = stringResource(R.string.hm01_status_emergency_body),
                )
            }
        is LockStatus.EndWait ->
            PaperCard {
                IconTextRow(
                    icon = HomeIcons.Hourglass,
                    title = stringResource(status.title, status.hours, status.minutes),
                    body =
                        stringResource(
                            if (status.blockingOff) R.string.hm01_status_paused_body else R.string.hm01_status_end_body,
                        ),
                    trailing = {
                        TextButton(
                            onClick = { onEvent(HomeEvent.CancelEnd) },
                            modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget),
                        ) {
                            Text(stringResource(R.string.hm01_status_end_cancel))
                        }
                    },
                )
            }
        LockStatus.Paused ->
            PaperCard {
                IconTextRow(
                    icon = HomeIcons.LockOpen,
                    title = stringResource(R.string.hm01_status_paused_title),
                    body = stringResource(R.string.hm01_status_paused_body),
                )
            }
    }
}

@Composable
private fun LetterCard(
    letter: LetterCardState,
    locale: java.util.Locale,
    onClick: () -> Unit,
) {
    val (title, body, description) =
        when (letter) {
            is LetterCardState.Sealed ->
                Triple(
                    pluralStringResource(R.plurals.hm01_letter_opens_in, letter.daysUntil, letter.daysUntil),
                    null,
                    stringResource(R.string.hm01_letter_sealed_tb, HomeFormat.monthAndDay(letter.opensOn, locale)),
                )
            is LetterCardState.SealedUntil ->
                Triple(
                    stringResource(R.string.hm01_letter_opens_on, HomeFormat.monthAndDay(letter.opensOn, locale)),
                    stringResource(R.string.hm01_letter_stays_sealed),
                    null,
                )
            is LetterCardState.ReadAgain ->
                Triple(
                    stringResource(R.string.hm01_letter_read_again),
                    stringResource(R.string.hm01_letter_written, HomeFormat.monthAndDay(letter.writtenOn, locale)),
                    null,
                )
        }
    PaperCard(
        onClick = onClick,
        modifier = if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else Modifier,
    ) {
        IconTextRow(icon = Glyphs.Mail, title = title, body = body)
    }
}

// region Previews

@Preview(name = "Today, mid reset, day", widthDp = 380, heightDp = 1100)
@Composable
private fun TodayDayPreview() = ResetTheme(ThemeMode.Day) { HomeScreen(HomePreviewData.midReset(), {}) }

@Preview(name = "Today, mid reset, night", widthDp = 380, heightDp = 1100)
@Composable
private fun TodayNightPreview() = ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.midReset(), {}) }

@Preview(name = "Today, checked in, night", widthDp = 380, heightDp = 1100)
@Composable
private fun TodayCheckedInPreview() = ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.midReset(checkedIn = true), {}) }

@Preview(name = "Today, day one, day", widthDp = 380, heightDp = 1000)
@Composable
private fun TodayDayOnePreview() = ResetTheme(ThemeMode.Day) { HomeScreen(HomePreviewData.dayOne(), {}) }

@Preview(name = "Today, day one, night", widthDp = 380, heightDp = 1000)
@Composable
private fun TodayDayOneNightPreview() = ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.dayOne(), {}) }

@Preview(name = "Today, missed yesterday, night", widthDp = 380, heightDp = 1200)
@Composable
private fun TodayMissedYesterdayPreview() =
    ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.midReset(missedYesterdayCard = true), {}) }

@Preview(name = "Today, unlocked, day", widthDp = 380, heightDp = 1100)
@Composable
private fun TodayUnlockedPreview() =
    ResetTheme(ThemeMode.Day) { HomeScreen(HomePreviewData.midReset(lock = LockStatus.Unlocked(1_800_000_000_000L, 12)), {}) }

@Preview(name = "Today, emergency wait, night", widthDp = 380, heightDp = 1100)
@Composable
private fun TodayEmergencyPreview() =
    ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.midReset(lock = LockStatus.EmergencyWait(18, 5)), {}) }

@Preview(name = "Today, end wait, day", widthDp = 380, heightDp = 1100)
@Composable
private fun TodayEndWaitPreview() =
    ResetTheme(ThemeMode.Day) { HomeScreen(HomePreviewData.midReset(lock = LockStatus.EndWait(23, 40)), {}) }

@PreviewLightDark
@Composable
private fun TodayKeptEndWaitPreview() =
    ResetTheme { HomeScreen(HomePreviewData.keptBlocking().copy(lockStatus = LockStatus.EndWait(23, 40, keptBlocking = true)), {}) }

@Preview(name = "Today, blocking paused, night", widthDp = 380, heightDp = 1200)
@Composable
private fun TodayBlockingPausedPreview() = ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.midReset(blockingPaused = true), {}) }

@Preview(name = "Subscription ended", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun TodaySubscriptionEndedPreview() =
    ResetTheme { HomeScreen(HomePreviewData.midReset().copy(subscriptionBanner = SubscriptionBanner.ENDED), {}) }

@Preview(name = "Payment problem, night", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun TodayPaymentProblemPreview() =
    ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.midReset().copy(subscriptionBanner = SubscriptionBanner.PAYMENT_PROBLEM), {}) }

@DayNightPreviews
@Composable
private fun TodayNotStartedPreview() =
    ResetTheme {
        HomeScreen(HomePreviewData.midReset(lock = LockStatus.Paused).copy(subscriptionBanner = SubscriptionBanner.NOT_STARTED), {})
    }

@DayNightPreviews
@Composable
private fun TodayAccountHoldPreview() =
    ResetTheme {
        HomeScreen(HomePreviewData.midReset(lock = LockStatus.Paused).copy(subscriptionBanner = SubscriptionBanner.ACCOUNT_HOLD), {})
    }

@Preview(name = "Today, letters-only, day", widthDp = 360, heightDp = 1100)
@Composable
private fun TodayPausedDayPreview() =
    ResetTheme(ThemeMode.Day) {
        HomeScreen(HomePreviewData.midReset(lock = LockStatus.Paused).copy(subscriptionBanner = SubscriptionBanner.ENDED), {})
    }

@Preview(name = "Today, letters-only, night", widthDp = 360, heightDp = 1100)
@Composable
private fun TodayPausedNightPreview() =
    ResetTheme(ThemeMode.Night) {
        HomeScreen(HomePreviewData.midReset(lock = LockStatus.Paused).copy(subscriptionBanner = SubscriptionBanner.ENDED), {})
    }

@Preview(name = "Today, after day 30, day", widthDp = 380, heightDp = 900)
@Composable
private fun TodayFinishedPreview() = ResetTheme(ThemeMode.Day) { HomeScreen(HomePreviewData.finished(), {}) }

@Preview(name = "Today, after day 30, night", widthDp = 380, heightDp = 900)
@Composable
private fun TodayFinishedNightPreview() = ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.finished(), {}) }

@Preview(name = "Today, reset ended, day", widthDp = 380, heightDp = 900)
@Composable
private fun TodayEndedDayPreview() = ResetTheme(ThemeMode.Day) { HomeScreen(HomePreviewData.ended(), {}) }

@DayNightPreviews
@Composable
private fun TodayKeptBlockingPreview() = ResetTheme { HomeScreen(HomePreviewData.keptBlocking(), {}) }

@Preview(name = "Today, reset ended, night", widthDp = 380, heightDp = 900)
@Composable
private fun TodayEndedPreview() = ResetTheme(ThemeMode.Night) { HomeScreen(HomePreviewData.ended(), {}) }

@Preview(name = "Today, loading, day", widthDp = 380, heightDp = 400)
@Composable
private fun TodayLoadingPreview() = ResetTheme(ThemeMode.Day) { HomeScreen(HomeUiState.Loading, {}) }

@Preview(name = "Today, error, night", widthDp = 380, heightDp = 400)
@Composable
private fun TodayErrorPreview() = ResetTheme(ThemeMode.Night) { HomeScreen(HomeUiState.Error, {}) }

// endregion
