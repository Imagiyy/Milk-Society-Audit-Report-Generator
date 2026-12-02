package com.mpcs.audit.feature.union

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
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import java.math.BigDecimal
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
class UnionViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: UnionViewModel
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
        val society = repository.createSociety("TPD 910", "Union VM Test", "ஒன்றிய சோதனை")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = UnionViewModel(useCases)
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
    fun `union three sections x-of-y split bank difference trace undo unmapped and lock enforcement`() = runBlocking {
        val unionSalesHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_UNION_MILK_SALES)
        val cattleFeedHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_CATTLE_FEED)
        val annaMemberHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_ANNA_FUND_MEMBER)
        val annaSocHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY)

        useCases.saveMilkSale(
            MilkSale(
                id = "ms-u1",
                yearId = yearId,
                saleType = MilkSaleType.UNION_COW,
                headId = unionSalesHeadId,
                litres = Litres.of(BigDecimal.valueOf(1000)),
                amount = Money.ofRupees(50_000),
            ),
        )
        useCases.saveBankEntry(
            BankEntry("bk-u1", yearId, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, unionSalesHeadId, amount = Money.ofRupees(40_000)),
        )

        val (previewMem, previewSoc) = viewModel.previewSplit(Money.ofRupees(10_000), 3, 10)
        assertEquals(Money.ofRupees(3_000), previewMem)
        assertEquals(Money.ofRupees(7_000), previewSoc)
        assertTrue(viewModel.describeCategoryPosting(UnionLineCategory.DED_PURCHASE_CATTLE_FEED).isNotEmpty())
        assertTrue(viewModel.categoryPostingSummary(UnionLineCategory.DED_PURCHASE_CATTLE_FEED).first.isNotBlank())

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            awaitSettled()

            // Unmapped ADD_OTHER emits Error event
            viewModel.events.test {
                viewModel.saveUnionLine(
                    UnionLine("bad-u", yearId, UnionSection.CURRENT_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_OTHER, unionSalesHeadId, Money.ofRupees(100)),
                )
                assertTrue(awaitItem() is UnionEvent.Error)
                cancelAndIgnoreRemainingEvents()
            }

            // Add Last-Year cattle feed deduction (2,000), Current-Year x/y split (10,000: 3/10 member, 7/10 society), and Pending Due (5,000)
            viewModel.saveUnionLine(
                UnionLine("ul-ly", yearId, UnionSection.LAST_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, cattleFeedHeadId, Money.ofRupees(2_000)),
            )
            viewModel.saveUnionLine(
                UnionLine(
                    id = "ul-split",
                    yearId = yearId,
                    section = UnionSection.CURRENT_YEAR,
                    direction = UnionDirection.DEDUCTION,
                    category = UnionLineCategory.DED_SPLIT_OTHER,
                    headId = annaMemberHeadId,
                    amount = Money.ofRupees(10_000),
                    splitNumerator = 3,
                    splitDenominator = 10,
                    memberHeadId = annaMemberHeadId,
                    societyHeadId = annaSocHeadId,
                ),
            )
            viewModel.savePendingDue(Money.ofRupees(5_000))

            val settled = awaitSettled {
                it.input.unionLines.size == 2 && it.input.unionPendingDue == Money.ofRupees(5_000)
            }
            // Calculated union receipt: A(-2,000) + B(50,000 - 10,000 = 40,000) - C(5,000) = 33,000; Bank = 40,000 -> Diff = -7,000
            assertEquals(Money.ofRupees(33_000), settled.result.unionReconciliation.calculatedUnionReceipt)
            assertEquals(Money(-7_000_00L), settled.result.unionReconciliation.receiptDifference)
            assertEquals(
                Money.ofRupees(7_000),
                settled.result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalA,
            )
            assertTrue(viewModel.tracesForSourceIds(setOf("ul-split")).isNotEmpty())
            assertTrue(viewModel.tracesForTargetArea(PostingTargetArea.BANK_UNION_CROSS_CHECK).isNotEmpty())

            // Edit existing Union line in-place (33,000 + 2,000 - 4,000 = 31,000)
            viewModel.saveUnionLine(
                UnionLine("ul-ly", yearId, UnionSection.LAST_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, cattleFeedHeadId, Money.ofRupees(4_000)),
            )
            val afterEdit = awaitSettled {
                it.input.unionLines.firstOrNull { ul -> ul.id == "ul-ly" }?.amount == Money.ofRupees(4_000)
            }
            assertEquals(2, afterEdit.input.unionLines.size)
            assertEquals(Money.ofRupees(31_000), afterEdit.result.unionReconciliation.calculatedUnionReceipt)

            // Delete & Undo
            viewModel.events.test {
                viewModel.deleteUnionLine("ul-ly", "Cattle Feed")
                assertTrue(awaitItem() is UnionEvent.Deleted)
                cancelAndIgnoreRemainingEvents()
            }
            val afterDel = awaitSettled { it.input.unionLines.size == 1 }
            assertEquals(Money.ofRupees(35_000), afterDel.result.unionReconciliation.calculatedUnionReceipt)

            viewModel.undoDelete()
            val afterUndo = awaitSettled { it.input.unionLines.size == 2 }
            assertEquals(Money.ofRupees(31_000), afterUndo.result.unionReconciliation.calculatedUnionReceipt)

            // Close year -> mutations must emit Error
            repository.setYearStatus(yearId, AuditYearStatus.CLOSED)
            val lockedState = awaitSettled { it.input.year.isLocked }
            assertTrue(lockedState.input.year.isLocked)

            viewModel.events.test {
                viewModel.savePendingDue(Money.ofRupees(100))
                assertTrue(awaitItem() is UnionEvent.Error)
                viewModel.saveUnionLine(
                    UnionLine("ul-locked", yearId, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, cattleFeedHeadId, Money.ofRupees(100)),
                )
                assertTrue(awaitItem() is UnionEvent.Error)
                viewModel.deleteUnionLine("ul-ly", "Cattle Feed")
                assertTrue(awaitItem() is UnionEvent.Error)
                cancelAndIgnoreRemainingEvents()
            }

            cancelAndIgnoreRemainingEvents()
        }
    }
}
