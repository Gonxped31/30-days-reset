package com.thirtydayreset.unlock

import android.app.Activity
import android.content.Context
import java.security.MessageDigest

enum class KeyKind { NFC_TAG, QR_CODE }

/**
 * What we store for a paired key: a SHA-256 of the raw tag UID / QR secret. The raw value is
 * never persisted, logged, or sent anywhere. Stored only in the encrypted on-device DB.
 */
data class KeyFingerprint(
    val kind: KeyKind,
    val sha256Hex: String,
) {
    companion object {
        private const val DOMAIN = "thirtydayreset.unlock.v1:"

        fun of(
            kind: KeyKind,
            raw: ByteArray,
        ): KeyFingerprint {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update((DOMAIN + kind.name).toByteArray())
            digest.update(raw)
            return KeyFingerprint(kind, digest.digest().joinToString("") { "%02x".format(it) })
        }
    }
}

/** One way of presenting the physical key. :app picks NFC when available, else QR. */
interface UnlockKeySource {
    val kind: KeyKind

    fun isAvailable(context: Context): Boolean

    /**
     * Suspends until the user presents a key, then returns its fingerprint, or null if
     * cancelled. [activity] must be resumed (NFC reader mode only works in the foreground).
     */
    suspend fun read(activity: Activity): KeyFingerprint?
}
