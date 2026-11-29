package com.mpcs.audit.feature.statements

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StatementsViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: StatementsViewModel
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
        val society = repository.createSociety("TPD 920", "Statements VM Test", "கணக்கு சோதனை")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = StatementsViewModel(useCases, repository)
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
    fun `statements expose balanced RC Trading PL BalanceSheet comparative prior amounts and posting traces`() = runBlocking {
        val cowPurchHead = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.MILK_PURCHASE_COW)
        val milkCredHead = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE)
        val localSaleHead = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.MILK_SALE_LOCAL)

        useCases.saveScalarOpeningBalance(yearId, OpeningKind.CASH_OB, Money.ofRupees(10_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.SHARE_CAPITAL_OB, Money.ofRupees(10_000))
        useCases.saveMilkPurchase(
            MilkPurchase("mp-s1", yearId, cowPurchHead, milkCredHead, Litres(500_00L), Money.ofRupees(18_000)),
        )
        useCases.saveMilkSale(
            MilkSale("ms-s1", yearId, MilkSaleType.LOCAL, localSaleHead, litres = Litres(500_00L), amount = Money.ofRupees(22_000)),
        )
        useCases.savePriorStatementLine(
            PriorYearStatementLine(
                id = "prior-cash",
                yearId = yearId,
                statementType = PriorStatementType.BS_ASSETS,
                headId = null,
                lineKey = StatementLineKeys.BS_ASSET_CASH_IN_HAND,
                labelEn = "Cash in hand",
                labelTa = "கையில் உள்ள ரொக்கம்",
                sortOrder = 1,
                amount = Money.ofRupees(9_500),
            ),
        )

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            val settled = awaitSettled { it.input.milkSales.size == 1 && it.input.priorYearStatements.isNotEmpty() }
            val result = settled.result
            assertEquals(result.rcReceiptsTotal, result.rcChargesTotal)
            assertEquals(result.bsLiabilitiesTotal, result.bsAssetsTotal)
            assertEquals(Money.ofRupees(4_000), result.grossProfit)
            assertEquals(Money.ofRupees(4_000), result.netProfit)

            val cashLine = result.bsAssets.first { it.lineKey == StatementLineKeys.BS_ASSET_CASH_IN_HAND }
            assertEquals(Money.ofRupees(32_000), cashLine.currentAmount)
            assertEquals(Money.ofRupees(9_500), cashLine.priorAmount)

            val milkPurchaseLine = result.tradingExpenditure.first { it.lineKey == "tr_purchases" }
            val traces = viewModel.resolveTraces(milkPurchaseLine.tracePostingLineIds)
            assertTrue(traces.isNotEmpty())
            assertTrue(traces.any { it.amount == Money.ofRupees(18_000) })
            val rcPurchaseLine = result.rcCharges.first { it.headId == cowPurchHead }
            assertEquals(Money.ofRupees(18_000), rcPurchaseLine.currentAmount)
            assertTrue(viewModel.resolveTraces(rcPurchaseLine.tracePostingLineIds).isNotEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
