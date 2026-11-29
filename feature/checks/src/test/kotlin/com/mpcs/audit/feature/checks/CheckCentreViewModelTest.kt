package com.mpcs.audit.feature.checks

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
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.OpeningKind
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CheckCentreViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: CheckCentreViewModel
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
        val society = repository.createSociety("TPD 912", "Check Centre VM", "சரிபார்ப்பு சோதனை")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = CheckCentreViewModel(useCases)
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
    fun `negative party confirmation invalidated on amount change export stays blocked translation fix and closed lock`() = runBlocking {
        val milkCredId = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE)
        // Balanced cash O/B vs Share Capital O/B so only Check 9 fails initially, plus custom head missing Tamil
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.CASH_OB, Money.ofRupees(20_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.SHARE_CAPITAL_OB, Money.ofRupees(20_000))
        useCases.saveDayBookEntry(
            DayBookEntry("p1", yearId, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, milkCredId, amount = Money.ofRupees(10_000)),
        )
        val untranslated = useCases.createManualHead(
            societyId = societyId,
            nameEn = "Field Misc",
            nameTa = "",
            primarySchedule = ScheduleId.SCH_2_EC_EXPENSES,
        )

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            val s1 = awaitSettled { it.input.dayBookEntries.size == 1 }
            // All 10 blocking checks + translation warning
            assertTrue(s1.result.checkReport.items.size >= 11)
            assertFalse(s1.result.checkReport.canExportFinalReport)
            assertEquals(CheckStatus.FAIL, s1.result.checkReport.items.first { it.checkId == "CHK_9_NEGATIVE_PARTY" }.status)
            assertEquals(1, viewModel.missingTranslationHeads().size)

            val neg1 = viewModel.negativePartyStatuses().single()
            assertEquals(Money(-10_000_00L), neg1.closingBalance)
            assertFalse(neg1.isConfirmedForCurrentAmount)

            // Confirm at -10,000 -> Check 9 passes and report becomes exportable even with translation WARNING
            viewModel.events.test {
                viewModel.confirmNegativeParty(milkCredId, neg1.closingBalance)
                assertTrue(awaitItem() is CheckCentreEvent.NegativePartyConfirmed)
                cancelAndIgnoreRemainingEvents()
            }
            val s2 = awaitSettled {
                it.result.checkReport.items.first { c -> c.checkId == "CHK_9_NEGATIVE_PARTY" }.status == CheckStatus.PASS
            }
            assertTrue(s2.result.checkReport.canExportFinalReport)
            assertTrue(viewModel.negativePartyStatuses().single().isConfirmedForCurrentAmount)

            // Change negative amount by paying another ₹2,500 -> confirmation must invalidate and block export again!
            useCases.saveDayBookEntry(
                DayBookEntry("p2", yearId, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, milkCredId, amount = Money.ofRupees(2_500)),
            )
            val s3 = awaitSettled { it.input.dayBookEntries.size == 2 }
            assertEquals(CheckStatus.FAIL, s3.result.checkReport.items.first { c -> c.checkId == "CHK_9_NEGATIVE_PARTY" }.status)
            assertFalse(s3.result.checkReport.canExportFinalReport)
            val neg3 = viewModel.negativePartyStatuses().single()
            assertFalse(neg3.isConfirmedForCurrentAmount)
            assertTrue(neg3.wasInvalidatedByAmountChange)

            // Re-confirm new amount and then clear
            viewModel.confirmNegativeParty(milkCredId, neg3.closingBalance)
            awaitSettled {
                it.result.checkReport.items.first { c -> c.checkId == "CHK_9_NEGATIVE_PARTY" }.status == CheckStatus.PASS
            }
            viewModel.clearNegativePartyConfirmation(milkCredId)
            val s4 = awaitSettled {
                it.result.checkReport.items.first { c -> c.checkId == "CHK_9_NEGATIVE_PARTY" }.status == CheckStatus.FAIL
            }
            assertFalse(s4.result.checkReport.canExportFinalReport)

            // Fix missing Tamil translation
            viewModel.events.test {
                viewModel.updateHeadBilingualNames(untranslated.id, "Field Misc", "களச் சில்லறை")
                assertTrue(awaitItem() is CheckCentreEvent.TranslationUpdated)
                cancelAndIgnoreRemainingEvents()
            }
            val s5 = awaitSettled { viewModel.missingTranslationHeads().isEmpty() }
            assertFalse(s5.result.checkReport.hasWarnings)

            // Closed year read-only guard
            repository.setYearStatus(yearId, AuditYearStatus.CLOSED)
            awaitSettled { it.input.year.isLocked }
            viewModel.events.test {
                viewModel.confirmNegativeParty(milkCredId, Money(-12_500_00L))
                assertTrue(awaitItem() is CheckCentreEvent.Error)
                viewModel.updateHeadBilingualNames(untranslated.id, "Field Misc 2", "களச் சில்லறை")
                assertTrue(awaitItem() is CheckCentreEvent.Error)
                cancelAndIgnoreRemainingEvents()
            }

            cancelAndIgnoreRemainingEvents()
        }
    }
}

