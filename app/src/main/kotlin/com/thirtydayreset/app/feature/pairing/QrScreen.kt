package com.thirtydayreset.app.feature.pairing

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.unlock.QrKey
import com.thirtydayreset.unlock.QrKeySource
import kotlinx.coroutines.launch

internal sealed interface QrAction {
    data object Back : QrAction

    data object Print : QrAction

    data object Test : QrAction

    data object SkipTest : QrAction

    data object Continue : QrAction
}

@Composable
internal fun QrRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as ResetApp
    val viewModel: QrViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer {
                        val hasNfc = android.nfc.NfcAdapter.getDefaultAdapter(app) != null
                        QrViewModel(app.graph.data.keys, noNfcHardware = !hasNfc)
                    }
                },
        )
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val paperColor = ResetTheme.colors.letterPaper.toArgb()
    val inkColor = ResetTheme.colors.onLetterPaper.toArgb()
    val image =
        remember(viewModel, paperColor, inkColor) {
            QrKey
                .renderBitmap(viewModel.secret.payload, QR_PIXELS)
                .recolored(ink = inkColor, paper = paperColor)
                .asImageBitmap()
        }
    val printName = stringResource(R.string.on06_print_job)
    val caption = stringResource(R.string.on06_caption)

    LaunchedEffect(viewModel) { viewModel.ensurePaired() }

    QrScreen(
        state = state,
        qrImage = image,
        onAction = { action ->
            when (action) {
                QrAction.Back -> onBack()
                QrAction.Print -> {
                    if (QrPrinter.print(context, viewModel.secret, printName, caption)) {
                        viewModel.onPrintStarted()
                    } else {
                        viewModel.onPrintFailed()
                    }
                }
                QrAction.Test ->
                    scope.launch {
                        val source = QrKeySource()
                        viewModel.onTestScan { source.read(context.findActivity()) }
                    }
                QrAction.SkipTest, QrAction.Continue ->
                    scope.launch {
                        viewModel.ensurePaired()
                        onDone()
                    }
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun QrScreen(
    state: QrUiState,
    qrImage: ImageBitmap?,
    onAction: (QrAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val found = state.test == QrTestResult.Found
    PairingScaffold(
        onBack = { onAction(QrAction.Back) },
        modifier = modifier,
        actions = {
            if (found) {
                PrimaryAction(stringResource(R.string.on06_continue)) { onAction(QrAction.Continue) }
            } else {
                PrimaryAction(stringResource(R.string.on06_print)) { onAction(QrAction.Print) }
                FilledTonalButton(
                    onClick = { onAction(QrAction.Test) },
                    enabled = !state.scanning,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = ResetTheme.spacing.buttonHeight)
                            .padding(top = ResetTheme.spacing.xs),
                ) {
                    Text(stringResource(R.string.on06_test), style = MaterialTheme.typography.labelLarge)
                }
                TextButton(
                    onClick = { onAction(QrAction.SkipTest) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
                ) {
                    Text(stringResource(R.string.on06_skip_test), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    ) {
        Text(
            text = stringResource(if (found) R.string.on06_found_title else R.string.on06_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = ResetTheme.spacing.md),
        )
        if (state.noNfcHardware && !found) {
            Text(
                text = stringResource(R.string.on06_intro_no_nfc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(top = ResetTheme.spacing.xs),
            )
        }
        Text(
            text = stringResource(if (found) R.string.on06_found_body else R.string.on06_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = ResetTheme.spacing.sm),
        )
        if (qrImage != null) QrCard(qrImage, Modifier.padding(top = ResetTheme.spacing.xl))
        Row(
            modifier = Modifier.padding(top = ResetTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                PairingIcons.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.on06_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val message =
            when {
                state.test == QrTestResult.WrongCode -> R.string.on06_wrong_code
                state.printFailed -> R.string.on06_print_failed
                else -> null
            }
        if (message != null) {
            Row(
                modifier =
                    Modifier
                        .padding(top = ResetTheme.spacing.md)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    PairingIcons.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(message),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Spacer(Modifier.size(ResetTheme.spacing.md))
    }
}

/** The code on a cream paper card with pine modules, as in the design. */
@Composable
private fun QrCard(
    image: ImageBitmap,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(ResetTheme.colors.letterPaper, ResetShape.Card)
                .padding(ResetTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            bitmap = image,
            contentDescription = stringResource(R.string.on06_caption),
            filterQuality = FilterQuality.None,
            modifier = Modifier.size(220.dp),
        )
        Text(
            text = stringResource(R.string.on06_caption),
            style = MaterialTheme.typography.labelMedium,
            color = ResetTheme.colors.onLetterPaper,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = ResetTheme.spacing.sm),
        )
    }
}

/** Swaps the black and white of a QR bitmap for the paper and ink colors. */
private fun Bitmap.recolored(
    ink: Int,
    paper: Int,
): Bitmap {
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    for (i in pixels.indices) pixels[i] = if (pixels[i] == android.graphics.Color.BLACK) ink else paper
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private const val QR_PIXELS = 600

@DayNightPreviews
@Composable
private fun QrPreview() = QrPreviewFrame(QrUiState())

@DayNightPreviews
@Composable
private fun QrNoNfcPreview() = QrPreviewFrame(QrUiState(noNfcHardware = true))

@DayNightPreviews
@Composable
private fun QrFoundPreview() = QrPreviewFrame(QrUiState(test = QrTestResult.Found))

@DayNightPreviews
@Composable
private fun QrWrongCodePreview() = QrPreviewFrame(QrUiState(test = QrTestResult.WrongCode))

@Composable
private fun QrPreviewFrame(state: QrUiState) {
    ResetTheme {
        val paper = ResetTheme.colors.letterPaper.toArgb()
        val ink = ResetTheme.colors.onLetterPaper.toArgb()
        val image =
            remember(paper, ink) {
                QrKey.renderBitmap("tdr1:preview-only", 300).recolored(ink = ink, paper = paper).asImageBitmap()
            }
        QrScreen(state = state, qrImage = image, onAction = {})
    }
}
