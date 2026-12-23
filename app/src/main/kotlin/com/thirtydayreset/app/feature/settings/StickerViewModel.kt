package com.thirtydayreset.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.core.data.KeyRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** ST-04. [pairedOn] is null when no key is paired. */
internal data class StickerUiState(
    val pairedOn: LocalDate? = null,
    val location: String? = null,
    val gate: GatePrompt? = null,
    /** False while blocking is off: there is nothing to unlock. */
    val showEmergency: Boolean = true,
)

/** Where re-pairing goes once the key (or no key) allows it. */
internal enum class RePair { STICKER, QR }

internal sealed interface StickerEffect {
    data class StartPairing(
        val how: RePair,
    ) : StickerEffect
}

internal class StickerViewModel(
    private val keys: KeyRepository,
    zone: ZoneId = ZoneId.systemDefault(),
    blockingRuns: StateFlow<Boolean> = MutableStateFlow(true),
) : ViewModel() {
    private val gate = KeyGate<RePair>(keys)
    private val effectChannel = Channel<StickerEffect>(Channel.BUFFERED)
    val effects: Flow<StickerEffect> = effectChannel.receiveAsFlow()

    val state: StateFlow<StickerUiState> =
        combine(keys.observeKey(), gate.prompt, blockingRuns) { key, prompt, runs ->
            StickerUiState(
                pairedOn = key?.let { Instant.ofEpochMilli(it.pairedAt).atZone(zone).toLocalDate() },
                location = key?.locationLabel,
                gate = prompt,
                showEmergency = runs,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StickerUiState(showEmergency = blockingRuns.value))

    fun onSaveLocation(label: String) {
        viewModelScope.launch { keys.setLocationLabel(label) }
    }

    /** Re-pairing replaces the key, so it needs the current key (or the 24-hour path). */
    fun onRePair(how: RePair) {
        viewModelScope.launch {
            if (gate.request(how)) effectChannel.send(StickerEffect.StartPairing(how))
        }
    }

    fun onKeyRead(fingerprintHex: String?) {
        viewModelScope.launch { gate.onRead(fingerprintHex)?.let { effectChannel.send(StickerEffect.StartPairing(it)) } }
    }

    fun onGateCancel() = gate.cancel()
}
