package com.thirtydayreset.app.feature.pairing

import app.cash.turbine.test
import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.unlock.KeyFingerprint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private class FakeNfc(
    override var hasHardware: Boolean = true,
    override var isEnabled: Boolean = true,
) : NfcPairing {
    val reads = Channel<KeyFingerprint?>(Channel.UNLIMITED)

    override suspend fun read(): KeyFingerprint? = reads.receive()
}

@OptIn(ExperimentalCoroutinesApi::class)
class PairViewModelTest {
    private val keys = FakeKeyRepository()
    private val viewModel = PairViewModel(keys, autoContinueMillis = 1_200, retryMillis = 1_000)
    private val tag = KeyFingerprint.of(com.thirtydayreset.unlock.KeyKind.NFC_TAG, byteArrayOf(1, 2, 3, 4))

    @Test
    fun `no NFC hardware replaces the screen with the QR code and pairs nothing`() =
        runTest {
            val nfc = FakeNfc(hasHardware = false)
            viewModel.events.test {
                viewModel.listen(nfc)
                assertEquals(PairEvent.ReplaceWithQr, awaitItem())
            }
            assertNull(keys.getKey())
        }

    @Test
    fun `NFC switched off shows the off state and does not listen`() =
        runTest {
            val nfc = FakeNfc(isEnabled = false)
            viewModel.listen(nfc)
            assertEquals(PairStatus.NfcOff, viewModel.state.value.status)
        }

    @Test
    fun `listening shows the waiting state until a tag arrives`() =
        runTest {
            val nfc = FakeNfc()
            backgroundScope.launch { viewModel.listen(nfc) }
            runCurrent()
            assertEquals(PairStatus.Listening, viewModel.state.value.status)
        }

    @Test
    fun `a tag pairs only its fingerprint then continues after 1_2 seconds`() =
        runTest {
            val nfc = FakeNfc()
            viewModel.events.test {
                backgroundScope.launch { viewModel.listen(nfc) }
                runCurrent()
                nfc.reads.send(tag)
                runCurrent()

                assertEquals(PairStatus.Paired, viewModel.state.value.status)
                val key = keys.getKey()
                assertEquals(KeyKind.NFC_TAG, key?.kind)
                assertEquals(tag.sha256Hex, key?.fingerprintSha256)
                expectNoEvents()

                advanceTimeBy(1_199)
                expectNoEvents()
                advanceTimeBy(2)
                assertEquals(PairEvent.OpenWhere, awaitItem())
            }
        }

    @Test
    fun `tapping continue goes on once, not twice`() =
        runTest {
            val nfc = FakeNfc()
            viewModel.events.test {
                backgroundScope.launch { viewModel.listen(nfc) }
                runCurrent()
                nfc.reads.send(tag)
                runCurrent()

                viewModel.onContinue()
                assertEquals(PairEvent.OpenWhere, awaitItem())
                advanceTimeBy(5_000)
                expectNoEvents()
            }
        }

    @Test
    fun `continue does nothing before a tag is paired`() =
        runTest {
            viewModel.events.test {
                viewModel.onContinue()
                expectNoEvents()
            }
        }

    @Test
    fun `a failed read shows the error and keeps listening`() =
        runTest {
            val nfc = FakeNfc()
            backgroundScope.launch { viewModel.listen(nfc) }
            runCurrent()
            nfc.reads.send(null)
            runCurrent()
            assertEquals(PairStatus.ReadFailed, viewModel.state.value.status)

            advanceTimeBy(1_001)
            nfc.reads.send(tag)
            runCurrent()
            assertEquals(PairStatus.Paired, viewModel.state.value.status)
            assertEquals(tag.sha256Hex, keys.getKey()?.fingerprintSha256)
        }

    @Test
    fun `the no-sticker sheet opens and closes`() {
        viewModel.onNoStickerClicked()
        assertEquals(true, viewModel.state.value.noStickerSheetVisible)
        viewModel.onNoStickerDismissed()
        assertEquals(false, viewModel.state.value.noStickerSheetVisible)
    }

    @Test
    fun `choosing a QR code from the sheet closes it and opens the code screen`() =
        runTest {
            viewModel.onNoStickerClicked()
            viewModel.events.test {
                viewModel.onUseQr()
                assertEquals(PairEvent.OpenQr, awaitItem())
            }
            assertEquals(false, viewModel.state.value.noStickerSheetVisible)
        }
}
