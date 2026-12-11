package com.thirtydayreset.app.feature.pairing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.core.designsystem.ResetTheme

internal sealed interface WhereAction {
    data object Back : WhereAction

    data class ChipSelected(
        val chip: LocationChip,
        val label: String,
    ) : WhereAction

    data class TextChanged(
        val text: String,
    ) : WhereAction

    data object Continue : WhereAction

    data object Skip : WhereAction
}

@Composable
internal fun WhereRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = LocalContext.current.applicationContext as ResetApp
    val viewModel: WhereViewModel =
        viewModel(factory = viewModelFactory { initializer { WhereViewModel(app.graph.data.keys) } })
    val state by viewModel.state.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                WhereEvent.Done -> onDone()
            }
        }
    }
    WhereScreen(
        state = state,
        onAction = { action ->
            when (action) {
                WhereAction.Back -> onBack()
                is WhereAction.ChipSelected -> viewModel.onChipSelected(action.chip, action.label)
                is WhereAction.TextChanged -> viewModel.onTextChanged(action.text)
                WhereAction.Continue -> viewModel.onContinue()
                WhereAction.Skip -> viewModel.onSkip()
            }
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun WhereScreen(
    state: WhereUiState,
    onAction: (WhereAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chips =
        listOf(
            LocationChip.KitchenDrawer to stringResource(R.string.on05b_chip_kitchen_drawer),
            LocationChip.Hallway to stringResource(R.string.on05b_chip_hallway),
            LocationChip.Bookshelf to stringResource(R.string.on05b_chip_bookshelf),
            LocationChip.AnotherRoom to stringResource(R.string.on05b_chip_another_room),
            LocationChip.SomewhereElse to stringResource(R.string.on05b_chip_somewhere_else),
        )
    PairingScaffold(
        onBack = { onAction(WhereAction.Back) },
        modifier = modifier,
        actions = {
            PrimaryAction(
                text = stringResource(R.string.on05b_continue),
                enabled = state.canContinue,
            ) { onAction(WhereAction.Continue) }
            TextButton(
                onClick = { onAction(WhereAction.Skip) },
                modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
            ) {
                Text(stringResource(R.string.on05b_skip), style = MaterialTheme.typography.labelLarge)
            }
        },
    ) {
        Text(
            text = stringResource(R.string.on05b_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = ResetTheme.spacing.xl),
        )
        FlowRow(
            modifier = Modifier.padding(top = ResetTheme.spacing.xl),
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
        ) {
            chips.forEach { (chip, label) ->
                FilterChip(
                    selected = state.selectedChip == chip,
                    onClick = { onAction(WhereAction.ChipSelected(chip, label)) },
                    label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                )
            }
        }
        OutlinedTextField(
            value = state.customText,
            onValueChange = { onAction(WhereAction.TextChanged(it)) },
            modifier = Modifier.fillMaxWidth().padding(top = ResetTheme.spacing.xl),
            label = { Text(stringResource(R.string.on05b_field_label)) },
            placeholder = { Text(stringResource(R.string.on05b_field_placeholder)) },
            supportingText = {
                Text(
                    stringResource(R.string.on05b_counter, state.counter, WhereUiState.MAX_LABEL_LENGTH),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (state.canContinue) onAction(WhereAction.Continue) }),
        )
        Text(
            text = stringResource(R.string.on05b_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = ResetTheme.spacing.xs),
        )
    }
}

@DayNightPreviews
@Composable
private fun WhereEmptyPreview() = WherePreview(WhereUiState())

@DayNightPreviews
@Composable
private fun WhereChipPreview() = WherePreview(WhereUiState(selectedChip = LocationChip.KitchenDrawer, chipLabel = "Kitchen drawer"))

@DayNightPreviews
@Composable
private fun WhereTypedPreview() = WherePreview(WhereUiState(customText = "Top shelf, blue box"))

@Composable
private fun WherePreview(state: WhereUiState) {
    ResetTheme { WhereScreen(state = state, onAction = {}) }
}
