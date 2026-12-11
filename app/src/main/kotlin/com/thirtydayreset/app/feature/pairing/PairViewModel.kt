package com.thirtydayreset.app.feature.pairing

import androidx.lifecycle.ViewModel
import com.thirtydayreset.core.data.KeyRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** What the sticker prompt is doing right now (ON-05 states). */
enum class PairStatus {
    /** Looking at the NFC hardware. Shows the sticker with no status line. */
    Checking,
    Listening,
    Reading,

    /** The last read failed. The screen keeps listening. */
    ReadFailed,
    NfcOff,
    Paired,
}

data class PairUiState(
    val status: PairStatus = PairStatus.Checking,
    val noStickerSheetVisible: Boolean = false,
)

sealed interface PairEvent {
    /** The person chose a printed code. This screen stays under it, so Back returns here. */
    data object OpenQr : PairEvent

    /** No NFC hardware: the QR screen replaces this one, because there is nothing to come back to. */
    data object ReplaceWithQr : PairEvent

    /** Paired: carry on to "Where is it?". */
    data object OpenWhere : PairEvent
}

/**
 * ON-05. Listens for a tag while the screen is resumed and stores only its fingerprint. The raw tag
 * id never reaches this class: [NfcPairing.read] already returns the SHA-256 fingerprint.
 */
class PairViewModel(
    private val keys: KeyRepository,
    private val autoContinueMillis: Long = AUTO_CONTINUE_MILLIS,
    private val retryMillis: Long = RETRY_MILLIS,
) : ViewModel() {
    private val _state = MutableStateFlow(PairUiState())
    val state: StateFlow<PairUiState> = _state.asStateFlow()

    private val _events = Channel<PairEvent>(Channel.BUFFERED)
    val events: Flow<PairEvent> = _events.receiveAsFlow()

    private var finished = false

    /**
     * Runs while the screen is resumed (the caller cancels it on pause, which also stops reader
     * mode). Returns when NFC is off, after a skip to the QR code, or when pairing is done.
     */
    suspend fun listen(nfc: NfcPairing) {
        if (_state.value.status == PairStatus.Paired) {
            continueAfterDelay()
            return
        }
        if (!nfc.hasHardware) {
            _events.send(PairEvent.ReplaceWithQr)
            return
        }
        while (true) {
            if (!nfc.isEnabled) {
                setStatus(PairStatus.NfcOff)
                return
            }
            if (_state.value.status != PairStatus.ReadFailed) setStatus(PairStatus.Listening)
            val fingerprint = nfc.read()
            if (fingerprint == null) {
                setStatus(PairStatus.ReadFailed)
                delay(retryMillis)
                continue
            }
            setStatus(PairStatus.Reading)
            // A tag that was read is saved even if the screen pauses right now.
            withContext(NonCancellable) {
                keys.pair(fingerprint.kind.toDataKind(), fingerprint.sha256Hex)
            }
            setStatus(PairStatus.Paired)
            continueAfterDelay()
            return
        }
    }

    fun onContinue() {
        if (_state.value.status == PairStatus.Paired) proceed()
    }

    fun onUseQr() {
        _state.update { it.copy(noStickerSheetVisible = false) }
        _events.trySend(PairEvent.OpenQr)
    }

    fun onNoStickerClicked() = _state.update { it.copy(noStickerSheetVisible = true) }

    fun onNoStickerDismissed() = _state.update { it.copy(noStickerSheetVisible = false) }

    private suspend fun continueAfterDelay() {
        delay(autoContinueMillis)
        proceed()
    }

    private fun proceed() {
        if (finished) return
        finished = true
        _events.trySend(PairEvent.OpenWhere)
    }

    private fun setStatus(status: PairStatus) = _state.update { it.copy(status = status) }

    companion object {
        const val AUTO_CONTINUE_MILLIS = 1_200L
        const val RETRY_MILLIS = 1_000L
    }
}
