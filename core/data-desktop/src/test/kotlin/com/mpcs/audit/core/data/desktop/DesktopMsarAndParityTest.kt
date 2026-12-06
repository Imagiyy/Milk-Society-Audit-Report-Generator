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

    @Test
    fun `bankHeadId on BankEntry and MilkSale persists in SQLite and survives encrypted msar roundtrip`() = runTest {
        val dbFile = File.createTempFile("desktop_mb_", ".db")
        val outMsar = File.createTempFile("desktop_mb_", ".msar")
        try {
            val storage = DesktopSqliteStorage(dbFile.absolutePath)
            val soc = com.mpcs.audit.core.model.domain.Society(
                id = "soc-mbms",
                code = "MBMS1",
                nameEn = "MultiBank MSAR",
                nameTa = "பல வங்கி",
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L,
            )
            storage.insertSociety(soc)
            storage.ensureSystemHeads(soc.id)
            val bank2 = com.mpcs.audit.core.model.domain.Head(
                id = "bk-custom-2",
                societyId = soc.id,
                nameEn = "SBI Branch 2",
                nameTa = "எஸ்பிஐ 2",
                schedule = com.mpcs.audit.core.model.domain.ScheduleId.BANK_ACCOUNT,
                kind = com.mpcs.audit.core.model.domain.HeadKind.BANK_ACCOUNT,
                isSystem = false,
                sortOrder = 950,
                matchKey = "sbi branch 2",
            )
            storage.saveHead(bank2)
            val yr = com.mpcs.audit.core.model.domain.AuditYear(
                id = "yr-mbms",
                societyId = soc.id,
                label = "2024-25",
                startDateIso = "2024-04-01",
                endDateIso = "2025-03-31",
                status = com.mpcs.audit.core.model.domain.AuditYearStatus.DRAFT,
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L,
            )
            storage.insertYear(yr)
            val bankIntId = storage.getHeads(soc.id).first { it.systemKey == com.mpcs.audit.core.model.domain.SystemHeadKeys.SCH3_BANK_INTEREST }.id
            val saleOtherHead = storage.getHeads(soc.id).first { it.systemKey == com.mpcs.audit.core.model.domain.SystemHeadKeys.MILK_SALE_LOCAL }.id

            storage.saveBankEntry(
                yr.id,
                com.mpcs.audit.core.model.domain.BankEntry(
                    id = "bk-e2",
                    yearId = yr.id,
                    side = com.mpcs.audit.core.model.domain.BankSide.CREDIT,
                    category = com.mpcs.audit.core.model.domain.BankCategory.C_MISC_INCOME,
                    headId = bankIntId,
                    amount = com.mpcs.audit.core.model.types.Money.ofRupees(450),
                    bankHeadId = bank2.id,
                ),
            )
            storage.saveMilkSale(
                yr.id,
                com.mpcs.audit.core.model.domain.MilkSale(
                    id = "ms-e2",
                    yearId = yr.id,
                    saleType = com.mpcs.audit.core.model.domain.MilkSaleType.OTHER,
                    headId = saleOtherHead,
                    customCounterTarget = com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget.BANK_CREDIT,
                    litres = com.mpcs.audit.core.model.types.Litres(10_00L),
                    amount = com.mpcs.audit.core.model.types.Money.ofRupees(550),
                    bankHeadId = bank2.id,
                ),
            )
            val loaded = storage.getAuditInput(yr.id)!!
            assertEquals(bank2.id, loaded.bankEntries.single().bankHeadId)
            assertEquals(bank2.id, loaded.milkSales.single().bankHeadId)

            storage.exportYearMsar(yr.id, outMsar, password = "pass-1234")
            val decoded = MsarDesktopCodec.decodeBundle(outMsar.readBytes(), password = "pass-1234")
            assertEquals(bank2.id, decoded.input.bankEntries.single().bankHeadId)
            assertEquals(bank2.id, decoded.input.milkSales.single().bankHeadId)
            storage.close()
        } finally {
            dbFile.delete()
            outMsar.delete()
        }
    }
}

