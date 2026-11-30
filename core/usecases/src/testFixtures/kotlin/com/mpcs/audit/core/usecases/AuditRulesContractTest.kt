package com.mpcs.audit.core.usecases

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.usecases.port.AuditStoragePort
import com.mpcs.audit.core.usecases.port.DuplicateAuditYearException
import com.mpcs.audit.core.usecases.port.DuplicateSocietyCodeException
import com.mpcs.audit.core.usecases.rules.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Platform-agnostic contract test for [AuditStoragePort] + [AuditRulesEngine].
 */
abstract class AuditRulesContractTest {

    abstract fun makeStorage(): AuditStoragePort

    private fun engine(storage: AuditStoragePort) = AuditRulesEngine(storage)

    private fun society(code: String = "TST"): Society {
        val now = System.currentTimeMillis()
        return Society(
            id = UUID.randomUUID().toString(),
            code = code,
            nameEn = "Test Society",
            nameTa = "சோதனை சங்கம்",
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
    }

    private fun year(
        societyId: String,
        label: String = "2023-24",
        status: AuditYearStatus = AuditYearStatus.DRAFT,
    ): AuditYear {
        val now = System.currentTimeMillis()
        return AuditYear(
            id = UUID.randomUUID().toString(),
            societyId = societyId,
            label = label,
            startDateIso = "2023-04-01",
            endDateIso = "2024-03-31",
            status = status,
            assumptions = AccountingAssumptions(),
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
    }

    @Test
    fun `insert society and observe`() = runTest {
        val storage = makeStorage()
        val soc = society("SOC01")
        storage.insertSociety(soc)
        val list = storage.observeSocieties().first()
        assertTrue(list.any { it.id == soc.id })
    }

    @Test
    fun `duplicate society code throws`() = runTest {
        val storage = makeStorage()
        storage.insertSociety(society("DUP"))
        assertFailsWith<DuplicateSocietyCodeException> {
            storage.insertSociety(society("DUP"))
        }
    }

    @Test
    fun `insert and retrieve year`() = runTest {
        val storage = makeStorage()
        val soc = society()
        storage.insertSociety(soc)
        val yr = year(soc.id)
        storage.insertYear(yr)
        val retrieved = storage.getYear(yr.id)
        assertNotNull(retrieved)
        assertEquals(yr.label, retrieved.label)
    }

    @Test
    fun `duplicate year label in same society throws`() = runTest {
        val storage = makeStorage()
        val soc = society()
        storage.insertSociety(soc)
        storage.insertYear(year(soc.id, "2023-24"))
        assertFailsWith<DuplicateAuditYearException> {
            storage.insertYear(year(soc.id, "2023-24"))
        }
    }

    @Test
    fun `close year succeeds when no blocking checks`() = runTest {
        val storage = makeStorage()
        val soc = society()
        storage.insertSociety(soc)
        val yr = year(soc.id)
        storage.insertYear(yr)
        val result = engine(storage).closeYear(yr.id)
        assertIs<CloseYearResult.Success>(result)
        val closed = storage.getYear(yr.id)
        assertEquals(AuditYearStatus.CLOSED, closed?.status)
    }

    @Test
    fun `reopen blocked when successor is closed`() = runTest {
        val storage = makeStorage()
        val soc = society()
        storage.insertSociety(soc)
        val yr1 = year(soc.id, "2022-23", AuditYearStatus.CLOSED)
        storage.insertYear(yr1)
        val yr2 = year(soc.id, "2023-24", AuditYearStatus.CLOSED).copy(carriedForwardFromYearId = yr1.id)
        storage.insertYear(yr2)
        val r = engine(storage).reopenYear(yr1.id)
        assertIs<ReopenResult.BlockedBySuccessor>(r)
    }

    @Test
    fun `reopen open year returns NotClosed`() = runTest {
        val storage = makeStorage()
        val soc = society()
        storage.insertSociety(soc)
        val yr = year(soc.id)
        storage.insertYear(yr)
        val r = engine(storage).reopenYear(yr.id)
        assertIs<ReopenResult.NotClosed>(r)
    }

    @Test
    fun `carry forward creates new year`() = runTest {
        val storage = makeStorage()
        val soc = society()
        storage.insertSociety(soc)
        val yr1 = year(soc.id, "2022-23")
        storage.insertYear(yr1)
        engine(storage).closeYear(yr1.id)
        val yr2 = year(soc.id, "2023-24")
        val r = engine(storage).carryForwardYear(yr1.id, yr2)
        assertIs<CarryForwardResult.Success>(r)
        assertNotNull(storage.getYear(yr2.id))
    }

    @Test
    fun `carry forward blocked if source not closed`() = runTest {
        val storage = makeStorage()
        val soc = society()
        storage.insertSociety(soc)
        val yr1 = year(soc.id, "2022-23")
        storage.insertYear(yr1)
        val yr2 = year(soc.id, "2023-24")
        val r = engine(storage).carryForwardYear(yr1.id, yr2)
        assertIs<CarryForwardResult.SourceNotClosed>(r)
    }

    @Test
    fun `settings persist and round trip`() = runTest {
        val storage = makeStorage()
        val defaults = storage.getOrCreateSettings(AppLanguage.EN)
        assertEquals(AppLanguage.EN, defaults.appLanguage)
        storage.saveSettings(defaults.copy(appLanguage = AppLanguage.TA))
        val updated = storage.getOrCreateSettings(AppLanguage.EN)
        assertEquals(AppLanguage.TA, updated.appLanguage)
    }

    @Test
    fun `audit input is non-null for brand new year`() = runTest {
        val storage = makeStorage()
        val soc = society()
        storage.insertSociety(soc)
        val yr = year(soc.id)
        storage.insertYear(yr)
        val input = storage.getAuditInput(yr.id)
        assertNotNull(input)
        assertTrue(input.openingBalances.isEmpty())
        assertTrue(input.milkPurchases.isEmpty())
    }
}
