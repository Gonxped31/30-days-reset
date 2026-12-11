package com.thirtydayreset.app.feature.permissions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.blocking.api.Requirement
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

internal sealed interface DisclosureAction {
    data object Back : DisclosureAction

    /** The explicit consent tap. The only way on to the system settings. */
    data object Agree : DisclosureAction

    data object NotNow : DisclosureAction

    data object OpenPrivacyPolicy : DisclosureAction

    /** "Go back" on the sheet, or dismissing it. Never consent. */
    data object DismissSheet : DisclosureAction

    data object ContinueWithoutBlocking : DisclosureAction
}

/**
 * PERM-01 plus the PERM-01b sheet. [onAgree] opens PERM-02. [onServiceAlreadyOn] and
 * [onContinueWithoutBlocking] leave the permission step without it.
 */
@Composable
internal fun DisclosureRoute(
    onAgree: () -> Unit,
    onContinueWithoutBlocking: () -> Unit,
    onServiceAlreadyOn: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = LocalContext.current.applicationContext as ResetApp
    val viewModel: DisclosureViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer {
                        val engine = app.graph.blockingEngine
                        DisclosureViewModel { engine.isMet(Requirement.ACCESSIBILITY_SERVICE) }
                    }
                },
        )
    val state by viewModel.state.collectAsState()
    LaunchedEffect(viewModel) {
        if (viewModel.serviceAlreadyOn) onServiceAlreadyOn()
    }
    // A service that is already on never shows the disclosure, not even for a frame.
    if (viewModel.serviceAlreadyOn) return

    DisclosureScreen(
        state = state,
        onAction = { action ->
            when (action) {
                DisclosureAction.Back -> onBack()
                DisclosureAction.Agree -> onAgree()
                DisclosureAction.NotNow -> viewModel.onNotNow()
                DisclosureAction.OpenPrivacyPolicy -> onOpenPrivacyPolicy()
                DisclosureAction.DismissSheet -> viewModel.onSheetDismissed()
                DisclosureAction.ContinueWithoutBlocking -> {
                    viewModel.onSheetDismissed()
                    onContinueWithoutBlocking()
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun DisclosureScreen(
    state: DisclosureUiState,
    onAction: (DisclosureAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    PermissionsScaffold(
        modifier = modifier,
        onBack = { onAction(DisclosureAction.Back) },
        backDescription = stringResource(R.string.perm01_back),
        stepLabel = stringResource(R.string.perm01_step),
        actions = {
            PrimaryAction(stringResource(R.string.perm01_agree)) { onAction(DisclosureAction.Agree) }
            TextButton(
                onClick = { onAction(DisclosureAction.NotNow) },
                modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
            ) {
                Text(stringResource(R.string.perm01_not_now), style = MaterialTheme.typography.labelLarge)
            }
        },
    ) {
        IconTile(Modifier.padding(top = ResetTheme.spacing.xs)) { ShieldGlyph() }
        Text(
            text = stringResource(R.string.perm01_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = ResetTheme.spacing.md),
        )
        Text(
            text = stringResource(R.string.perm01_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = ResetTheme.spacing.sm),
        )
        Column(
            modifier =
                Modifier
                    .padding(top = ResetTheme.spacing.lg)
                    .fillMaxWidth()
                    .background(ResetTheme.colors.paperCard, ResetShape.Card)
                    .padding(ResetTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
        ) {
            DisclosureRow(
                icon = PermissionsIcons.Check,
                tint = MaterialTheme.colorScheme.primary,
                title = stringResource(R.string.perm01_row1_title),
                body = stringResource(R.string.perm01_row1_body),
            )
            DisclosureRow(
                icon = PermissionsIcons.Close,
                tint = MaterialTheme.colorScheme.error,
                title = stringResource(R.string.perm01_row2_title),
                body = stringResource(R.string.perm01_row2_body),
            )
        }
        Text(
            text = stringResource(R.string.perm01_body_off),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = ResetTheme.spacing.md),
        )
        TextButton(
            onClick = { onAction(DisclosureAction.OpenPrivacyPolicy) },
            modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.perm01_privacy_link), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (state.notNowSheetVisible) {
        NotNowSheet(
            onGoBack = { onAction(DisclosureAction.DismissSheet) },
            onContinueWithoutBlocking = { onAction(DisclosureAction.ContinueWithoutBlocking) },
        )
    }
}

@Composable
private fun DisclosureRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    body: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md)) {
        Icon(icon, contentDescription = null, tint = tint)
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = ResetTheme.spacing.xxs),
            )
        }
    }
}

/** A flat shield drawn from one path: the tile icon of the disclosure. Decorative. */
@Composable
private fun ShieldGlyph(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSecondaryContainer
    Canvas(modifier.size(28.dp).clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        val shield =
            Path().apply {
                moveTo(w * 0.5f, h * 0.04f)
                lineTo(w * 0.9f, h * 0.2f)
                lineTo(w * 0.9f, h * 0.5f)
                cubicTo(w * 0.9f, h * 0.76f, w * 0.7f, h * 0.92f, w * 0.5f, h * 0.98f)
                cubicTo(w * 0.3f, h * 0.92f, w * 0.1f, h * 0.76f, w * 0.1f, h * 0.5f)
                lineTo(w * 0.1f, h * 0.2f)
                close()
            }
        drawPath(shield, color)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotNowSheet(
    onGoBack: () -> Unit,
    onContinueWithoutBlocking: () -> Unit,
) {
    // Swiping the sheet away or tapping outside it only closes it. It is never consent.
    ModalBottomSheet(
        onDismissRequest = onGoBack,
        containerColor = ResetTheme.colors.sheetContainer,
        scrimColor = ResetTheme.colors.scrim,
        shape = ResetShape.BottomSheet,
    ) {
        NotNowSheetContent(onGoBack = onGoBack, onContinueWithoutBlocking = onContinueWithoutBlocking)
    }
}

@Composable
private fun NotNowSheetContent(
    onGoBack: () -> Unit,
    onContinueWithoutBlocking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = ResetTheme.spacing.ritualMargin)
                .padding(bottom = ResetTheme.spacing.xl),
    ) {
        Text(
            text = stringResource(R.string.perm01b_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.perm01b_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = ResetTheme.spacing.sm),
        )
        PrimaryAction(
            text = stringResource(R.string.perm01b_go_back),
            modifier = Modifier.padding(top = ResetTheme.spacing.xl),
            onClick = onGoBack,
        )
        TextButton(
            onClick = onContinueWithoutBlocking,
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.perm01b_continue_without), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@DayNightPreviews
@Composable
private fun DisclosurePreview() {
    ResetTheme { DisclosureScreen(state = DisclosureUiState(), onAction = {}) }
}

@DayNightPreviews
@Composable
private fun NotNowSheetPreview() {
    ResetTheme {
        Box(Modifier.background(ResetTheme.colors.sheetContainer)) {
            NotNowSheetContent(onGoBack = {}, onContinueWithoutBlocking = {})
        }
    }
}
