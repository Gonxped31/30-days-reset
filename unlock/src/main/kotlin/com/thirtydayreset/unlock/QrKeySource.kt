package com.thirtydayreset.unlock

import android.app.Activity
import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.tasks.await

/**
 * QR fallback for phones without NFC. Pairing shows a code from [QrKey.newPayload]; unlocking scans
 * it with the Google code scanner, which needs no CAMERA permission in our manifest.
 */
class QrKeySource : UnlockKeySource {
    override val kind = KeyKind.QR_CODE

    override fun isAvailable(context: Context): Boolean = true

    /** Returns the fingerprint of a scanned code of ours, or null if cancelled, unreadable or not our code. */
    override suspend fun read(activity: Activity): KeyFingerprint? {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        val barcode =
            try {
                GmsBarcodeScanning.getClient(activity, options).startScan().await()
            } catch (_: Exception) {
                return null // cancelled, scanner unavailable or failed: the screen offers to try again
            }
        return barcode.rawValue?.let(QrKey::fingerprintOf)
    }
}
