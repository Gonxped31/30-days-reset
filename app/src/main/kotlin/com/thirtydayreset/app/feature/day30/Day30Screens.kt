package com.thirtydayreset.app.feature.day30

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.letters.LetterPreviewCard
import com.thirtydayreset.app.feature.letters.SealedEnvelope
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun Day30Screen(
    state: Day30UiState.Content,
    onOpenLetter: () -> Unit,
    onLater: () -> Unit,
    onSeeDays: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier, containerColor = MaterialTheme.colorScheme.background) { inner ->
        Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = ResetTheme.spacing.contentMaxWidth)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ResetTheme.spacing.screenMargin, vertical = ResetTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (state.step) {
                    Day30Step.ARRIVAL -> Arrival(onOpenLetter, onLater)
                    Day30Step.LETTER -> LetterStep(state, onSeeDays)
                }
            }
        }
    }
}

/** D30-01. */
@Composable
private fun Arrival(
    onOpenLetter: () -> Unit,
    onLater: () -> Unit,
) {
    val envelope = stringResource(R.string.d30_01_envelope_tb)
    Box(modifier = Modifier.padding(top = ResetTheme.spacing.xl).semantics { contentDescription = envelope }) { SealedEnvelope() }
    Text(stringResource(R.string.d30_01_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
    Text(
        stringResource(R.string.d30_01_title),
        style = MaterialTheme.typography.displaySmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        stringResource(R.string.d30_01_line),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Button(onClick = onOpenLetter, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.d30_01_open)) }
    TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.d30_01_later)) }
}

/** D30-02: the full letter, then what the 30 days came to. */
@Composable
private fun LetterStep(
    state: Day30UiState.Content,
    onSeeDays: () -> Unit,
) {
    val written =
        state.writtenOn.format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(LocalConfiguration.current.locales[0]),
        )
    LetterPreviewCard(title = stringResource(R.string.d30_02_written, written), preview = state.body.orEmpty())
    Text(
        stringResource(R.string.d30_02_after, state.daysKept, state.lengthDays),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Button(onClick = onSeeDays, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.d30_02_see_days)) }
}

private fun sample(step: Day30Step) =
    Day30UiState.Content(step, LocalDate.of(2027, 1, 2), "Dear me,\nIt is the first night. Here is why I am doing this.", 26, 30)

@Preview(name = "D30-01 day")
@Composable
private fun ArrivalPreview() {
    ResetTheme(themeMode = ThemeMode.Day) { Day30Screen(sample(Day30Step.ARRIVAL), {}, {}, {}) }
}

@Preview(name = "D30-02 night", heightDp = 900)
@Composable
private fun LetterPreview() {
    ResetTheme(themeMode = ThemeMode.Night) { Day30Screen(sample(Day30Step.LETTER), {}, {}, {}) }
}
