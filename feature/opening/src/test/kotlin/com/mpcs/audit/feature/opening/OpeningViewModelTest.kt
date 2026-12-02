package com.mpcs.audit.feature.opening

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.data.usecase.UnmatchedOldHead
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpeningViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: OpeningViewModel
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
        val society = repository.createSociety("TPD 901", "Opening VM Test", "தொடக்க இருப்பு")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = OpeningViewModel(useCases)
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
    fun `saveScalar and head opening with delete-undo and stock-fd update live audit state`() = runBlocking {
        viewModel.bindYear(yearId)
        val creditorHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH4_SECRETARY_ADVANCE)
        val debtorHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_CATTLE_FEED)

        viewModel.liveState.test {
            awaitSettled()

            viewModel.saveScalar(OpeningKind.CASH_OB, "12000")
            val afterCash = awaitSettled { it.result.dayBookCashOb == Money.ofRupees(12_000) }
            assertEquals(Money.ofRupees(12_000), afterCash.result.dayBookCashCb)

            viewModel.saveHeadOpening(null, OpeningKind.SCH4_CREDITOR_OB, creditorHeadId, Money.ofRupees(8_000))
            val afterCred = awaitSettled {
                it.input.openingBalances.any { ob -> ob.kind == OpeningKind.SCH4_CREDITOR_OB }
            }
            assertEquals(
                Money.ofRupees(8_000),
                afterCred.result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).totalA,
            )

            val obId = afterCred.input.openingBalances.first { it.kind == OpeningKind.SCH4_CREDITOR_OB }.id
            viewModel.events.test {
                viewModel.deleteHeadOpening(obId, "Secretary Advance")
                val evt = awaitItem()
                assertTrue(evt is OpeningEvent.DeletedOpening)
                cancelAndIgnoreRemainingEvents()
            }
            val afterDel = awaitSettled {
                it.input.openingBalances.none { ob -> ob.id == obId }
            }
            assertEquals(Money.ZERO, afterDel.result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).totalA)

            viewModel.undoLastDelete()
            val afterUndo = awaitSettled {
                it.input.openingBalances.any { ob -> ob.kind == OpeningKind.SCH4_CREDITOR_OB }
            }
            assertEquals(
                Money.ofRupees(8_000),
                afterUndo.result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).totalA,
            )

            viewModel.saveOpeningStock(
                headId = debtorHeadId,
                nameEn = "Cattle Feed Bag",
                nameTa = "கால்நடை தீவனம்",
                qtyScaled = 10_00L,
                rate = Money.ofRupees(500),
                value = Money.ofRupees(5_000),
            )
            val afterStock = awaitSettled { it.input.stockItems.isNotEmpty() }
            assertEquals(
                Money.ofRupees(5_000),
                afterStock.result.tradingExpenditure.first { it.lineKey == "tr_opening_stock" }.currentAmount,
            )

            viewModel.saveOpeningFd("DCCB Salem", "FD-01", Money.ofRupees(50_000))
            val afterFd = awaitSettled { it.input.fixedDeposits.isNotEmpty() }
            assertEquals(
                Money.ofRupees(50_000),
                afterFd.result.schedules.getValue(ScheduleId.SCH_8_FIXED_DEPOSITS).totalA,
            )

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `importFromPreviousYear carries forward scalars stock and FDs and creates manual bilingual head`() = runBlocking {
        val priorYear = repository.createAuditYear(societyId, "2023-24", "2023-04-01", "2024-03-31")
        val fdHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH8_FIXED_DEPOSIT)
        val feedHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_CATTLE_FEED)

        useCases.saveScalarOpeningBalance(priorYear.id, OpeningKind.CASH_OB, Money.ofRupees(9_500))
        useCases.saveScalarOpeningBalance(priorYear.id, OpeningKind.BANK_OB, Money.ofRupees(10_000))
        useCases.saveStockItem(
            StockItem(
                id = "st-close",
                yearId = priorYear.id,
                headId = feedHeadId,
                nameEn = "Closing Cattle Feed",
                nameTa = "இறுதி தீவனம்",
                quantityScaled = 4_00L,
                rate = Money.ofRupees(550),
                value = Money.ofRupees(2_200),
                isOverrideValue = true,
                isOpening = false,
            ),
        )
        useCases.saveFixedDeposit(
            FixedDeposit(
                id = "fd-prior",
                yearId = priorYear.id,
                headId = fdHeadId,
                bankName = "DCCB",
                fdNumber = "FD-99",
                ob = Money.ofRupees(25_000),
                placed = Money.ofRupees(5_000),
                matured = Money.ZERO,
            ),
        )

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            awaitSettled()

            viewModel.events.test {
                viewModel.importFromPreviousYear(priorYear.id)
                val imported = awaitItem() as OpeningEvent.Imported
                assertTrue(imported.matched >= 0)
                cancelAndIgnoreRemainingEvents()
            }

            val afterImport = awaitSettled {
                it.result.dayBookCashOb == Money.ofRupees(4_500) &&
                    it.input.fixedDeposits.isNotEmpty() &&
                    it.input.stockItems.any { st -> st.isOpening }
            }
            assertEquals(Money.ofRupees(10_000), afterImport.result.bankOb)
            assertEquals(Money.ofRupees(30_000), afterImport.input.fixedDeposits.single().ob)
            assertEquals(
                Money.ofRupees(2_200),
                afterImport.result.tradingExpenditure.first { it.lineKey == "tr_opening_stock" }.currentAmount,
            )

            // Also verify manual head creation across multiple schedules
            val created = viewModel.createManualHead(
                nameEn = "Calcium Supplement",
                nameTa = "கால்சியம் சத்து",
                primarySchedule = ScheduleId.SCH_5_SUNDRY_DEBTORS,
                extraSchedules = listOf(ScheduleId.SCH_1_TRADING_EXPENSES),
                sch6Type = null,
            )
            assertEquals("Calcium Supplement", created?.nameEn)
            val allHeads = useCases.observeHeads(societyId).first()
            assertEquals(2, allHeads.count { it.conceptGroupId != null && it.conceptGroupId == created?.conceptGroupId })

            // Verify resolveUnmatchedOldHead persists opening balance cleanly
            val unmatched = UnmatchedOldHead(
                sourceMatchKey = "legacy feed",
                labelEn = "Legacy Feed",
                labelTa = "பழைய தீவனம்",
                targetSchedule = ScheduleId.SCH_5_SUNDRY_DEBTORS,
                openingKind = OpeningKind.SCH5_DEBTOR_OB,
                amount = Money.ofRupees(3_100),
            )
            useCases.resolveUnmatchedOldHead(yearId, unmatched, created!!.id)
            val afterMapped = awaitSettled {
                it.input.openingBalances.any { ob -> ob.headId == created.id && ob.amount == Money.ofRupees(3_100) }
            }
            assertEquals(Money.ofRupees(3_100), afterMapped.result.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).totalA)

            viewModel.saveOtherScheduleOpening(null, OpeningKind.SCH4_CREDITOR_OB, ScheduleId.SCH_4_SUNDRY_CREDITORS, "Other Supplier", Money.ofRupees(1_250))
            val afterOther = awaitSettled {
                it.input.openingBalances.any { ob -> ob.note == "Other Supplier" && ob.amount == Money.ofRupees(1_250) }
            }
            assertTrue(afterOther.result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows.any { it.labelEn == "Other Supplier" })

            // Add & Edit Opening Stock, Opening FD, Prior Year Comparative in-place + delete Scalar O/B
            val debtorHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_CATTLE_FEED)
            viewModel.saveOpeningStock(
                headId = debtorHeadId,
                nameEn = "Cattle Feed Bag",
                nameTa = "கால்நடை தீவனம்",
                qtyScaled = 10_00L,
                rate = Money.ofRupees(500),
                value = Money.ofRupees(5_000),
            )
            val afterStockAdd = awaitSettled { it.input.stockItems.any { s -> s.nameEn == "Cattle Feed Bag" } }
            val stockId = afterStockAdd.input.stockItems.first { it.nameEn == "Cattle Feed Bag" }.id
            viewModel.saveOpeningStock(
                headId = debtorHeadId,
                nameEn = "Cattle Feed Bag",
                nameTa = "கால்நடை தீவனம்",
                qtyScaled = 12_00L,
                rate = Money.ofRupees(550),
                value = Money.ofRupees(6_600),
                editingId = stockId,
            )
            val afterStockEdit = awaitSettled { it.input.stockItems.singleOrNull { s -> s.id == stockId }?.value == Money.ofRupees(6_600) }
            assertEquals(1, afterStockEdit.input.stockItems.count { it.id == stockId })

            val sch8Head = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH8_FIXED_DEPOSIT)
            viewModel.saveOpeningFd("DCCB Salem", "FD-02", Money.ofRupees(40_000), headId = sch8Head)
            val afterFdAdd = awaitSettled { it.input.fixedDeposits.any { f -> f.fdNumber == "FD-02" } }
            val fdId = afterFdAdd.input.fixedDeposits.first { it.fdNumber == "FD-02" }.id
            viewModel.saveOpeningFd("DCCB Salem", "FD-02", Money.ofRupees(65_000), editingId = fdId, headId = sch8Head)
            val afterFdEdit = awaitSettled { it.input.fixedDeposits.singleOrNull { f -> f.id == fdId }?.ob == Money.ofRupees(65_000) }
            assertEquals(1, afterFdEdit.input.fixedDeposits.count { it.id == fdId })

            viewModel.savePriorStatementLine(PriorStatementType.BS_ASSETS, "Prior Custom Cash", "ரொக்கம்", Money.ofRupees(12_000))
            val afterPriorAdd = awaitSettled { it.input.priorYearStatements.any { p -> p.labelEn == "Prior Custom Cash" } }
            val priorId = afterPriorAdd.input.priorYearStatements.first { p -> p.labelEn == "Prior Custom Cash" }.id
            viewModel.savePriorStatementLine(PriorStatementType.BS_ASSETS, "Prior Cash Updated", "ரொக்கம்", Money.ofRupees(12_500), editingId = priorId)
            val afterPriorEdit = awaitSettled { it.input.priorYearStatements.singleOrNull { p -> p.id == priorId }?.amount == Money.ofRupees(12_500) }
            assertEquals(1, afterPriorEdit.input.priorYearStatements.count { p -> p.id == priorId })

            viewModel.saveScalar(OpeningKind.CASH_OB, "9900", "Edit check")
            val afterScalarAdd = awaitSettled { it.input.openingBalances.any { ob -> ob.kind == OpeningKind.CASH_OB } }
            val cashObId = afterScalarAdd.input.openingBalances.first { it.kind == OpeningKind.CASH_OB }.id
            viewModel.deleteHeadOpening(cashObId, "Cash O/B")
            awaitSettled { it.input.openingBalances.none { ob -> ob.id == cashObId } }

            cancelAndIgnoreRemainingEvents()
        }
    }
}
