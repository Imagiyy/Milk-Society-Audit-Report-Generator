package com.mpcs.audit.feature.daybook

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DayBookViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: DayBookViewModel
    private lateinit var societyId: String
    private lateinit var yearId: String

    @Before
    fun setup() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AuditRepository(db)
        useCases = AuditWorkspaceUseCases(db, repository)
        val society = repository.createSociety("TPD 903", "DayBook VM Test", "நாள் புத்தகம்")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = DayBookViewModel(useCases)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun TurbineTestContext<LiveAuditState?>.awaitSettled(
        predicate: (LiveAuditState) -> Boolean = { true },
    ): LiveAuditState = withTimeout(5_000) {
        while (true) {
            val item = awaitItem()
            if (item != null && !item.isRecalculating && predicate(item)) return@withTimeout item
        }
        error("Unreachable")
    }

    @Test
    fun `auto rows manual mapped entry delete undo and custom head work in DayBookViewModel`() = runBlocking {
        val localHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.MILK_SALE_LOCAL)
        val salaryHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH2_SALARY)

        useCases.saveScalarOpeningBalance(yearId, OpeningKind.CASH_OB, Money.ofRupees(2_000))
        useCases.saveMilkSale(
            MilkSale("ms1", yearId, MilkSaleType.LOCAL, localHeadId, null, null, Litres.of(BigDecimal.valueOf(80)), Money.ofRupees(3_000)),
        )
        useCases.saveBankEntry(
            BankEntry("bk1", yearId, BankSide.DEBIT, BankCategory.D_CASH_WITHDRAWN, salaryHeadId, amount = Money.ofRupees(5_000)),
        )

        // Unmapped P2_OTHER must fail
        var rejected = false
        try {
            useCases.saveDayBookEntry(
                DayBookEntry("bad", yearId, DayBookPart.PAYMENT, DayBookCategory.P2_OTHER, salaryHeadId, null, null, Money.ofRupees(100)),
            )
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            val initial = awaitSettled {
                it.input.milkSales.isNotEmpty() && it.input.bankEntries.isNotEmpty()
            }
            val autoReceipts = viewModel.autoRows(isReceipt = true)
            assertEquals(2, autoReceipts.size)
            assertEquals(Money.ofRupees(10_000), initial.result.dayBookCashCb) // 2k O/B + 3k local + 5k bank wd
            assertTrue(viewModel.tracesForIds(autoReceipts.first().tracePostingLineIds).isNotEmpty())

            val customHead = viewModel.createManualHead(
                nameEn = "Generator Diesel",
                nameTa = "ஜெனரேட்டர் டீசல்",
                primarySchedule = ScheduleId.SCH_2_EC_EXPENSES,
                extraSchedules = emptyList(),
                sch6Type = null,
            )!!

            viewModel.saveEntry(
                editingId = null,
                part = DayBookPart.PAYMENT,
                category = DayBookCategory.P2_OTHER,
                headId = customHead.id,
                customTargetSchedule = ScheduleId.SCH_2_EC_EXPENSES,
                customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                amount = Money.ofRupees(1_250),
                note = "Monthly diesel",
            )
            val afterPay = awaitSettled { it.input.dayBookEntries.size == 1 }
            assertEquals(Money.ofRupees(8_750), afterPay.result.dayBookCashCb)
            assertEquals(Money.ofRupees(1_250), afterPay.result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalA)

            val entryId = afterPay.input.dayBookEntries.single().id
            viewModel.events.test {
                viewModel.deleteEntry(entryId, "Generator Diesel")
                assertTrue(awaitItem() is DayBookEvent.Deleted)
                cancelAndIgnoreRemainingEvents()
            }
            val afterDel = awaitSettled { it.input.dayBookEntries.isEmpty() }
            assertEquals(Money.ofRupees(10_000), afterDel.result.dayBookCashCb)

            viewModel.undoDelete()
            val afterUndo = awaitSettled { it.input.dayBookEntries.size == 1 }
            assertEquals(Money.ofRupees(8_750), afterUndo.result.dayBookCashCb)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
