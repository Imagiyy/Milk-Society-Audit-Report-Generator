package com.mpcs.audit.feature.bank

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
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BankViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: BankViewModel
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
        val society = repository.createSociety("TPD 904", "Bank VM Test", "வங்கி சோதனை")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = BankViewModel(useCases)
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
    fun `bank union credit error reversal trace delete undo and unmapped guard work`() = runBlocking {
        val unionHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH5_UNION_MILK_SALES)
        val salaryHeadId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH2_SALARY)

        useCases.saveScalarOpeningBalance(yearId, OpeningKind.BANK_OB, Money.ofRupees(10_000))
        useCases.saveDayBookEntry(
            DayBookEntry("db-sal", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, salaryHeadId, amount = Money.ofRupees(10_000)),
        )

        var unmappedBlocked = false
        try {
            useCases.saveBankEntry(
                BankEntry("bad-bk", yearId, BankSide.CREDIT, BankCategory.C_OTHER, unionHeadId, null, null, Money.ofRupees(500)),
            )
        } catch (_: IllegalArgumentException) {
            unmappedBlocked = true
        }
        assertTrue(unmappedBlocked)

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            awaitSettled()

            viewModel.saveEntry(
                editingId = null,
                side = BankSide.CREDIT,
                category = BankCategory.C_UNION_BILL_PAYMENT,
                headId = unionHeadId,
                customTargetSchedule = null,
                customTargetColumn = null,
                amount = Money.ofRupees(45_000),
                note = "Union bill NEFT",
            )
            val afterUnion = awaitSettled { it.input.bankEntries.size == 1 }
            assertEquals(Money.ofRupees(55_000), afterUnion.result.bankCb)
            assertEquals(Money.ofRupees(45_000), afterUnion.result.unionReconciliation.bankEnteredUnionReceipt)

            // Bank error reversal (-2,000 on Salary Sch 2 A)
            viewModel.saveEntry(
                editingId = null,
                side = BankSide.CREDIT,
                category = BankCategory.C_PAYMENT_RETURNED_ERROR,
                headId = salaryHeadId,
                customTargetSchedule = ScheduleId.SCH_2_EC_EXPENSES,
                customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                amount = Money.ofRupees(2_000),
                note = "Chq bounce reversal",
            )
            val afterRev = awaitSettled { it.input.bankEntries.size == 2 }
            assertEquals(Money.ofRupees(57_000), afterRev.result.bankCb)
            assertEquals(Money.ofRupees(8_000), afterRev.result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalA)
            assertTrue(viewModel.tracesForIds(afterRev.result.postingLines.map { it.id }).isNotEmpty())

            val revId = afterRev.input.bankEntries.first { it.category == BankCategory.C_PAYMENT_RETURNED_ERROR }.id
            viewModel.events.test {
                viewModel.deleteEntry(revId, "Salary Reversal")
                assertTrue(awaitItem() is BankEvent.Deleted)
                cancelAndIgnoreRemainingEvents()
            }
            val afterDel = awaitSettled { it.input.bankEntries.size == 1 }
            assertEquals(Money.ofRupees(10_000), afterDel.result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalA)

            viewModel.undoDelete()
            val afterUndo = awaitSettled { it.input.bankEntries.size == 2 }
            assertEquals(Money.ofRupees(8_000), afterUndo.result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalA)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
