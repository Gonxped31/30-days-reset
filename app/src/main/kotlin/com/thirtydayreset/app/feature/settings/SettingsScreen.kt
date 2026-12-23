package com.thirtydayreset.app.feature.settings

import android.content.Context
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.home.MainTab
import com.thirtydayreset.app.feature.home.MainTabBar
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.Instant
import java.time.LocalTime

/** Where each row leads. The graph fills these with navigation. */
internal class SettingsActions(
    val onUnlockDuration: () -> Unit,
    val onBlockedApps: () -> Unit,
    val onSticker: () -> Unit,
    val onReminders: () -> Unit,
    val onAppearance: () -> Unit,
    val onEndReset: () -> Unit,
    val onPrivacy: () -> Unit,
    val onAccount: () -> Unit,
    val onTurnOnBlocking: () -> Unit,
    val onPlan: (PlanDestination) -> Unit,
)

@Composable
internal fun SettingsRoute(
    viewModel: SettingsViewModel,
    actions: SettingsActions,
    endCancelled: Boolean,
    onEndCancelledShown: () -> Unit,
    onOpenTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }
    val snackbar = remember { SnackbarHostState() }
    val cancelledText = stringResource(state.endCancelledText)
    LaunchedEffect(endCancelled) {
        if (endCancelled) {
            onEndCancelledShown()
            snackbar.showSnackbar(cancelledText)
        }
    }
    SettingsScreen(state, actions, snackbar, modifier, onOpenTab)
}

@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    snackbarHostState: SnackbarHostState?,
    modifier: Modifier = Modifier,
    onOpenTab: ((MainTab) -> Unit)? = null,
) {
    val context = LocalContext.current
    SettingsScaffold(
        title = stringResource(R.string.st01_title),
        onBack = null,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
        bottomBar = { onOpenTab?.let { MainTabBar(selected = MainTab.SETTINGS, onSelect = it) } },
    ) {
        SectionHeader(stringResource(R.string.st01_section_reset))
        SettingsRow(
            title = stringResource(R.string.st01_unlock_title),
            supporting = pluralStringResource(R.plurals.st_minutes, state.unlockMinutes, state.unlockMinutes),
            onClick = actions.onUnlockDuration,
            trailing = { Chevron() },
        )
        SettingsRow(
            title = stringResource(R.string.st01_apps_title),
            supporting = pluralStringResource(R.plurals.st01_apps_value, state.blockedAppCount, state.blockedAppCount),
            onClick = actions.onBlockedApps,
            trailing = { Chevron() },
        )
        SettingsRow(
            title = stringResource(R.string.st01_sticker_title),
            supporting = stickerText(state.sticker),
            onClick = actions.onSticker,
            trailing = { Chevron() },
        )
        SettingsRow(
            title = stringResource(R.string.st01_reminders_title),
            supporting = remindersText(context, state),
            onClick = actions.onReminders,
            trailing = { Chevron() },
        )
        if (state.showEndReset) {
            SettingsRow(
                title = stringResource(R.string.st01_end_title),
                supporting =
                    state.endWait?.let { stringResource(R.string.st01_end_waiting, it.hours, it.minutes) }
                        ?: stringResource(state.endValue),
                onClick = actions.onEndReset,
                trailing = { Chevron() },
            )
        }

        SectionHeader(stringResource(R.string.st01_section_appearance))
        SettingsRow(
            title = stringResource(R.string.st01_theme_title),
            supporting = stringResource(state.themeMode.nameRes()),
            onClick = actions.onAppearance,
            trailing = { Chevron() },
        )

        SectionHeader(stringResource(R.string.st01_section_subscription))
        PlanRow(state.plan, actions.onPlan)

        SectionHeader(stringResource(R.string.st01_section_privacy))
        SettingsRow(
            title = stringResource(R.string.st01_privacy_title),
            supporting = null,
            onClick = actions.onPrivacy,
            trailing = { Chevron() },
        )
        SettingsRow(
            title = stringResource(R.string.st01_accessibility_title),
            supporting =
                stringResource(
                    if (state.accessibilityOn) R.string.st01_accessibility_on else R.string.st01_accessibility_off,
                ),
            onClick = if (state.accessibilityOn) null else actions.onTurnOnBlocking,
        )

        SectionHeader(stringResource(R.string.st01_section_account))
        // TODO(M2): Export my letters. Inert until the letter export exists.
        SettingsRow(stringResource(R.string.st01_export_title), null)
        SettingsRow(
            title = stringResource(R.string.st01_delete_title),
            supporting = null,
            onClick = actions.onAccount,
            trailing = { Chevron() },
        )

        SectionHeader(stringResource(R.string.st01_section_about))
        // TODO(M2): Help and contact. Inert until the support address is decided.
        SettingsRow(stringResource(R.string.st01_help_title), null)
        SettingsRow(stringResource(R.string.st01_version, state.versionName), null)
    }
}

/** Null [plan] (Play Billing off) keeps the row plain and inert. */
@Composable
private fun PlanRow(
    plan: PlanSummary?,
    onPlan: (PlanDestination) -> Unit,
) {
    val title = stringResource(R.string.st01_plan_title)
    if (plan == null) {
        SettingsRow(title, stringResource(R.string.st01_plan_value))
    } else {
        SettingsRow(
            title = title,
            supporting = planTextString(plan.text),
            onClick = { onPlan(plan.destination) },
            trailing = { Chevron() },
        )
    }
}

@Composable
private fun Chevron() {
    Icon(SettingsIcons.ChevronRight, contentDescription = null)
}

@Composable
private fun stickerText(sticker: StickerSummary): String =
    when (sticker) {
        StickerSummary.NotPaired -> stringResource(R.string.st01_sticker_none)
        is StickerSummary.Paired ->
            sticker.location?.let { stringResource(R.string.st01_sticker_paired_at, it) }
                ?: stringResource(R.string.st01_sticker_paired)
    }

@Composable
private fun remindersText(
    context: Context,
    state: SettingsUiState,
): String =
    if (state.remindersEnabled) {
        stringResource(R.string.st01_reminders_on, formatTimeOfDay(context, state.reminderTime))
    } else {
        stringResource(R.string.st01_reminders_off)
    }

private val PreviewActions = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})

@PreviewLightDark
@Composable
private fun SettingsDefaultPreview() {
    ResetTheme {
        Surface {
            SettingsScreen(
                SettingsUiState(
                    unlockMinutes = 15,
                    blockedAppCount = 4,
                    sticker = StickerSummary.Paired("kitchen drawer"),
                    reminderTime = LocalTime.of(21, 0),
                    versionName = "0.1.0",
                ),
                PreviewActions,
                null,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SettingsWaitingPreview() {
    ResetTheme {
        Surface {
            SettingsScreen(
                SettingsUiState(
                    sticker = StickerSummary.NotPaired,
                    remindersEnabled = false,
                    endWait = WaitRemaining(23, 41),
                    accessibilityOn = false,
                    versionName = "0.1.0",
                ),
                PreviewActions,
                null,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SettingsBlockingOffPreview() =
    ResetTheme {
        Surface { SettingsScreen(SettingsUiState(blockingOff = true), PreviewActions, null) }
    }

@PreviewLightDark
@Composable
private fun SettingsPlanPreview() {
    ResetTheme {
        Surface {
            SettingsScreen(
                SettingsUiState(
                    plan =
                        PlanSummary(
                            PlanText.TrialEnds(Instant.parse("2027-01-09T12:00:00Z")),
                            PlanDestination.DETAILS,
                        ),
                    versionName = "0.1.0",
                ),
                PreviewActions,
                null,
            )
        }
    }
}
