package com.thirtydayreset.app.feature.day30

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.friends.PrivacyRule
import com.thirtydayreset.app.feature.settings.SettingsScaffold
import com.thirtydayreset.core.data.DayState
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode
import java.time.LocalDate

/** D30-03. [onShare] and [onSave] get the chosen format. */
@Composable
internal fun RecapScreen(
    data: RecapData,
    snackbarHostState: SnackbarHostState,
    canSave: Boolean,
    onShare: (RecapFormat) -> Unit,
    onSave: (RecapFormat) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var format by remember { mutableStateOf(RecapFormat.STORY) }
    SettingsScaffold(
        title = stringResource(R.string.d30_03_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val options = listOf(RecapFormat.STORY to R.string.d30_03_story, RecapFormat.SQUARE to R.string.d30_03_square)
            options.forEachIndexed { index, (option, label) ->
                SegmentedButton(
                    selected = format == option,
                    onClick = { format = option },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                ) { Text(stringResource(label)) }
            }
        }
        if (format == RecapFormat.SQUARE) {
            Text(
                stringResource(R.string.d30_03_square_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RecapPreview(data, format)
        Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { onShare(format) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.d30_03_share))
            }
            if (canSave) {
                OutlinedButton(onClick = { onSave(format) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.d30_03_save))
                }
            }
        }
        PrivacyRule(text = stringResource(R.string.d30_03_footnote))
    }
}

/** The card exactly as it will be exported, scaled down. Always night colours. */
@Composable
private fun RecapPreview(
    data: RecapData,
    format: RecapFormat,
) {
    val context = LocalContext.current
    val renderer = remember(data) { RecapRenderer(context, RecapRenderer.strings(context, data)) }
    val description =
        stringResource(
            R.string.d30_03_card_tb,
            data.daysKept,
            data.lengthDays,
            data.start.toString(),
            data.end.toString(),
        )
    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(format.width.toFloat() / format.height)
                .clip(RoundedCornerShape(20.dp))
                .semantics { contentDescription = description },
    ) {
        val scale = size.width / format.width
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            native.scale(scale, scale)
            renderer.draw(native, data, format)
            native.restore()
        }
    }
}

private fun sampleData() =
    RecapData(
        LocalDate.of(2027, 1, 2),
        LocalDate.of(2027, 1, 31),
        26,
        30,
        List(30) { if (it in setOf(3, 11, 19, 22)) DayState.MISSED else DayState.KEPT },
    )

@androidx.compose.ui.tooling.preview.Preview(name = "D30-03", heightDp = 1300)
@Composable
private fun RecapPreviewScreen() {
    ResetTheme(themeMode = ThemeMode.Day) { RecapScreen(sampleData(), SnackbarHostState(), true, {}, {}, {}) }
}
