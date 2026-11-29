package com.mpcs.audit.feature.schedules

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SchedulesViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: SchedulesViewModel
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
        val society = repository.createSociety("TPD 911", "Schedules VM Test", "அட்டவணை சோதனை")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = SchedulesViewModel(useCases)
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
    fun `schedules colB LF Sch6 cap retained payable FD stock override manual items and closed year lock`() = runBlocking {
        val salaryHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH2_SALARY)
        val reserveHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH6_RESERVE_FUND)
        val bonusHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH6_EMPLOYEES_BONUS)
        val fdHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH8_FIXED_DEPOSIT)
        val feedStockHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_CATTLE_FEED)

        useCases.saveScalarOpeningBalance(yearId, OpeningKind.UNDIVIDED_PROFIT_OB, Money.ofRupees(10_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.FIXED_ASSETS_OB, Money.ofRupees(25_000))
        useCases.saveDayBookEntry(
            DayBookEntry("db-sal", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, salaryHeadId, amount = Money.ofRupees(2_500)),
        )

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            awaitSettled { it.input.dayBookEntries.size == 1 }

            // Col B + LF No + Col A Posting Trace
            viewModel.saveDueColB(ScheduleId.SCH_2_EC_EXPENSES, salaryHeadId, Money.ofRupees(1_500))
            viewModel.saveLfNumber(ScheduleId.SCH_2_EC_EXPENSES, salaryHeadId, "42")
            val afterSch2 = awaitSettled {
                it.result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalB == Money.ofRupees(1_500)
            }
            val salRow = afterSch2.result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).rows.first { it.headId == salaryHeadId }
            assertEquals("42", salRow.lfNumber)
            assertEquals(Money.ofRupees(2_500), salRow.colA)
            assertEquals(Money.ofRupees(4_000), salRow.colAPlusB)
            assertTrue(
                viewModel.tracesForScheduleColumn(
                    ScheduleId.SCH_2_EC_EXPENSES,
                    salaryHeadId,
                    ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                    salRow.tracePostingLineIds,
                ).isNotEmpty(),
            )

            // Sch 6 cap exceeded returns "EXCESS:..."
            val capErr = viewModel.saveSchedule6RowResult(
                Schedule6Row("s6-too-much", yearId, reserveHeadId, Sch6EntryMode.AMOUNT, Money.ofRupees(12_000).paise, Sch6HeadType.RETAINED),
            )
            assertTrue(capErr != null && capErr.startsWith("EXCESS:"))

            // Valid Retained (20% = 2,000) + Payable (3,000)
            assertNull(
                viewModel.saveSchedule6RowResult(
                    Schedule6Row("s6-res", yearId, reserveHeadId, Sch6EntryMode.PERCENT, 2000L, Sch6HeadType.RETAINED),
                ),
            )
            assertNull(
                viewModel.saveSchedule6RowResult(
                    Schedule6Row("s6-bon", yearId, bonusHeadId, Sch6EntryMode.AMOUNT, Money.ofRupees(3_000).paise, Sch6HeadType.PAYABLE),
                ),
            )
            val afterSch6 = awaitSettled { it.input.schedule6Rows.size == 2 }
            val sch6 = afterSch6.result.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE)
            val sch7 = afterSch6.result.schedules.getValue(ScheduleId.SCH_7_RESERVES_FUNDS)
            assertEquals(Money.ofRupees(5_000), sch6.totalB)
            assertEquals(Money.ofRupees(3_000), sch6.totalClosingOrTotal)
            assertEquals(Money.ofRupees(2_000), sch7.totalB)

            // Sch 8 FD + delete + undo
            viewModel.saveFixedDeposit(
                FixedDeposit("fd-1", yearId, fdHeadId, "DCCB Madurai", "FD-77", Money.ofRupees(10_000), Money.ofRupees(5_000), Money.ofRupees(2_000)),
            )
            val afterFd = awaitSettled { it.input.fixedDeposits.size == 1 }
            assertEquals(Money.ofRupees(13_000), afterFd.result.schedules.getValue(ScheduleId.SCH_8_FIXED_DEPOSITS).totalClosingOrTotal)

            viewModel.events.test {
                viewModel.deleteFixedDeposit("fd-1", "FD-77")
                assertTrue(awaitItem() is SchedulesEvent.DeletedFd)
                cancelAndIgnoreRemainingEvents()
            }
            awaitSettled { it.input.fixedDeposits.isEmpty() }
            viewModel.undoDeleteFixedDeposit()
            awaitSettled { it.input.fixedDeposits.size == 1 }

            // Closing stock override + delete + undo
            viewModel.saveStockItem(
                StockItem("st-c1", yearId, feedStockHeadId, "Cattle Feed", "தீவனம்", 1000L, Money.ofRupees(50), Money.ofRupees(650), isOverrideValue = true, isOpening = false),
            )
            val afterStock = awaitSettled { it.input.stockItems.size == 1 }
            assertEquals(
                Money.ofRupees(650),
                afterStock.result.bsAssets.first { it.lineKey == StatementLineKeys.BS_ASSET_CLOSING_STOCK }.currentAmount,
            )

            viewModel.events.test {
                viewModel.deleteStockItem("st-c1", "Cattle Feed")
                assertTrue(awaitItem() is SchedulesEvent.DeletedStock)
                cancelAndIgnoreRemainingEvents()
            }
            awaitSettled { it.input.stockItems.isEmpty() }
            viewModel.undoDeleteStockItem()
            awaitSettled { it.input.stockItems.size == 1 }

            // Manual Adjustments
            viewModel.events.test {
                viewModel.saveManualAdjustments(Money.ofRupees(2_500), Money.ofRupees(500), Money.ofRupees(1_000))
                assertTrue(awaitItem() is SchedulesEvent.ManualAdjustmentsSaved)
                cancelAndIgnoreRemainingEvents()
            }
            val afterMan = awaitSettled { it.input.manualAdjustments.depreciation == Money.ofRupees(2_500) }
            assertEquals(
                Money.ofRupees(22_500),
                afterMan.result.bsAssets.first { it.lineKey == StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET }.currentAmount,
            )

            // Close year -> read-only enforced across all mutations
            repository.setYearStatus(yearId, AuditYearStatus.CLOSED)
            awaitSettled { it.input.year.isLocked }

            val lockedRes1 = viewModel.saveSchedule6RowResult(
                Schedule6Row("s6-locked", yearId, bonusHeadId, Sch6EntryMode.AMOUNT, Money.ofRupees(100).paise, Sch6HeadType.PAYABLE),
            )
            assertTrue(!lockedRes1.isNullOrBlank())

            viewModel.events.test {
                viewModel.saveDueColB(ScheduleId.SCH_2_EC_EXPENSES, salaryHeadId, Money.ofRupees(999))
                assertTrue(awaitItem() is SchedulesEvent.Error)
                viewModel.saveLfNumber(ScheduleId.SCH_2_EC_EXPENSES, salaryHeadId, "99")
                assertTrue(awaitItem() is SchedulesEvent.Error)
                viewModel.saveManualAdjustments(Money.ZERO, Money.ZERO, Money.ZERO)
                assertTrue(awaitItem() is SchedulesEvent.Error)
                cancelAndIgnoreRemainingEvents()
            }

            cancelAndIgnoreRemainingEvents()
        }
    }
}
