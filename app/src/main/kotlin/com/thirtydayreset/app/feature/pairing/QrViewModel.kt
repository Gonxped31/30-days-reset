package com.thirtydayreset.app.feature.pairing

import androidx.lifecycle.ViewModel
import com.thirtydayreset.core.data.KeyRepository
import com.thirtydayreset.unlock.KeyFingerprint
import com.thirtydayreset.unlock.QrKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The QR secret. Its text form hides the value so it can never reach a log or a crash report by accident. */
class QrSecret(
    val payload: String,
) {
    override fun toString(): String = "QrSecret(hidden)"
}

/** Makes and checks QR payloads. A seam so the view model can be tested without Android. */
interface QrCodes {
    fun newPayload(): String

    fun fingerprintOf(payload: String): KeyFingerprint?
}

object UnlockQrCodes : QrCodes {
    override fun newPayload(): String = QrKey.newPayload()

    override fun fingerprintOf(payload: String): KeyFingerprint? = QrKey.fingerprintOf(payload)
}

/** How the optional test scan went. A cancelled or unreadable scan leaves it at [NotTested]. */
enum class QrTestResult { NotTested, Found, WrongCode }

data class QrUiState(
    val noNfcHardware: Boolean = false,
    val test: QrTestResult = QrTestResult.NotTested,
    val scanning: Boolean = false,
    val printFailed: Boolean = false,
)

/**
 * ON-06. Makes the code, stores only its fingerprint (as [com.thirtydayreset.unlock.KeyKind.QR_CODE])
 * and keeps the secret in memory for this screen only. Leaving the screen drops it: it is shown at
 * pairing time and never again.
 */
class QrViewModel(
    private val keys: KeyRepository,
    noNfcHardware: Boolean,
    private val codes: QrCodes = UnlockQrCodes,
) : ViewModel() {
    val secret = QrSecret(codes.newPayload())

    private val _state = MutableStateFlow(QrUiState(noNfcHardware = noNfcHardware))
    val state: StateFlow<QrUiState> = _state.asStateFlow()

    private var paired = false

    /** Saves the fingerprint of the code on screen. Safe to call again: it pairs once. */
    suspend fun ensurePaired() {
        if (paired) return
        val fingerprint = codes.fingerprintOf(secret.payload) ?: return
        keys.pair(fingerprint.kind.toDataKind(), fingerprint.sha256Hex)
        paired = true
    }

    /** Runs one test scan. [scan] returns the scanned code's fingerprint, or null if cancelled or unreadable. */
    suspend fun onTestScan(scan: suspend () -> KeyFingerprint?) {
        if (_state.value.scanning) return
        ensurePaired()
        _state.update { it.copy(scanning = true) }
        val scanned =
            try {
                scan()
            } finally {
                _state.update { it.copy(scanning = false) }
            }
        val result =
            when {
                scanned == null -> QrTestResult.NotTested
                keys.matches(scanned.sha256Hex) -> QrTestResult.Found
                else -> QrTestResult.WrongCode
            }
        _state.update { it.copy(test = result) }
    }

    fun onPrintFailed() = _state.update { it.copy(printFailed = true) }

    fun onPrintStarted() = _state.update { it.copy(printFailed = false) }
}
