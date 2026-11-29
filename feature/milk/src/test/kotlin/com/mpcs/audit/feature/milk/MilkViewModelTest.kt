package com.mpcs.audit.feature.milk

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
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
class MilkViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: MilkViewModel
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
        val society = repository.createSociety("TPD 902", "Milk VM Test", "பால் சோதனை")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = MilkViewModel(useCases)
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
    fun `milk purchase local sale and custom OTHER sale recompute Trading Schedules and auto DayBook`() = runBlocking {
        val cowPurchaseHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.MILK_PURCHASE_COW)
        val localSaleHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.MILK_SALE_LOCAL)
        val otherDebtorHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_MEMBER_ADVANCE)

        // Verify unmapped OTHER sale (null counterTarget OR DEBTOR_SCH5 without counter-head) is blocked
        var unmappedNullTargetBlocked = false
        try {
            useCases.saveMilkSale(
                MilkSale(
                    id = "invalid-other-target",
                    yearId = yearId,
                    saleType = MilkSaleType.OTHER,
                    headId = localSaleHeadId,
                    customCounterTarget = null,
                    customCounterHeadId = null,
                    litres = Litres.of(BigDecimal.valueOf(10)),
                    amount = Money.ofRupees(500),
                ),
            )
        } catch (_: IllegalArgumentException) {
            unmappedNullTargetBlocked = true
        }
        assertTrue(unmappedNullTargetBlocked)

        var unmappedBlocked = false
        try {
            useCases.saveMilkSale(
                MilkSale(
                    id = "invalid-other",
                    yearId = yearId,
                    saleType = MilkSaleType.OTHER,
                    headId = localSaleHeadId,
                    customCounterTarget = MilkSaleCounterTarget.DEBTOR_SCH5,
                    customCounterHeadId = null,
                    litres = Litres.of(BigDecimal.valueOf(10)),
                    amount = Money.ofRupees(500),
                ),
            )
        } catch (_: IllegalArgumentException) {
            unmappedBlocked = true
        }
        assertTrue(unmappedBlocked)

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            awaitSettled()

            viewModel.savePurchase(null, cowPurchaseHeadId, Litres.of(BigDecimal.valueOf(500)), Money.ofRupees(17_500))
            val afterPurchase = awaitSettled { it.input.milkPurchases.size == 1 }
            assertEquals(
                Money.ofRupees(17_500),
                afterPurchase.result.tradingExpenditure.first { it.lineKey == "tr_purchases" }.currentAmount,
            )
            assertEquals(
                Money.ofRupees(17_500),
                afterPurchase.result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).totalB,
            )

            viewModel.saveSale(null, MilkSaleType.LOCAL, localSaleHeadId, null, null, Litres.of(BigDecimal.valueOf(100)), Money.ofRupees(4_200))
            val afterLocal = awaitSettled { it.input.milkSales.size == 1 }
            assertEquals(
                Money.ofRupees(4_200),
                afterLocal.result.tradingIncome.first { it.lineKey == "tr_sales" }.currentAmount,
            )
            val autoReceipts = useCases.extractAutoDayBookRows(afterLocal.input, afterLocal.result, isReceipt = true)
            assertEquals(1, autoReceipts.size)
            assertEquals(Money.ofRupees(4_200), autoReceipts.single().amount)
            assertTrue(viewModel.tracesForIds(autoReceipts.single().tracePostingLineIds).isNotEmpty())

            viewModel.saveSale(
                editingId = null,
                saleType = MilkSaleType.OTHER,
                headId = localSaleHeadId,
                counterTarget = MilkSaleCounterTarget.DEBTOR_SCH5,
                counterHeadId = otherDebtorHeadId,
                litres = Litres.of(BigDecimal.valueOf(30)),
                amount = Money.ofRupees(1_500),
            )
            val afterOther = awaitSettled { it.input.milkSales.size == 2 }
            assertEquals(
                Money.ofRupees(5_700),
                afterOther.result.tradingIncome.first { it.lineKey == "tr_sales" }.currentAmount,
            )
            assertEquals(
                Money.ofRupees(1_500),
                afterOther.result.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).totalB,
            )

            val purchaseId = afterOther.input.milkPurchases.single().id
            viewModel.events.test {
                viewModel.deletePurchase(purchaseId, "Cow Milk")
                assertTrue(awaitItem() is MilkEvent.Deleted)
                cancelAndIgnoreRemainingEvents()
            }
            val afterDelete = awaitSettled { it.input.milkPurchases.isEmpty() }
            assertEquals(
                Money.ZERO,
                afterDelete.result.tradingExpenditure.first { it.lineKey == "tr_purchases" }.currentAmount,
            )

            viewModel.undoLastDelete()
            val afterUndo = awaitSettled { it.input.milkPurchases.size == 1 }
            assertEquals(
                Money.ofRupees(17_500),
                afterUndo.result.tradingExpenditure.first { it.lineKey == "tr_purchases" }.currentAmount,
            )

            cancelAndIgnoreRemainingEvents()
        }
    }
}
