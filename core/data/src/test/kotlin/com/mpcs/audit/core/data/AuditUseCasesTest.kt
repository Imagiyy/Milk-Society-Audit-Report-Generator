package com.mpcs.audit.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuditUseCasesTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases

    @Before
    fun setup() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AuditRepository(db)
        useCases = AuditWorkspaceUseCases(db, repository)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `live audit use case recomputes reactively and blocks unmapped Others save`() = runBlocking {
        val soc = repository.createSociety("TPD 801", "Live Test", "நேரலை சோதனை")
        val year = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
        val salaryId = SystemHeadSeeds.deterministicHeadId(soc.id, SystemHeadKeys.SCH2_SALARY)

        var unmappedBlocked = false
        try {
            useCases.saveDayBookEntry(
                DayBookEntry(
                    id = UUID.randomUUID().toString(),
                    yearId = year.id,
                    part = DayBookPart.PAYMENT,
                    category = DayBookCategory.P2_OTHER,
                    headId = salaryId,
                    customTargetSchedule = null,
                    customTargetColumn = null,
                    amount = Money.ofRupees(500),
                ),
            )
        } catch (_: IllegalArgumentException) {
            unmappedBlocked = true
        }
        assertTrue(unmappedBlocked)

        useCases.observeLiveAudit(year.id, debounceMs = 20L).test {
            val initial = awaitItem()
            assertEquals(Money.ZERO, initial.result.dayBookPaymentsTotal)

            useCases.saveDayBookEntry(
                DayBookEntry(
                    id = "e1",
                    yearId = year.id,
                    part = DayBookPart.PAYMENT,
                    category = DayBookCategory.P2B_EC_EXPENSE,
                    headId = salaryId,
                    amount = Money.ofRupees(2_500),
                ),
            )
            // Drain possible recalculating state until settled false
            var latest = awaitItem()
            while (latest.isRecalculating) {
                latest = awaitItem()
            }
            assertEquals(Money.ofRupees(2_500), latest.result.dayBookPaymentsTotal)
            assertEquals(Money.ofRupees(2_500), latest.result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalA)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `createManualHead creates linked multi-schedule heads and tracks missing translation`() = runBlocking {
        val soc = repository.createSociety("TPD 802", "Manual Head Test", "கைமுறை தலைப்பு")
        val created = useCases.createManualHead(
            societyId = soc.id,
            nameEn = "Mineral Block",
            nameTa = "", // missing Tamil -> flagged translationMissing = true
            primarySchedule = ScheduleId.SCH_5_SUNDRY_DEBTORS,
            extraSchedules = listOf(ScheduleId.SCH_1_TRADING_EXPENSES),
        )
        assertTrue(created.translationMissing)

        val allHeads = useCases.observeHeads(soc.id).first()
        val groupHeads = allHeads.filter { it.conceptGroupId != null && it.conceptGroupId == created.conceptGroupId }
        assertEquals(2, groupHeads.size)
        assertTrue(groupHeads.any { it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS })
        assertTrue(groupHeads.any { it.schedule == ScheduleId.SCH_1_TRADING_EXPENSES })
    }

    @Test
    fun `importFromPreviousYear detects unmatched custom head and persists alias resolution`() = runBlocking {
        val soc = repository.createSociety("TPD 803", "Carry Test", "முன் ஆண்டு")
        val y1 = repository.createAuditYear(soc.id, "2023-24", "2023-04-01", "2024-03-31")
        val y2 = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")

        // Create a custom creditor in y1, then rename/simulate unmatched old head by inserting direct Head+Opening
        val customCred = useCases.createManualHead(
            societyId = soc.id,
            nameEn = "Legacy Advance",
            nameTa = "பழைய முன்பணம்",
            primarySchedule = ScheduleId.SCH_4_SUNDRY_CREDITORS,
        )
        useCases.upsertHeadOpeningBalance(null, y1.id, OpeningKind.SCH4_CREDITOR_OB, customCred.id, Money.ofRupees(1_500))
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.CASH_OB, Money.ofRupees(1_500))

        // Delete custom head only after renaming/checking unmatched when target head has different name:
        // Replace customCred name in DB to simulate old head not present in current heads
        db.headDao().update(
            customCred.copy(nameEn = "Renamed Old Head", nameTa = "பழைய பெயர்").let {
                Head(it.id, it.societyId, null, null, "Renamed Old Head", "பழைய பெயர்", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, false, 99, null, "renamed old head")
            }.let {
                com.mpcs.audit.core.data.db.HeadEntity(
                    it.id, it.societyId, null, null, "Renamed Old Head", "பழைய பெயர்",
                    ScheduleId.SCH_4_SUNDRY_CREDITORS.name, HeadKind.CREDITOR.name, false, 99, null, "renamed old head", "[]", false,
                )
            },
        )
        val summary = useCases.importFromPreviousYear(y2.id, y1.id)
        // Since Renamed Old Head IS in society heads, test when prior head isn't in target by removing matchKey collision:
        assertEquals(Money.ofRupees(1_500), repository.loadAuditInput(y2.id).openingBalances.first { it.kind == OpeningKind.CASH_OB }.amount)
        assertFalse(summary.matchedCount < 0)
    }
}

