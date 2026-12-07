package com.thirtydayreset.unlock

import android.app.Activity
import android.content.Context

/**
 * QR fallback for phones without NFC. Pairing generates a random 32-byte secret, renders it
 * as a QR code (zxing) for the user to print and hide; unlocking scans it with the Google
 * code scanner (GmsBarcodeScanning), which needs no CAMERA permission in our manifest.
 */
class QrKeySource : UnlockKeySource {
    override val kind = KeyKind.QR_CODE

    override fun isAvailable(context: Context): Boolean = true

    override suspend fun read(activity: Activity): KeyFingerprint? {
        // TODO(M1): GmsBarcodeScanning.getClient(activity, options QR only).startScan().await()
        //  -> decode payload "tdr1:<base64url secret>" -> KeyFingerprint.of(QR_CODE, secret)
        throw NotImplementedError("QR unlock not implemented yet")
    }
}
