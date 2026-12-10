package com.thirtydayreset.unlock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrKeyTest {
    @Test
    fun `a new payload has our prefix and a fingerprint`() {
        val payload = QrKey.newPayload()
        assertTrue(payload.startsWith("tdr1:"))
        assertNotNull(QrKey.fingerprintOf(payload))
    }

    @Test
    fun `the same payload always gives the same fingerprint, different payloads differ`() {
        val a = QrKey.newPayload()
        assertEquals(QrKey.fingerprintOf(a), QrKey.fingerprintOf(a))
        assertNotEquals(QrKey.fingerprintOf(a), QrKey.fingerprintOf(QrKey.newPayload()))
    }

    @Test
    fun `the fingerprint says QR and is a 64 character hex string`() {
        val fp = QrKey.fingerprintOf(QrKey.newPayload())!!
        assertEquals(KeyKind.QR_CODE, fp.kind)
        assertEquals(64, fp.sha256Hex.length)
    }

    @Test
    fun `other codes are rejected`() {
        assertNull(QrKey.fingerprintOf("https://example.com"))
        assertNull(QrKey.fingerprintOf("tdr1:"))
        assertNull(QrKey.fingerprintOf("tdr1:not base64 !!"))
        assertNull(QrKey.fingerprintOf("tdr1:" + "AAAA"))
    }

    @Test
    fun `an NFC fingerprint of the same bytes differs from a QR one`() {
        val raw = ByteArray(32) { it.toByte() }
        assertNotEquals(KeyFingerprint.of(KeyKind.NFC_TAG, raw).sha256Hex, KeyFingerprint.of(KeyKind.QR_CODE, raw).sha256Hex)
    }
}
