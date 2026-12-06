package com.mpcs.audit.desktop

import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopAppControllerTest {

    private lateinit var dbFile: File
    private lateinit var storage: DesktopSqliteStorage
    private lateinit var controller: DesktopAppController

    @Before
    fun setup() {
        dbFile = File.createTempFile("desktop_vm_", ".db")
        storage = DesktopSqliteStorage(
            dbFile.absolutePath,
            ioDispatcher = Dispatchers.Unconfined,
            computeDispatcher = Dispatchers.Unconfined,
        )
        controller = DesktopAppController(
            storage,
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            ioDispatcher = Dispatchers.Unconfined,
            computeDispatcher = Dispatchers.Unconfined,
        )
    }

    @After
    fun teardown() {
        controller.shutdown()
        storage.close()
        dbFile.delete()
    }

    @Test
    fun `create society year close and export PDF`() = runBlocking {
        controller.createSociety("DEM01", "Demo Milk Society", "மாதிரி பால் சங்கம்")
        delay(80)
        val socId = controller.state.value.selectedSocietyId
        assertNotNull(socId)

        controller.createYear(socId, "2024-25", "2024-04-01", "2025-03-31")
        delay(80)
        assertNotNull(controller.state.value.selectedYearId)
        assertNotNull(controller.state.value.auditResult)

        controller.closeSelectedYear()
        delay(80)
        assertEquals(AuditYearStatus.CLOSED, controller.state.value.selectedYear?.status)

        val outPdf = File.createTempFile("ctrl_out_", ".pdf")
        try {
            controller.exportReportPdf(outPdf, ExportScope.FullBundle, AppLanguage.BILINGUAL, allowDraft = true)
            delay(800)
            assertTrue(outPdf.exists() && outPdf.length() > 5_000)
        } finally {
            outPdf.delete()
        }
    }

    @Test
    fun `pin lock and language toggle update state`() = runBlocking {
        controller.setAppLanguage(AppLanguage.TA)
        delay(60)
        assertEquals(AppLanguage.TA, controller.state.value.settings.appLanguage)

        controller.setPin("4321")
        delay(60)
        assertTrue(controller.state.value.hasPin)

        controller.lockNow()
        assertTrue(controller.state.value.isLocked)
        assertFalse(controller.unlockWithPin("0000"))
        assertTrue(controller.unlockWithPin("4321"))
        assertFalse(controller.state.value.isLocked)
    }

    @Test
    fun `milk edit-delete, daybook P2_OTHER-R1_OTHER, and opening subheads compute accurately`() = runBlocking {
        controller.createSociety("DEM02", "Feature Verify Society", "சிறப்பு சரிபார்ப்பு சங்கம்")
        delay(80)
        val socId = requireNotNull(controller.state.value.selectedSocietyId)
        controller.createYear(socId, "2024-25", "2024-04-01", "2025-03-31")
        delay(80)

        val heads = controller.state.value.auditInput?.heads.orEmpty()
        val milkPurchHead = heads.first { it.systemKey == SystemHeadKeys.MILK_PURCHASE_COW }.id
        val milkCredHead = heads.first { it.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE }.id
        val milkSaleHead = heads.first { it.systemKey == SystemHeadKeys.MILK_SALE_LOCAL }.id

        // 1. Milk Purchase Edit & Delete
        controller.saveMilkPurchase(milkPurchHead, milkCredHead, "100", "4000")
        delay(60)
        val mpId = controller.state.value.auditInput!!.milkPurchases.single().id
        controller.saveMilkPurchase(milkPurchHead, milkCredHead, "120", "4800", editingId = mpId)
        delay(60)
        assertEquals(Money.ofRupees(4_800), controller.state.value.auditInput!!.milkPurchases.single().amount)
        controller.deleteMilkPurchase(mpId)
        delay(60)
        assertTrue(controller.state.value.auditInput!!.milkPurchases.isEmpty())

        // Milk Sale Edit & Delete
        controller.saveMilkSale(MilkSaleType.LOCAL, milkSaleHead, "50", "2500")
        delay(60)
        val msId = controller.state.value.auditInput!!.milkSales.single().id
        controller.saveMilkSale(MilkSaleType.LOCAL, milkSaleHead, "60", "3000", editingId = msId)
        delay(60)
        assertEquals(Money.ofRupees(3_000), controller.state.value.auditInput!!.milkSales.single().amount)
        controller.deleteMilkSale(msId)
        delay(60)
        assertTrue(controller.state.value.auditInput!!.milkSales.isEmpty())

        // 2. Day Book P2_OTHER -> Sch 1 & Sch 2, R1_OTHER -> Sch 3 with notes
        val sch1OtherHead = heads.first { it.systemKey == SystemHeadKeys.SCH1_OTHER_EXPENSES }.id
        val sch2OtherHead = heads.first { it.systemKey == SystemHeadKeys.SCH2_OTHER_EXPENSES }.id
        val sch3OtherHead = heads.first { it.systemKey == SystemHeadKeys.SCH3_OTHER_INCOMES }.id
        controller.addDayBookEntry(
            DayBookPart.PAYMENT, DayBookCategory.P2_OTHER, sch1OtherHead, "1500", "Filter pads",
            ScheduleId.SCH_1_TRADING_EXPENSES, ScheduleColumn.COL_A_PAID_OR_RECEIVED,
        )
        controller.addDayBookEntry(
            DayBookPart.PAYMENT, DayBookCategory.P2_OTHER, sch2OtherHead, "2200", "Repair bill",
            ScheduleId.SCH_2_EC_EXPENSES, ScheduleColumn.COL_A_PAID_OR_RECEIVED,
        )
        controller.addDayBookEntry(
            DayBookPart.RECEIPT, DayBookCategory.R1_OTHER, sch3OtherHead, "900", "Scrap sale",
            ScheduleId.SCH_3_MISC_INCOME, ScheduleColumn.COL_A_PAID_OR_RECEIVED,
        )
        delay(80)
        val resAfterDb = controller.state.value.auditResult!!
        assertEquals(Money.ofRupees(1_500), resAfterDb.schedules.getValue(ScheduleId.SCH_1_TRADING_EXPENSES).totalA)
        assertEquals(Money.ofRupees(2_200), resAfterDb.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalA)
        assertEquals(Money.ofRupees(900), resAfterDb.schedules.getValue(ScheduleId.SCH_3_MISC_INCOME).totalA)

        // 3. Opening Balance: Union Net receivable A, Milk Purchase Net payable A, and Other with Note
        val unionHead = heads.first { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES }.id
        val cattleFeedHead = heads.first { it.systemKey == SystemHeadKeys.SCH5_CATTLE_FEED }.id
        controller.saveOpeningBalance(OpeningKind.SCH5_DEBTOR_OB, unionHead, "55000", note = "Union OB")
        controller.saveOpeningBalance(OpeningKind.SCH5_DEBTOR_OB, cattleFeedHead, "10000", note = "Feed OB")
        controller.saveUnionPendingDue("12000")
        controller.saveOpeningBalance(OpeningKind.SCH4_CREDITOR_OB, milkCredHead, "42000", note = "Milk OB")
        controller.saveOpeningBalance(OpeningKind.SCH4_CREDITOR_OB, null, "3300", note = "Vendor X", isOtherSubHead = true)
        delay(80)
        val resAfterOb = controller.state.value.auditResult!!
        assertEquals(Money.ofRupees(55_000), resAfterOb.unionReconciliation.netLastYearReceivableA)
        assertEquals(Money.ofRupees(45_300), resAfterOb.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).totalA)
        assertTrue(resAfterOb.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows.any { it.labelEn == "Vendor X" })

        // Verify R&C and Balance Sheet single-head aggregation (no per-head Sch 1-5 sub-items)
        assertEquals(1, resAfterOb.rcCharges.count { it.lineKey.startsWith("rc_chg_sch1") })
        assertEquals(1, resAfterOb.rcCharges.count { it.lineKey.startsWith("rc_chg_sch2") })
        assertEquals(1, resAfterOb.rcReceipts.count { it.lineKey.startsWith("rc_rec_sch3") })
        assertEquals(1, resAfterOb.bsLiabilities.count { it.lineKey.startsWith(StatementLineKeys.BS_LIAB_CREDITOR_PREFIX) })
        assertEquals(1, resAfterOb.bsAssets.count { it.lineKey.startsWith(StatementLineKeys.BS_ASSET_DEBTOR_PREFIX) })
        assertEquals(
            Money.ofRupees(22_000),
            resAfterOb.bsAssets.single { it.lineKey == StatementLineKeys.BS_ASSET_SUNDRY_DEBTORS }.currentAmount,
        )

        // 4. Union Line Add, Edit in-place & Delete
        val feedHead = heads.first { it.systemKey == SystemHeadKeys.SCH5_CATTLE_FEED }.id
        controller.saveUnionLine(UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, feedHead, "2000")
        delay(60)
        val ulId = controller.state.value.auditInput!!.unionLines.single().id
        controller.saveUnionLine(UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, feedHead, "3500", editingId = ulId)
        delay(60)
        assertEquals(1, controller.state.value.auditInput!!.unionLines.size)
        assertEquals(Money.ofRupees(3_500), controller.state.value.auditInput!!.unionLines.single().amount)
        controller.deleteUnionLine(ulId)
        delay(60)
        assertTrue(controller.state.value.auditInput!!.unionLines.isEmpty())

        // 5. Opening Fixed Deposit (custom Sch 8 sub-heading) & Stock Edit / Delete
        controller.saveFixedDeposit("", "SBI", "FD-88", "25000", "0", "0", customSubHeadNote = "Building Reserve FD")
        delay(60)
        val fdId = controller.state.value.auditInput!!.fixedDeposits.single().id
        controller.saveFixedDeposit("", "SBI", "FD-88", "30000", "0", "0", editingId = fdId, customSubHeadNote = "Building Reserve FD")
        delay(60)
        assertEquals(Money.ofRupees(30_000), controller.state.value.auditInput!!.fixedDeposits.single().ob)
        controller.deleteFixedDeposit(fdId)
        delay(60)
        assertTrue(controller.state.value.auditInput!!.fixedDeposits.isEmpty())

        // 6. Schedule 9 – Non-Statutory Reserves + Prior BS Non-Statutory total
        val sch9Equip = heads.first { it.systemKey == SystemHeadKeys.SCH9_EQUIP_DEPRECIATION }.id
        controller.saveSchedule9Row(sch9Equip, "10000", "4000", "1500")
        controller.savePriorBsNonStatutoryReserves("10000")
        delay(80)
        val resAfterS9 = controller.state.value.auditResult!!
        val sch9 = resAfterS9.schedules.getValue(ScheduleId.SCH_9_NON_STATUTORY_RESERVES)
        assertEquals(Money.ofRupees(12_500), sch9.totalClosingOrTotal)
        assertEquals(Money.ofRupees(4_000), resAfterS9.plExpenditure.single { it.lineKey == "pl_non_stat_res_made" }.currentAmount)
        assertEquals(Money.ofRupees(1_500), resAfterS9.plIncome.single { it.lineKey == "pl_non_stat_res_released" }.currentAmount)
        val bsNsr = resAfterS9.bsLiabilities.single { it.lineKey == StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES }
        assertEquals(Money.ofRupees(12_500), bsNsr.currentAmount)
        assertEquals(Money.ofRupees(10_000), bsNsr.priorAmount)
    }

    @Test
    fun `multi-bank accounts, furnitures, share investments, daybook bank links, and union 5 rupee tolerance`() = runBlocking {
        controller.createSociety("MBK1", "MultiBank Co-op", "பல வங்கி")
        delay(60)
        val socId = controller.state.value.selectedSocietyId!!
        controller.createYear(socId, "2024-25", "2024-04-01", "2025-03-31")
        delay(60)

        controller.addBankAccount("Indian Bank Branch 2", "இந்தியன் வங்கி 2")
        delay(60)
        val bank2Head = controller.state.value.auditInput!!.heads.first { it.nameEn == "Indian Bank Branch 2" }

        // Separate Asset O/Bs + Multi-Bank O/Bs
        controller.saveOpeningBalance(OpeningKind.BANK_OB, bank2Head.id, "12000")
        controller.saveOpeningBalance(OpeningKind.FURNITURES_OB, null, "8000")
        controller.saveOpeningBalance(OpeningKind.SHARE_INVESTMENT_OB, null, "5000")
        controller.saveOpeningBalance(OpeningKind.FIXED_ASSETS_OB, null, "15000")
        delay(60)

        // DayBook Bank Withdrawn & Cash Deposit automatically targeting Bank 2
        controller.addDayBookEntry(DayBookPart.RECEIPT, DayBookCategory.R1E_BANK_WITHDRAWN, bank2Head.id, "2000", "wd")
        controller.addDayBookEntry(DayBookPart.PAYMENT, DayBookCategory.P2K_BANK_CASH_DEPOSIT, bank2Head.id, "1000", "dep")
        // Union receipt within 5 rupees (10,000 vs 9,996 = Rs.4 diff)
        val unionSaleHead = controller.state.value.auditInput!!.heads.first { it.systemKey == SystemHeadKeys.MILK_SALE_UNION_COW }.id
        val unionDebtorHead = controller.state.value.auditInput!!.heads.first { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES }.id
        val bank1Id = controller.state.value.auditInput!!.heads.first { it.systemKey == SystemHeadKeys.BANK_PRIMARY }.id
        controller.saveMilkSale(MilkSaleType.UNION_COW, unionSaleHead, "200", "10000")
        controller.addBankEntry(BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, unionDebtorHead, "9996", "Union Chq", bankHeadId = bank1Id)
        delay(80)

        val res = controller.state.value.auditResult!!
        assertEquals(2, res.bankAccounts.size)
        val b2 = res.bankAccounts.single { it.bankHeadId == bank2Head.id }
        assertEquals(Money.ofRupees(12_000), b2.openingBalance)
        assertEquals(Money.ofRupees(1_000), b2.creditsTotal)
        assertEquals(Money.ofRupees(2_000), b2.debitsTotal)
        assertEquals(Money.ofRupees(11_000), b2.closingBalance)
        assertEquals(Money.ofRupees(8_000), res.bsAssets.single { it.lineKey == StatementLineKeys.BS_ASSET_FURNITURES_NET }.currentAmount)
        assertEquals(Money.ofRupees(5_000), res.bsAssets.single { it.lineKey == StatementLineKeys.BS_ASSET_SHARE_INVESTMENTS }.currentAmount)
        assertEquals(Money.ofRupees(4), res.unionPaymentDifferencePosted)
        assertEquals(CheckStatus.PASS, res.checkReport.items.first { it.checkId == com.mpcs.audit.core.engine.CheckIds.CHK_5_UNION_RECEIPT }.status)
    }
}

