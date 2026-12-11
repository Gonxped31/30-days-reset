package com.thirtydayreset.app.feature.onboarding.letter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import java.time.Clock
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * Builds the ViewModel that ON-07, ON-08 and ON-09 share. All three screens ask for it from the
 * ON-07 back stack entry, so the same instance (and the same draft) serves all of them.
 */
@Composable
internal fun rememberLetterFlow(
    app: ResetApp,
    letterEntry: NavBackStackEntry,
): LetterFlowViewModel =
    viewModel(
        viewModelStoreOwner = letterEntry,
        factory =
            viewModelFactory {
                initializer {
                    LetterFlowViewModel(
                        savedState = createSavedStateHandle(),
                        reset = app.graph.data.reset,
                        letters = app.graph.data.letters,
                        clock = Clock.systemUTC(),
                        zone = { ZoneId.systemDefault() },
                        greeting = { date ->
                            app.getString(
                                R.string.on07_placeholder,
                                date.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()),
                            )
                        },
                    )
                }
            },
    )

/** ON-07 wired to the shared letter ViewModel. */
@Composable
internal fun WriteLetterRoute(
    viewModel: LetterFlowViewModel,
    onNext: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.writeState.collectAsStateWithLifecycle()
    WriteLetterScreen(
        state = state,
        onBodyChange = viewModel::onBodyChange,
        onStarter = viewModel::onStarter,
        onNext = onNext,
        onBack = onBack,
        modifier = modifier,
    )
}

/** ON-08 wired to the shared letter ViewModel. */
@Composable
internal fun PickLineRoute(
    viewModel: LetterFlowViewModel,
    onUse: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.lineState.collectAsStateWithLifecycle()
    PickLineScreen(
        state = state,
        onSelect = viewModel::onSelectLine,
        onEditLong = viewModel::onEditLongLine,
        onWriteOwn = viewModel::onWriteOwnLine,
        onCustomChange = viewModel::onCustomLineChange,
        onUse = onUse,
        onBack = onBack,
        modifier = modifier,
    )
}

/** ON-09 wired to the shared letter ViewModel. Sealing starts as the screen opens. */
@Composable
internal fun SealRoute(
    viewModel: LetterFlowViewModel,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.sealState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.seal() }
    SealScreen(
        state = state,
        onContinue = onContinue,
        onRetry = viewModel::seal,
        modifier = modifier,
    )
}
