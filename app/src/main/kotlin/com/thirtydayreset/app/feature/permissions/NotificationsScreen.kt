package com.thirtydayreset.app.feature.permissions

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme

/**
 * PERM-03. Asks for POST_NOTIFICATIONS on Android 13 and newer. Allowing and refusing both go on:
 * [onDone] runs after either answer, and straight away on older Android or when already allowed.
 */
@Composable
internal fun NotificationsRoute(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val needsPrompt =
        remember {
            val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            NotificationsStep.shouldAsk(Build.VERSION.SDK_INT, granted)
        }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDone() }
    LaunchedEffect(needsPrompt) {
        if (!needsPrompt) onDone()
    }
    if (!needsPrompt) return

    NotificationsScreen(
        onAllow = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },
        onNotNow = onDone,
        modifier = modifier,
    )
}

@Composable
internal fun NotificationsScreen(
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PermissionsScaffold(
        modifier = modifier,
        actions = {
            PrimaryAction(stringResource(R.string.perm03_allow), onClick = onAllow)
            TextButton(
                onClick = onNotNow,
                modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
            ) {
                Text(stringResource(R.string.perm03_not_now), style = MaterialTheme.typography.labelLarge)
            }
        },
    ) {
        IconTile(Modifier.padding(top = ResetTheme.spacing.xl)) {
            Icon(
                Glyphs.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Text(
            text = stringResource(R.string.perm03_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = ResetTheme.spacing.md),
        )
        Text(
            text = stringResource(R.string.perm03_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = ResetTheme.spacing.sm),
        )
    }
}

@DayNightPreviews
@Composable
private fun NotificationsPreview() {
    ResetTheme { NotificationsScreen(onAllow = {}, onNotNow = {}) }
}
