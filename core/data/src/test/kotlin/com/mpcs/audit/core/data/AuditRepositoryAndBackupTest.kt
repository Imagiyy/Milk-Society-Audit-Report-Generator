package com.mpcs.audit.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mpcs.audit.core.data.backup.MsarBackupManager
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.db.DayBookEntryEntity
import com.mpcs.audit.core.data.db.Schedule6RowEntity
import com.mpcs.audit.core.data.mapper.toEntity
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.repo.DuplicateAuditYearException
import com.mpcs.audit.core.data.repo.DuplicateSocietyCodeException
import com.mpcs.audit.core.data.repo.HeadInUseException
import com.mpcs.audit.core.data.repo.YearLockedException
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.Sch6BaseProfitMode
import com.mpcs.audit.core.model.assumptions.Sch6PercentRoundingMode
import com.mpcs.audit.core.model.assumptions.UnionPendingPostingMode
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuditRepositoryAndBackupTest {

    private lateinit var context: Context
    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var backupManager: MsarBackupManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AuditRepository(db)
        backupManager = MsarBackupManager(context, db, repository)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `database integrity check passes`() {
        assertTrue(repository.checkDatabaseIntegrity())
    }

    @Test
    fun `create society seeds bilingual heads prevents duplicates and supports delete undo`() = runBlocking {
        val created = repository.createSociety(
            code = "TPD 728",
            nameEn = "Test MPCS Ltd",
            nameTa = "மாதிரி பால் உற்பத்தியாளர் கூட்டுறவு சங்கம்",
        )
        val societies = repository.observeSocieties().first()
        assertEquals(1, societies.size)
        assertEquals("TPD 728", societies.first().code)

        val heads = db.headDao().getForSociety(created.id)
        assertTrue(heads.any { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES })

        var duplicateThrown = false
        try {
            repository.createSociety("tpd 728", "Dup", "நகல்")
        } catch (_: DuplicateSocietyCodeException) {
            duplicateThrown = true
        }
        assertTrue(duplicateThrown)

        val snapshot = repository.deleteSociety(created.id)
        assertNotNull(snapshot)
        assertTrue(repository.observeSocieties().first().isEmpty())

        repository.restoreSociety(snapshot!!)
        assertEquals(1, repository.observeSocieties().first().size)
    }

    @Test
    fun `audit year snapshots assumptions locks when closed and guards duplicate year`() = runBlocking {
        val soc = repository.createSociety("TPD 728", "Sample", "மாதிரி")
        repository.updateSettings {
            it.copy(
                defaultAssumptions = AccountingAssumptions(
                    sch6PercentRoundingMode = Sch6PercentRoundingMode.PUSH_RESIDUAL_WHEN_100_PCT,
                ),
            )
        }
        val year = repository.createAuditYear(
            societyId = soc.id,
            label = "2024-25",
            startDateIso = "2024-04-01",
            endDateIso = "2025-03-31",
        )
        assertEquals(
            Sch6PercentRoundingMode.PUSH_RESIDUAL_WHEN_100_PCT,
            year.assumptions.sch6PercentRoundingMode,
        )

        var dupYearThrown = false
        try {
            repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
        } catch (_: DuplicateAuditYearException) {
            dupYearThrown = true
        }
        assertTrue(dupYearThrown)

        // Closing year locks assumptions
        val closed = repository.setYearStatus(year.id, AuditYearStatus.CLOSED)
        assertTrue(closed.isLocked)

        var lockThrown = false
        try {
            repository.updateYearAssumptions(
                year.id,
                AccountingAssumptions(sch6BaseProfitMode = Sch6BaseProfitMode.LOCKED_TO_UNDIVIDED_PROFIT_OB),
            )
        } catch (_: YearLockedException) {
            lockThrown = true
        }
        assertTrue(lockThrown)

        // Reopening unlocks assumptions
        repository.setYearStatus(year.id, AuditYearStatus.DRAFT)
        val updated = repository.updateYearAssumptions(
            year.id,
            AccountingAssumptions(unionPendingSectionPostingMode = UnionPendingPostingMode.MEMO_ONLY_NO_POSTING),
        )
        assertEquals(
            UnionPendingPostingMode.MEMO_ONLY_NO_POSTING,
            updated.assumptions.unionPendingSectionPostingMode,
        )
    }

    @Test
    fun `daybook clears custom mapping for standard categories and preserves for Others`() = runBlocking {
        val soc = repository.createSociety("TPD 729", "Test", "சோதனை")
        val year = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
        val salaryId = SystemHeadSeeds.deterministicHeadId(soc.id, SystemHeadKeys.SCH2_SALARY)

        val standardEntry = DayBookEntry(
            id = UUID.randomUUID().toString(),
            yearId = year.id,
            part = DayBookPart.PAYMENT,
            category = DayBookCategory.P2B_EC_EXPENSE,
            headId = salaryId,
            customTargetSchedule = ScheduleId.SCH_1_TRADING_EXPENSES, // ignored on standard category
            customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
            amount = Money(10_000_00L),
        ).toEntity()
        assertNull(standardEntry.customTargetSchedule)
        assertNull(standardEntry.customTargetColumn)

        val otherEntry = DayBookEntry(
            id = UUID.randomUUID().toString(),
            yearId = year.id,
            part = DayBookPart.PAYMENT,
            category = DayBookCategory.P2_OTHER,
            headId = salaryId,
            customTargetSchedule = ScheduleId.SCH_2_EC_EXPENSES,
            customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
            amount = Money(500_00L),
        ).toEntity()
        assertEquals(ScheduleId.SCH_2_EC_EXPENSES.name, otherEntry.customTargetSchedule)
        assertEquals(ScheduleColumn.COL_A_PAID_OR_RECEIVED.name, otherEntry.customTargetColumn)
    }

    @Test
    fun `deleting head in use throws HeadInUseException with dependants`() = runBlocking {
        val soc = repository.createSociety("TPD 730", "Sample", "மாதிரி")
        val year = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
        val customHead = Head(
            id = UUID.randomUUID().toString(),
            societyId = soc.id,
            nameEn = "Festival Light",
            nameTa = "விழா விளக்கு",
            schedule = ScheduleId.SCH_2_EC_EXPENSES,
            kind = HeadKind.EXPENSE,
            isSystem = false,
            sortOrder = 99,
            matchKey = "festival light|விழா விளக்கு",
        )
        val unusedHead = customHead.copy(
            id = UUID.randomUUID().toString(),
            nameEn = "Unused Head",
            nameTa = "பயன்படுத்தாத தலைப்பு",
            matchKey = "unused head",
        )
        db.headDao().insert(customHead.toEntity())
        db.headDao().insert(unusedHead.toEntity())

        db.auditYearDataDao().upsertDayBookEntries(
            listOf(
                DayBookEntryEntity(
                    id = UUID.randomUUID().toString(),
                    yearId = year.id,
                    part = DayBookPart.PAYMENT.name,
                    category = DayBookCategory.P2B_EC_EXPENSE.name,
                    headId = customHead.id,
                    customTargetSchedule = null,
                    customTargetColumn = null,
                    amountPaise = 250_00L,
                    note = "",
                ),
            ),
        )

        var exception: HeadInUseException? = null
        try {
            repository.deleteHeadSafely(customHead.id)
        } catch (e: HeadInUseException) {
            exception = e
        }
        assertNotNull(exception)
        assertTrue(exception!!.dependants.contains("Day Book"))

        // Unused head deletes cleanly
        repository.deleteHeadSafely(unusedHead.id)
        assertNull(db.headDao().getById(unusedHead.id))
    }

    @Test
    fun `msar backup and restore roundtrips Tamil data, basis points, and assumptions`() = runBlocking {
        repository.updateSettings { it.copy(appLanguage = AppLanguage.BILINGUAL) }
        val soc = repository.createSociety("TPD 728", "Perambalur MPCS", "பெரம்பலூர் பால் சங்கம்")
        val year = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
        val reserveHeadId = SystemHeadSeeds.deterministicHeadId(soc.id, SystemHeadKeys.SCH6_RESERVE_FUND)
        val salaryHeadId = SystemHeadSeeds.deterministicHeadId(soc.id, SystemHeadKeys.SCH2_SALARY)

        db.auditYearDataDao().upsertSchedule6Rows(
            listOf(
                Schedule6RowEntity(
                    id = UUID.randomUUID().toString(),
                    yearId = year.id,
                    headId = reserveHeadId,
                    mode = Sch6EntryMode.PERCENT.name,
                    valueScaled = 2500L, // 25.00% = 2500 bps
                    headType = Sch6HeadType.RETAINED.name,
                ),
            ),
        )
        db.auditYearDataDao().upsertDayBookEntries(
            listOf(
                DayBookEntryEntity(
                    id = UUID.randomUUID().toString(),
                    yearId = year.id,
                    part = DayBookPart.PAYMENT.name,
                    category = DayBookCategory.P2B_EC_EXPENSE.name,
                    headId = salaryHeadId,
                    customTargetSchedule = null,
                    customTargetColumn = null,
                    amountPaise = 1_20_000_00L,
                    note = "ஊதியம்",
                ),
            ),
        )

        val baos = ByteArrayOutputStream()
        backupManager.exportYearToMsar(year.id, baos)
        val bytes = baos.toByteArray()
        assertTrue(bytes.isNotEmpty())

        // Restore into the same DB (triggers "(Imported)" year label while mapping system heads cleanly)
        val importedYear = backupManager.importYearFromMsar(ByteArrayInputStream(bytes))
        assertEquals("2024-25 (Imported)", importedYear.label)

        val importedInput = repository.loadAuditInput(importedYear.id)
        assertEquals("பெரம்பலூர் பால் சங்கம்", importedInput.society.nameTa)
        assertEquals(1, importedInput.schedule6Rows.size)
        assertEquals(2500L, importedInput.schedule6Rows.first().valueScaled)
        assertEquals(Money(1_20_000_00L), importedInput.dayBookEntries.first().amount)
        assertEquals("ஊதியம்", importedInput.dayBookEntries.first().note)
    }
}
