package com.thirtydayreset.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.thirtydayreset.app.R
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.core.data.KeyRepository
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.unlock.NfcTagKeySource
import com.thirtydayreset.unlock.QrKeySource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the sheet needs to draw and what the effect needs to read. [id] changes for every new request
 * and [attempt] after each wrong key, so the reader restarts. Holds no fingerprint.
 */
internal data class GatePrompt(
    val id: Int,
    val attempt: Int,
    val kind: KeyKind,
    val location: String?,
    val wrong: Boolean,
)

/**
 * Asks for the paired key before a risky change (docs/product-spec.md, Settings): raising the unlock
 * length, removing a blocked app, re-pairing. With no key paired there is nothing to prove, so the
 * action runs at once. The fingerprint only passes through [onRead] and is compared, never kept.
 */
internal class KeyGate<A : Any>(
    private val keys: KeyRepository,
) {
    private class Pending<A>(
        val action: A,
        val prompt: GatePrompt,
    )

    private val pending = MutableStateFlow<Pending<A>?>(null)
    private val promptFlow = MutableStateFlow<GatePrompt?>(null)
    private var nextId = 1

    val prompt: StateFlow<GatePrompt?> = promptFlow.asStateFlow()

    /** Returns true when the caller may run [action] now (no key is paired). Otherwise opens the sheet. */
    suspend fun request(action: A): Boolean {
        val key = keys.getKey() ?: return true
        val next = GatePrompt(nextId++, 0, key.kind, key.locationLabel, wrong = false)
        pending.value = Pending(action, next)
        promptFlow.value = next
        return false
    }

    fun cancel() {
        pending.value = null
        promptFlow.value = null
    }

    /** [fingerprintHex] is null when the person cancelled. Returns the action to run when the key matched. */
    suspend fun onRead(fingerprintHex: String?): A? {
        val current = pending.value ?: return null
        if (fingerprintHex == null) {
            cancel()
            return null
        }
        if (keys.matches(fingerprintHex)) {
            cancel()
            return current.action
        }
        val retry = current.prompt.copy(attempt = current.prompt.attempt + 1, wrong = true)
        pending.value = Pending(current.action, retry)
        promptFlow.value = retry
        return null
    }
}

/** Waits for the key while [prompt] is shown, then reports its fingerprint (or null if cancelled). */
@Composable
internal fun KeyGateEffect(
    prompt: GatePrompt?,
    onRead: (fingerprintHex: String?) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(prompt?.id, prompt?.attempt) {
        val request = prompt ?: return@LaunchedEffect
        val activity = context.findActivity()
        val fingerprint =
            if (activity == null) {
                null
            } else if (request.kind == KeyKind.QR_CODE) {
                QrKeySource().read(activity)
            } else {
                NfcTagKeySource().read(activity)
            }
        onRead(fingerprint?.sha256Hex)
    }
}

/** The sticker prompt, as a bottom sheet. [body] and [title] come from the screen that asked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KeyGateSheet(
    title: String,
    body: String?,
    wrong: Boolean,
    onCancel: () -> Unit,
    onEmergency: (() -> Unit)?,
) {
    ModalBottomSheet(
        onDismissRequest = onCancel,
        containerColor = ResetTheme.colors.sheetContainer,
    ) {
        KeyGateContent(title, body, wrong, onCancel, onEmergency)
    }
}

@Composable
internal fun KeyGateContent(
    title: String,
    body: String?,
    wrong: Boolean,
    onCancel: () -> Unit,
    onEmergency: (() -> Unit)?,
) {
    val spacing = ResetTheme.spacing
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.xl, vertical = spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        StickerBadge()
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = stringResource(if (wrong) R.string.st_gate_wrong else R.string.st_gate_status),
            style = MaterialTheme.typography.labelLarge,
            color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (onEmergency != null) {
            TextButton(onClick = onEmergency) { Text(stringResource(R.string.st_gate_emergency)) }
        }
        TextButton(onClick = onCancel) { Text(stringResource(R.string.st_cancel)) }
    }
}
