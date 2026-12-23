package com.thirtydayreset.app.feature.letters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingFrame
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun LetterRoute(
    id: Long,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as ResetApp
    val viewModel: LetterViewModel = viewModel(factory = LetterViewModel.factory(app, id))
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        LetterUiState.Loading -> Unit
        LetterUiState.Unavailable -> LaunchedEffect(Unit) { onBack() }
        is LetterUiState.Content -> LetterScreen(current, onBack)
    }
}

/** A readable letter in full, in the D30-02 presentation. */
@Composable
internal fun LetterScreen(
    state: LetterUiState.Content,
    onBack: () -> Unit,
) {
    val written =
        state.writtenOn.format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(LocalConfiguration.current.locales[0]),
        )
    OnboardingFrame(onBack = onBack) {
        LetterPreviewCard(title = stringResource(R.string.lt01_written, written), preview = state.body)
    }
}

@PreviewLightDark
@Composable
private fun LetterScreenPreview() =
    ResetTheme { LetterScreen(LetterUiState.Content(LocalDate.of(2027, 1, 2), "Dear me,\nIt is the first night."), {}) }
