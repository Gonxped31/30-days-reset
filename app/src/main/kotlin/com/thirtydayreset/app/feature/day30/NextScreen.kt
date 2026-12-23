package com.thirtydayreset.app.feature.day30

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.onboarding.ui.DayNightPreviews
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingFrame
import com.thirtydayreset.app.feature.onboarding.ui.PrimaryAction
import com.thirtydayreset.app.feature.onboarding.ui.ScreenTitle
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

/** D30-04. */
@Composable
internal fun NextScreen(
    state: NextUiState.Content,
    selected: NextChoice?,
    onSelect: (NextChoice) -> Unit,
    onContinue: (NextChoice) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    OnboardingFrame(
        modifier = modifier,
        onBack = onBack,
        bottomBar = {
            PrimaryAction(
                text = stringResource(R.string.d30_04_continue),
                onClick = { selected?.let(onContinue) },
                enabled = selected != null,
            )
        },
    ) {
        ScreenTitle(text = stringResource(R.string.d30_04_title))
        Text(
            text = stringResource(R.string.d30_04_body, state.daysKept, state.lengthDays),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.xs),
        )
        Column(
            modifier = Modifier.padding(vertical = spacing.md).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            NextChoice.entries.forEach { choice ->
                ChoiceCard(choice, selected = choice == selected, onSelect = { onSelect(choice) })
            }
        }
    }
}

@Composable
private fun ChoiceCard(
    choice: NextChoice,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val (label, body) =
        when (choice) {
            NextChoice.NEW_RESET -> R.string.d30_04_new_reset to R.string.d30_04_new_reset_body
            NextChoice.KEEP_BLOCKING -> R.string.d30_04_keep_blocking to R.string.d30_04_keep_blocking_body
            NextChoice.BREAK -> R.string.d30_04_break to R.string.d30_04_break_body
        }
    Surface(
        shape = ResetShape.Card,
        color = ResetTheme.colors.paperCard,
        shadowElevation = 1.dp,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                    .heightIn(min = 60.dp)
                    .padding(ResetTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
        ) {
            RadioButton(selected = selected, onClick = null)
            Column {
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@DayNightPreviews
@Composable
private fun NextPreview() = ResetTheme { NextScreen(NextUiState.Content(26, 30), null, {}, {}, {}) }

@DayNightPreviews
@Composable
private fun NextSelectedPreview() = ResetTheme { NextScreen(NextUiState.Content(26, 30), NextChoice.KEEP_BLOCKING, {}, {}, {}) }
