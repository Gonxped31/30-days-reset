package com.thirtydayreset.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.thirtydayreset.app.R
import com.thirtydayreset.core.designsystem.ResetTheme

/** ST-07. Static: it only explains where data lives and leads to ST-08. */
@Composable
internal fun AccountScreen(
    onDelete: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsScaffold(title = stringResource(R.string.st07_title), onBack = onBack, modifier = modifier) {
        InfoCard(stringResource(R.string.st07_phone_title), stringResource(R.string.st07_phone_body))
        InfoCard(stringResource(R.string.st07_server_title), stringResource(R.string.st07_server_body))
        // TODO(M2): Export my letters (PDF or text through the share sheet) and "Your groups" (opens Friends).
        SettingsRow(stringResource(R.string.st07_export_title), null)
        SettingsRow(
            title = stringResource(R.string.st07_delete_title),
            supporting = null,
            onClick = onDelete,
            trailing = { Icon(SettingsIcons.ChevronRight, contentDescription = null) },
        )
    }
}

@Composable
internal fun InfoCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    SettingsCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xxs)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@PreviewLightDark
@Composable
private fun AccountPreview() {
    ResetTheme { Surface { AccountScreen({}, {}) } }
}
