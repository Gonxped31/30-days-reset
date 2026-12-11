package com.thirtydayreset.app.feature.pairing

import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.unlock.KeyFingerprint
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.thirtydayreset.unlock.KeyKind as UnlockKeyKind

/** Deterministic stand-in for the QR code maker: the "secret" is just the text after the prefix. */
private class FakeQrCodes(
    private val payload: String,
) : QrCodes {
    override fun newPayload(): String = payload

    override fun fingerprintOf(payload: String): KeyFingerprint? =
        payload.takeIf { it.startsWith("tdr1:") }?.let { KeyFingerprint.of(UnlockKeyKind.QR_CODE, it.toByteArray()) }
}

class QrViewModelTest {
    private val keys = FakeKeyRepository()
    private val codes = FakeQrCodes("tdr1:secret-a")
    private val viewModel = QrViewModel(keys, noNfcHardware = false, codes = codes)

    @Test
    fun `pairing stores the fingerprint of the code, never the secret`() =
        runTest {
            viewModel.ensurePaired()
            val key = keys.getKey()
            assertEquals(KeyKind.QR_CODE, key?.kind)
            assertEquals(codes.fingerprintOf("tdr1:secret-a")?.sha256Hex, key?.fingerprintSha256)
            assertFalse(key.toString().contains("secret-a"))
        }

    @Test
    fun `the secret hides itself in its text form`() {
        assertEquals("QrSecret(hidden)", viewModel.secret.toString())
        assertFalse(
            viewModel.state.value
                .toString()
                .contains("secret-a"),
        )
    }

    @Test
    fun `scanning the same code finds it`() =
        runTest {
            viewModel.onTestScan { codes.fingerprintOf("tdr1:secret-a") }
            assertEquals(QrTestResult.Found, viewModel.state.value.test)
            assertFalse(viewModel.state.value.scanning)
        }

    @Test
    fun `scanning a different code of ours says wrong code`() =
        runTest {
            viewModel.onTestScan { codes.fingerprintOf("tdr1:secret-b") }
            assertEquals(QrTestResult.WrongCode, viewModel.state.value.test)
        }

    @Test
    fun `a cancelled scan says nothing`() =
        runTest {
            viewModel.onTestScan { null }
            assertEquals(QrTestResult.NotTested, viewModel.state.value.test)
            assertFalse(viewModel.state.value.scanning)
        }

    @Test
    fun `a later good scan replaces an earlier wrong one`() =
        runTest {
            viewModel.onTestScan { codes.fingerprintOf("tdr1:secret-b") }
            viewModel.onTestScan { codes.fingerprintOf("tdr1:secret-a") }
            assertEquals(QrTestResult.Found, viewModel.state.value.test)
        }

    @Test
    fun `the no-NFC intro is shown only on phones without NFC`() {
        assertFalse(viewModel.state.value.noNfcHardware)
        assertTrue(QrViewModel(keys, noNfcHardware = true, codes = codes).state.value.noNfcHardware)
    }

    @Test
    fun `the print error clears when printing opens`() {
        viewModel.onPrintFailed()
        assertTrue(viewModel.state.value.printFailed)
        viewModel.onPrintStarted()
        assertFalse(viewModel.state.value.printFailed)
    }

    @Test
    fun `testing pairs the code first`() =
        runTest {
            assertNull(keys.getKey())
            viewModel.onTestScan { null }
            assertEquals(KeyKind.QR_CODE, keys.getKey()?.kind)
        }
}
