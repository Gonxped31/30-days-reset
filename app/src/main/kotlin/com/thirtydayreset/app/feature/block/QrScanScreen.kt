package com.thirtydayreset.app.feature.block

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme

/**
 * BL-03. The camera view itself is the Google code scanner, opened by [BlockRoute]. This is the page
 * behind it: what to scan, a wrong-code message, and a way to try again or leave.
 */
@Composable
fun QrScanScreen(
    state: BlockUiState.QrScan,
    onEvent: (BlockEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    val location = state.location
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = spacing.contentMaxWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.ritualMargin, vertical = spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    IconButton(onClick = { onEvent(BlockEvent.CloseScan) }, modifier = Modifier.heightIn(min = spacing.minTouchTarget)) {
                        Icon(imageVector = Glyphs.Close, contentDescription = stringResource(R.string.bl03_close))
                    }
                    Text(
                        text = stringResource(R.string.bl03_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                Text(
                    text =
                        if (location != null) {
                            stringResource(R.string.bl03_body, location)
                        } else {
                            stringResource(R.string.bl03_body_no_location)
                        },
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (state.wrongCode) {
                    Text(
                        text = stringResource(R.string.bl03_wrong_code),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Button(
                    onClick = { onEvent(BlockEvent.ScanCode) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = spacing.buttonHeight),
                ) {
                    Text(stringResource(R.string.bl01_scan_code))
                }
                FilledTonalButton(
                    onClick = { onEvent(BlockEvent.BackToHome) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = spacing.buttonHeight),
                ) {
                    Text(stringResource(R.string.bl01_back_home))
                }
            }
        }
    }
}

@Preview(name = "Day", showBackground = true, widthDp = 390, heightDp = 640)
@Preview(name = "Night", showBackground = true, widthDp = 390, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_YES)
private annotation class QrDayAndNight

@QrDayAndNight
@Composable
private fun QrScanPreview() {
    ResetTheme { QrScanScreen(BlockUiState.QrScan("kitchen drawer", wrongCode = false, scanRequest = 1), onEvent = {}) }
}

@QrDayAndNight
@Composable
private fun QrScanWrongCodePreview() {
    ResetTheme { QrScanScreen(BlockUiState.QrScan(null, wrongCode = true, scanRequest = 2), onEvent = {}) }
}
