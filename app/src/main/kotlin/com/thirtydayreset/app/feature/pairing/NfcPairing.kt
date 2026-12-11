package com.thirtydayreset.app.feature.pairing

import android.app.Activity
import android.nfc.NfcAdapter
import com.thirtydayreset.unlock.KeyFingerprint
import com.thirtydayreset.unlock.NfcTagKeySource

/** What the pairing screen needs from the phone's NFC. A seam so the view model can be tested with a fake. */
interface NfcPairing {
    /** False on phones without an NFC chip: pairing then goes straight to the QR code. */
    val hasHardware: Boolean

    /** True when NFC is switched on. */
    val isEnabled: Boolean

    /** Suspends until a tag is held to the phone. Null when the read could not start or failed. */
    suspend fun read(): KeyFingerprint?
}

/** [NfcPairing] backed by reader mode in the foreground [activity]. Only the fingerprint leaves this class. */
internal class ActivityNfcPairing(
    private val activity: Activity,
    private val source: NfcTagKeySource = NfcTagKeySource(),
) : NfcPairing {
    override val hasHardware: Boolean get() = NfcAdapter.getDefaultAdapter(activity) != null

    override val isEnabled: Boolean get() = source.isAvailable(activity)

    override suspend fun read(): KeyFingerprint? = source.read(activity)
}
