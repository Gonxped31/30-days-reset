package com.thirtydayreset.unlock

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Reads the UID of an NTAG213 (or any NFC-A tag) with reader mode. Pairing and unlocking
 * both use this; pairing stores the fingerprint, unlocking compares against it.
 * Note: tag UIDs can be cloned with special hardware. Accepted for v1 (ADR-0003).
 */
class NfcTagKeySource : UnlockKeySource {
    override val kind = KeyKind.NFC_TAG

    override fun isAvailable(context: Context): Boolean = NfcAdapter.getDefaultAdapter(context)?.isEnabled == true

    override suspend fun read(activity: Activity): KeyFingerprint? {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return null
        return suspendCancellableCoroutine { cont ->
            val flags =
                NfcAdapter.FLAG_READER_NFC_A or
                    NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or
                    NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS
            adapter.enableReaderMode(
                activity,
                { tag ->
                    adapter.disableReaderMode(activity)
                    if (cont.isActive) cont.resume(KeyFingerprint.of(KeyKind.NFC_TAG, tag.id))
                },
                flags,
                null,
            )
            cont.invokeOnCancellation { activity.runOnUiThread { adapter.disableReaderMode(activity) } }
        }
    }
}
