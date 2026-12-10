package com.thirtydayreset.unlock

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.security.SecureRandom
import java.util.Base64

/**
 * The printable QR key for phones without NFC. The payload is `tdr1:<base64url secret>`, where the
 * secret is 32 random bytes made on this phone. Only its SHA-256 fingerprint is ever stored
 * ([KeyFingerprint]); the secret exists only in the QR code the person prints.
 */
object QrKey {
    private const val PREFIX = "tdr1:"
    private const val SECRET_BYTES = 32
    private val random = SecureRandom()

    fun newPayload(): String {
        val secret = ByteArray(SECRET_BYTES).also(random::nextBytes)
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(secret)
    }

    /** The fingerprint of a scanned or generated payload, or null if it isn't one of ours. */
    fun fingerprintOf(payload: String): KeyFingerprint? {
        if (!payload.startsWith(PREFIX)) return null
        val secret =
            try {
                Base64.getUrlDecoder().decode(payload.removePrefix(PREFIX))
            } catch (_: IllegalArgumentException) {
                return null
            }
        if (secret.size != SECRET_BYTES) return null
        return KeyFingerprint.of(KeyKind.QR_CODE, secret)
    }

    /** A black-on-white square QR bitmap for printing or showing on screen. */
    fun renderBitmap(
        payload: String,
        sizePx: Int,
    ): Bitmap {
        val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2)
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx) { i -> if (matrix.get(i % sizePx, i / sizePx)) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    }
}
