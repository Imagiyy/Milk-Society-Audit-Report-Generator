package com.mpcs.audit.feature.report

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.export.ExportFormat
import com.mpcs.audit.core.export.ExportMode
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import java.util.zip.ZipFile

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReportViewModelTest {

    private lateinit var context: Context
    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var useCases: AuditWorkspaceUseCases
    private lateinit var viewModel: ReportViewModel
    private lateinit var societyId: String
    private lateinit var yearId: String

    @Before
    fun setup() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AuditRepository(db)
        useCases = AuditWorkspaceUseCases(db, repository)
        val society = repository.createSociety("TPD 930", "Report VM Test", "அறிக்கை சோதனை")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        societyId = society.id
        yearId = year.id
        viewModel = ReportViewModel(context, useCases, repository)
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
    fun `final export blocked when checks fail draft xlsx permitted language persists and final xlsx succeeds once checks pass`() = runBlocking {
        // Unbalanced opening (Cash 5,000 != Share Capital 0) -> Check 6 fails
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.CASH_OB, Money.ofRupees(5_000))

        viewModel.bindYear(yearId)
        viewModel.liveState.test {
            val failing = awaitSettled { it.input.openingBalances.size == 1 }
            assertFalse(failing.result.checkReport.canExportFinalReport)

            // Final export blocked when checks fail (both PDF and XLSX)
            viewModel.events.test {
                viewModel.exportReport(ExportFormat.PDF, allowDraft = false)
                assertTrue(awaitItem() is ReportEvent.Error)
                viewModel.exportReport(ExportFormat.XLSX, allowDraft = false)
                assertTrue(awaitItem() is ReportEvent.Error)

                // Draft XLSX succeeds and marks DRAFT
                viewModel.exportReport(ExportFormat.XLSX, allowDraft = true)
                val ev = awaitItem() as ReportEvent.Exported
                assertEquals(ExportMode.DRAFT, ev.file.mode)
                assertTrue(ev.file.file.exists())
                cancelAndIgnoreRemainingEvents()
            }

            // Switch report language to Tamil -> persists to AppSettings
            viewModel.selectReportLanguage(AppLanguage.TA)
            assertEquals(AppLanguage.TA, repository.observeSettings(AppLanguage.EN).first().reportLanguage)

            // Balance O/B + add Milk sale/purchase -> all checks pass
            val cowPurchHead = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.MILK_PURCHASE_COW)
            val milkCredHead = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE)
            val localSaleHead = SystemHeadSeeds.deterministicHeadId(societyId, SystemHeadKeys.MILK_SALE_LOCAL)
            useCases.saveScalarOpeningBalance(yearId, OpeningKind.SHARE_CAPITAL_OB, Money.ofRupees(5_000))
            useCases.saveMilkPurchase(MilkPurchase("mp-r1", yearId, cowPurchHead, milkCredHead, Litres(100_00L), Money.ofRupees(4_000)))
            useCases.saveMilkSale(MilkSale("ms-r1", yearId, MilkSaleType.LOCAL, localSaleHead, litres = Litres(100_00L), amount = Money.ofRupees(4_600)))

            val ready = awaitSettled { it.result.checkReport.canExportFinalReport && it.input.milkSales.size == 1 }
            assertTrue(ready.result.checkReport.canExportFinalReport)

            viewModel.events.test {
                viewModel.exportReport(ExportFormat.XLSX, allowDraft = false)
                val ev = awaitItem() as ReportEvent.Exported
                assertEquals(ExportMode.FINAL, ev.file.mode)
                assertEquals(AppLanguage.TA, ev.file.language)
                assertTrue(
                    "Exported file must live under app cache reports dir: ${ev.file.file.absolutePath}",
                    ev.file.file.absolutePath.startsWith(java.io.File(context.cacheDir, "reports").absolutePath),
                )
                ZipFile(ev.file.file).use { zip ->
                    val rcXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet3.xml")).bufferedReader().readText()
                    assertTrue(rcXml.contains("வரவுகள்"))
                    assertFalse(rcXml.contains("Total – Receipts"))
                }

                // Individual statement export (Profit & Loss)
                viewModel.selectExportScope(com.mpcs.audit.core.export.ExportScope.ProfitAndLoss)
                viewModel.exportReport(ExportFormat.XLSX, allowDraft = false)
                val singleEv = awaitItem() as ReportEvent.Exported
                assertEquals(1, singleEv.file.pageCount)
                assertTrue(singleEv.file.file.name.contains("_pl_"))
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }
}

