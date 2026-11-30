package com.mpcs.audit.core.data.desktop

import com.mpcs.audit.core.engine.AuditEngine
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DesktopMsarAndParityTest {

    private fun sampleMsarFile(): File {
        val candidates = listOf(
            File("samples/SAMPLE_000_Demo_Society_2024-25.msar"),
            File("../../samples/SAMPLE_000_Demo_Society_2024-25.msar"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `sample msar imports into desktop sqlite and exports identical computed result`() = runTest {
        val dbFile = File.createTempFile("desktop_sample_", ".db")
        val outMsar = File.createTempFile("desktop_out_", ".msar")
        try {
            val storage = DesktopSqliteStorage(dbFile.absolutePath)
            val sampleBytes = sampleMsarFile().readBytes()
            val originalBundle = MsarDesktopCodec.decodeBundle(sampleBytes)
            val expectedResult = AuditEngine.compute(originalBundle.input)

            storage.importBundle(originalBundle)
            val loadedInput = storage.getAuditInput(originalBundle.input.year.id)!!
            val desktopResult = AuditEngine.compute(loadedInput)

            assertEquals(expectedResult.rcReceiptsTotal, desktopResult.rcReceiptsTotal)
            assertEquals(expectedResult.rcChargesTotal, desktopResult.rcChargesTotal)
            assertEquals(expectedResult.grossProfit, desktopResult.grossProfit)
            assertEquals(expectedResult.netProfit, desktopResult.netProfit)
            assertEquals(expectedResult.bsLiabilitiesTotal, desktopResult.bsLiabilitiesTotal)
            assertEquals(expectedResult.bsAssetsTotal, desktopResult.bsAssetsTotal)

            // Export password-encrypted MSARENC1, then re-decode and verify
            storage.exportYearMsar(originalBundle.input.year.id, outMsar, password = "audit-pass-123")
            val encryptedBytes = outMsar.readBytes()
            assertEquals(DesktopMsarWireFormat.PASSWORD_ENCRYPTED, MsarDesktopCodec.detectFormat(encryptedBytes))

            val roundTripped = MsarDesktopCodec.decodeBundle(encryptedBytes, password = "audit-pass-123")
            val roundTripResult = AuditEngine.compute(roundTripped.input)
            assertEquals(expectedResult.bsAssetsTotal, roundTripResult.bsAssetsTotal)
            assertEquals(expectedResult.netProfit, roundTripResult.netProfit)
            assertTrue(storage.checkIntegrity())
            storage.close()
        } finally {
            dbFile.delete()
            outMsar.delete()
        }
    }

    @Test
    fun `wrong password and tampered msar fail cleanly`() {
        val bundle = MsarDesktopCodec.decodeBundle(sampleMsarFile().readBytes())
        val encrypted = MsarDesktopCodec.encodeBundle(bundle, password = "correct-password")

        assertFailsWith<DesktopMsarPasswordRequiredException> {
            MsarDesktopCodec.decodeBundle(encrypted, password = null)
        }
        assertFailsWith<DesktopMsarDecryptionException> {
            MsarDesktopCodec.decodeBundle(encrypted, password = "wrong-password")
        }

        val tampered = encrypted.copyOf()
        tampered[tampered.size - 10] = (tampered[tampered.size - 10].toInt() xor 0xFF).toByte()
        assertFailsWith<DesktopMsarDecryptionException> {
            MsarDesktopCodec.decodeBundle(tampered, password = "correct-password")
        }
    }

    @Test
    fun `pin hashing verifies and rejects wrong pin`() {
        val hash = DesktopPinHasher.hashPin("2580")
        assertTrue(DesktopPinHasher.verifyPin("2580", hash))
        assertTrue(!DesktopPinHasher.verifyPin("1234", hash))
    }
}

