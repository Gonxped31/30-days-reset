package com.thirtydayreset.app.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun BlockedAppsRoute(
    viewModel: BlockedAppsViewModel,
    onEmergency: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeyGateEffect(state.gate, viewModel::onKeyRead)
    BlockedAppsScreen(
        state = state,
        onAdd = viewModel::onAdd,
        onRemove = viewModel::onRemove,
        onGateCancel = viewModel::onGateCancel,
        onEmergency = {
            viewModel.onGateCancel()
            onEmergency()
        },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun BlockedAppsScreen(
    state: BlockedAppsUiState,
    onAdd: (InstalledApp) -> Unit,
    onRemove: (InstalledApp) -> Unit,
    onGateCancel: () -> Unit,
    onEmergency: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SettingsTopBar(stringResource(R.string.st03_title), onBack) },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = ResetTheme.spacing.contentMaxWidth).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = ResetTheme.spacing.screenMargin),
                verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xxs),
            ) {
                item { InfoBanner(stringResource(R.string.st03_banner), Glyphs.Lock) }
                if (state.loading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(ResetTheme.spacing.xl), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                if (state.blocked.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.st03_section_blocked)) }
                    items(state.blocked, key = { "b:" + it.packageName }) { AppRow(it, blocked = true) { onRemove(it) } }
                }
                if (state.notBlocked.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.st03_section_not_blocked)) }
                    items(state.notBlocked, key = { "n:" + it.packageName }) { AppRow(it, blocked = false) { onAdd(it) } }
                }
            }
        }
    }
    val gate = state.gate
    if (gate != null) {
        KeyGateSheet(
            title = stringResource(R.string.st03_gate_title, state.gateApp.orEmpty()),
            body =
                gate.location?.let { stringResource(R.string.st03_gate_body, it) }
                    ?: stringResource(R.string.st03_gate_body_no_location),
            wrong = gate.wrong,
            onCancel = onGateCancel,
            onEmergency = onEmergency.takeIf { state.showEmergency },
        )
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    blocked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(value = blocked, role = Role.Switch, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
    ) {
        AppIcon(app.packageName)
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = blocked, onCheckedChange = null)
    }
}

@Composable
private fun AppIcon(packageName: String) {
    val context = LocalContext.current
    val inspecting = LocalInspectionMode.current
    val icon by produceState<ImageBitmap?>(null, packageName) {
        if (!inspecting) {
            value =
                withContext(Dispatchers.IO) {
                    try {
                        context.packageManager
                            .getApplicationIcon(packageName)
                            .toBitmap(96, 96)
                            .asImageBitmap()
                    } catch (_: Exception) {
                        null // not installed any more: the row stays without an icon
                    }
                }
        }
    }
    val shown = icon
    if (shown != null) {
        Image(bitmap = shown, contentDescription = null, modifier = Modifier.size(40.dp))
    } else {
        Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small))
    }
}

private val SampleBlocked = listOf(InstalledApp("a", "Instagram"), InstalledApp("b", "Reddit"))
private val SampleOthers = listOf(InstalledApp("c", "Calculator"), InstalledApp("d", "Maps"))

@PreviewLightDark
@Composable
private fun BlockedAppsListPreview() {
    ResetTheme {
        Surface {
            BlockedAppsScreen(
                BlockedAppsUiState(loading = false, blocked = SampleBlocked, notBlocked = SampleOthers),
                {},
                {},
                {},
                {},
                {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun BlockedAppsLoadingPreview() {
    ResetTheme { Surface { BlockedAppsScreen(BlockedAppsUiState(), {}, {}, {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun BlockedAppsGatePreview() {
    ResetTheme {
        Surface {
            KeyGateContent(
                title = stringResource(R.string.st03_gate_title, "Instagram"),
                body = stringResource(R.string.st03_gate_body, "kitchen drawer"),
                wrong = false,
                onCancel = {},
                onEmergency = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun BlockedAppsGateNoAccessPreview() =
    ResetTheme { Surface { KeyGateContent("Tap your sticker to remove Reddit", null, wrong = false, onCancel = {}, onEmergency = null) } }
