package com.thirtydayreset.core.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Provides the SQLCipher passphrase. A random 32-byte passphrase is generated once, encrypted
 * with an AES-256-GCM key that never leaves the Android Keystore, and stored in
 * noBackupFilesDir. Losing the Keystore key (e.g. app data cleared) means the DB is gone,
 * which is the intended behaviour: letters never leave this device. See ADR-0004.
 *
 * Do not replace with androidx.security EncryptedSharedPreferences (deprecated).
 */
class DatabasePassphrase(
    private val context: Context,
) {
    private val file: File get() = File(context.noBackupFilesDir, "db.passphrase.enc")

    fun getOrCreate(): ByteArray = if (file.exists()) decrypt(file.readBytes()) else create()

    /** Deletes the stored passphrase file and the Keystore wrapping key. The database becomes unreadable. */
    fun delete() {
        file.delete()
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(ALIAS)) keyStore.deleteEntry(ALIAS)
    }

    /** True while either the passphrase file or the Keystore key exists. */
    internal fun isStored(): Boolean {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        return file.exists() || keyStore.containsAlias(ALIAS)
    }

    private fun create(): ByteArray {
        val passphrase = ByteArray(32).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, wrappingKey()) }
        file.writeBytes(cipher.iv + cipher.doFinal(passphrase))
        return passphrase
    }

    private fun decrypt(blob: ByteArray): ByteArray {
        val iv = blob.copyOfRange(0, IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, wrappingKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(blob.copyOfRange(IV_BYTES, blob.size))
    }

    private fun wrappingKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec =
            KeyGenParameterSpec
                .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply { init(spec) }.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "tdr_db_wrapping_key_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}
