package com.thirtydayreset.app.feature.permissions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.blocking.api.Requirement
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

internal sealed interface HandoffAction {
    data object Back : HandoffAction

    data object OpenSettings : HandoffAction

    data object Continue : HandoffAction

    data object DoThisLater : HandoffAction
}

/** PERM-02. Only reached after the consent tap on PERM-01 (the graph checks that). */
@Composable
internal fun SettingsHandoffRoute(
    onDone: () -> Unit,
    onDoThisLater: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as ResetApp
    val engine = app.graph.blockingEngine
    val viewModel: SettingsHandoffViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer {
                        SettingsHandoffViewModel(isServiceOn = { engine.isMet(Requirement.ACCESSIBILITY_SERVICE) })
                    }
                },
        )
    val state by viewModel.state.collectAsState()

    // Ask again every time the person comes back from the system settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.onResumed() }
    }
    LaunchedEffect(viewModel) { viewModel.done.collect { onDone() } }

    SettingsHandoffScreen(
        state = state,
        onAction = { action ->
            when (action) {
                HandoffAction.Back -> onBack()
                HandoffAction.OpenSettings -> {
                    viewModel.onSettingsOpened()
                    context.openAccessibilitySettings(engine.settingsIntent(Requirement.ACCESSIBILITY_SERVICE))
                }
                HandoffAction.Continue -> viewModel.onContinue()
                HandoffAction.DoThisLater -> onDoThisLater()
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun SettingsHandoffScreen(
    state: HandoffUiState,
    onAction: (HandoffAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.stage == HandoffStage.Enabled) {
        EnabledContent(onContinue = { onAction(HandoffAction.Continue) }, modifier = modifier)
        return
    }
    val notEnabled = state.stage == HandoffStage.NotEnabled
    PermissionsScaffold(
        modifier = modifier,
        onBack = { onAction(HandoffAction.Back) },
        backDescription = stringResource(R.string.perm02_back),
        actions = {
            PrimaryAction(
                text = stringResource(if (notEnabled) R.string.perm02_try_again else R.string.perm02_open_settings),
            ) { onAction(HandoffAction.OpenSettings) }
            if (notEnabled) {
                TextButton(
                    onClick = { onAction(HandoffAction.DoThisLater) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
                ) {
                    Text(stringResource(R.string.perm02_later), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    ) {
        Text(
            text = stringResource(R.string.perm02_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = ResetTheme.spacing.xs),
        )
        if (notEnabled) {
            Row(
                modifier =
                    Modifier
                        .padding(top = ResetTheme.spacing.md)
                        .fillMaxWidth()
                        .background(ResetTheme.colors.warnContainer, ResetShape.Card)
                        .padding(ResetTheme.spacing.md)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(
                    text = stringResource(R.string.perm02_not_on),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ResetTheme.colors.onWarnContainer,
                )
            }
        }
        Column(
            modifier = Modifier.padding(top = ResetTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
        ) {
            listOf(R.string.perm02_step1, R.string.perm02_step2, R.string.perm02_step3).forEach { step ->
                Text(
                    text = AnnotatedString.fromHtml(stringResource(step)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        ToggleIllustration(Modifier.padding(top = ResetTheme.spacing.xl))
    }
}

/** A generic picture of the switch the person is looking for, not a screenshot of any phone. */
@Composable
private fun ToggleIllustration(modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(ResetTheme.colors.paperCard, ResetShape.Card)
                .padding(horizontal = ResetTheme.spacing.md, vertical = ResetTheme.spacing.sm)
                .clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.perm02_toggle_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(checked = true, onCheckedChange = null)
    }
}

@Composable
private fun EnabledContent(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PermissionsScaffold(
        modifier = modifier,
        actions = { PrimaryAction(stringResource(R.string.perm02_continue), onClick = onContinue) },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = ResetTheme.spacing.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(96.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    PermissionsIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(56.dp),
                )
            }
            Text(
                text = stringResource(R.string.perm02_on_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = ResetTheme.spacing.xl).semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                text = stringResource(R.string.perm02_on_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = ResetTheme.spacing.sm),
            )
        }
    }
}

private fun Context.openAccessibilitySettings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
}

@DayNightPreviews
@Composable
private fun HandoffStepsPreview() = HandoffPreview(HandoffStage.Steps)

@DayNightPreviews
@Composable
private fun HandoffEnabledPreview() = HandoffPreview(HandoffStage.Enabled)

@DayNightPreviews
@Composable
private fun HandoffNotEnabledPreview() = HandoffPreview(HandoffStage.NotEnabled)

@Composable
private fun HandoffPreview(stage: HandoffStage) {
    ResetTheme { SettingsHandoffScreen(state = HandoffUiState(stage), onAction = {}) }
}
