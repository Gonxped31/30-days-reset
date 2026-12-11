package com.thirtydayreset.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.core.data.KeyRepository
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.UnlockWindow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** ST-02. [gate] is set while a longer length waits for a sticker tap. */
internal data class UnlockDurationUiState(
    val options: List<Int> = UnlockWindow.ALLOWED_MINUTES,
    val selectedMinutes: Int = UnlockWindow.DEFAULT_MINUTES,
    val gate: GatePrompt? = null,
)

internal class UnlockDurationViewModel(
    private val reset: ResetRepository,
    keys: KeyRepository,
) : ViewModel() {
    private val gate = KeyGate<Int>(keys)

    val state: StateFlow<UnlockDurationUiState> =
        combine(reset.observePlan().map { it?.unlockMinutes ?: UnlockWindow.DEFAULT_MINUTES }, gate.prompt) { minutes, prompt ->
            UnlockDurationUiState(selectedMinutes = minutes, gate = prompt)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UnlockDurationUiState())

    /** Shorter or equal applies at once. Longer needs the key, so it can't be raised on impulse. */
    fun onSelect(minutes: Int) {
        if (minutes !in UnlockWindow.ALLOWED_MINUTES) return
        viewModelScope.launch {
            val current = reset.getPlan()?.unlockMinutes ?: UnlockWindow.DEFAULT_MINUTES
            if (minutes == current) return@launch
            if (minutes < current || gate.request(minutes)) reset.setUnlockMinutes(minutes)
        }
    }

    fun onKeyRead(fingerprintHex: String?) {
        viewModelScope.launch { gate.onRead(fingerprintHex)?.let { reset.setUnlockMinutes(it) } }
    }

    fun onGateCancel() = gate.cancel()
}
