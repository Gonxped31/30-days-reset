package com.thirtydayreset.app.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.thirtydayreset.app.R
import com.thirtydayreset.core.designsystem.ResetTheme

/** ST-09. Static copy; the button opens the hosted privacy policy. */
@Composable
internal fun PrivacyScreen(
    onReadPolicy: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsScaffold(title = stringResource(R.string.st01_privacy_title), onBack = onBack, modifier = modifier) {
        Text(
            text = stringResource(R.string.st09_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        InfoCard(stringResource(R.string.st09_phone_title), stringResource(R.string.st09_phone_body))
        InfoCard(stringResource(R.string.st09_server_title), stringResource(R.string.st09_server_body))
        InfoCard(stringResource(R.string.st09_never_title), stringResource(R.string.st09_never_body))
        InfoCard(stringResource(R.string.st09_access_title), stringResource(R.string.st09_access_body))
        FilledTonalButton(onClick = onReadPolicy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.st09_read))
        }
    }
}

@PreviewLightDark
@Composable
private fun PrivacyPreview() {
    ResetTheme { Surface { PrivacyScreen({}, {}) } }
}
