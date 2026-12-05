package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleInput
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UnionSch45AndSchedule9Test {

    private val socId = "soc-u459"
    private val yearId = "yr-u459"
    private fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)

    private fun baseInput(
        heads: List<Head> = SystemHeadSeeds.createForSociety(socId),
        openingBalances: List<OpeningBalance> = emptyList(),
        priorLines: List<PriorYearStatementLine> = emptyList(),
        unionLines: List<UnionLine> = emptyList(),
        scheduleInputs: List<ScheduleInput> = emptyList(),
        milkSales: List<MilkSale> = listOf(
            MilkSale("ms-u", yearId, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), litres = Litres(1000_00L), amount = Money.ofRupees(50_000)),
        ),
        unionPending: Money = Money.ofRupees(10_000),
        bankUnionReceipt: Money,
    ): AuditInput = AuditInput(
        society = Society(socId, "U459", "Union Sch9 MPCS", "சங்கம்", 1L, 1L),
        year = AuditYear(yearId, socId, "2024-25", "2024-04-01", "2025-03-31", AuditYearStatus.DRAFT, assumptions = AccountingAssumptions(), createdAtEpochMs = 1L, updatedAtEpochMs = 1L),
        heads = heads,
        scheduleRowConfigs = emptyList(),
        openingBalances = openingBalances,
        priorYearStatements = priorLines,
        milkPurchases = emptyList(),
        milkSales = milkSales,
        dayBookEntries = emptyList(),
        bankEntries = listOf(
            BankEntry("bk-u", yearId, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = bankUnionReceipt),
        ),
        unionPendingDue = unionPending,
        unionLines = unionLines,
        scheduleInputs = scheduleInputs,
        schedule6Rows = emptyList(),
        stockItems = emptyList(),
        fixedDeposits = emptyList(),
        manualAdjustments = ManualAdjustments(yearId),
        confirmations = emptyList(),
    )

    @Test
    fun `union deductions populate Sch 4 (A, B, Paid C = A+B-Due, Due) and ONLY current year posts to Sch 5 Paid (B)`() {
        // Union O/B = 20,000; Union Sales = 50,000; Union Pending = 10,000
        // Cattle Feed Deductions: LastYear (A)=3,000, CurrentYear (B)=12,000, Pending (Due)=2,000 -> Settled Paid = 13,000
        // Calculated Union Bank receipt = (20,000 - 3,000) + (50,000 - 12,000) - (10,000 - 2,000) = 17,000 + 38,000 - 8,000 = 47,000
        val feedHead = h(SystemHeadKeys.SCH5_CATTLE_FEED)
        val tdsHead = h(SystemHeadKeys.SCH5_TDS_Q)
        val flagHead = h(SystemHeadKeys.SCH1_FLAG_DAY)

        val input = baseInput(
            openingBalances = listOf(
                OpeningBalance("ob-uni", yearId, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), Money.ofRupees(20_000)),
                OpeningBalance("ob-sc", yearId, OpeningKind.SHARE_CAPITAL_OB, null, Money.ofRupees(17_000)),
                // Backing Prior BS Creditors includes Union Last Year 3,000 (while manual SCH4_CREDITOR_OB does not duplicate it)
            ),
            unionLines = listOf(
                UnionLine("ly-cf", yearId, UnionSection.LAST_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, feedHead, Money.ofRupees(3_000)),
                UnionLine("cy-cf", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, feedHead, Money.ofRupees(12_000)),
                UnionLine("pd-cf", yearId, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, feedHead, Money.ofRupees(2_000)),
                UnionLine("cy-tds", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_TDS_Q, tdsHead, Money.ofRupees(1_500)),
                UnionLine("cy-flag", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_FLAG_DAY, flagHead, Money.ofRupees(500)),
            ),
            // Receipt = 47,000 - 1,500 - 500 = 45,000
            bankUnionReceipt = Money.ofRupees(45_000),
        )

        val result = AuditEngine.compute(input)

        val sch4Feed = result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows.single { it.headId == feedHead }
        assertEquals(Money.ofRupees(3_000), sch4Feed.colA)          // Last year due = 3,000
        assertEquals(Money.ofRupees(12_000), sch4Feed.colB)         // Current year received = 12,000
        assertEquals(Money.ofRupees(13_000), sch4Feed.colC)         // Paid = A + B - Due = 3,000 + 12,000 - 2,000 = 13,000
        assertEquals(Money.ofRupees(2_000), sch4Feed.closingOrTotal) // Current year due = Pending 2,000

        val sch4Tds = result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows.single { it.headId == tdsHead }
        assertEquals(Money.ZERO, sch4Tds.colA)
        assertEquals(Money.ofRupees(1_500), sch4Tds.colB)
        assertEquals(Money.ofRupees(1_500), sch4Tds.colC)
        assertEquals(Money.ZERO, sch4Tds.closingOrTotal)

        // Flag Day (Trade expense) must stay in Sch 1 only (A1)
        assertNull(result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows.firstOrNull { it.headId == flagHead })
        val sch1Flag = result.schedules.getValue(ScheduleId.SCH_1_TRADING_EXPENSES).rows.single { it.headId == flagHead }
        assertEquals(Money.ofRupees(500), sch1Flag.colA)

        // Schedule 5 Debtors: ONLY Current Year (12,000) posts to Col B for Cattle Feed (NOT Last Year 3,000, NOT Pending -2,000!)
        val sch5Feed = result.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows.single { it.headId == feedHead }
        assertEquals(Money.ofRupees(12_000), sch5Feed.colB)
        assertEquals(Money.ofRupees(12_000), sch5Feed.closingOrTotal)

        val sch5Tds = result.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows.single { it.headId == tdsHead }
        assertEquals(Money.ofRupees(1_500), sch5Tds.colB)

        // R&C, Trading, Union, Check #6 BS Balance, Check #7 internal Opening Agreement must all pass!
        assertEquals(result.rcReceiptsTotal, result.rcChargesTotal)
        assertEquals(result.bsLiabilitiesTotal, result.bsAssetsTotal)
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_1_RC_BALANCE }.status)
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }.status)
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_6_BS_BALANCE }.status)
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }.status)
    }

    @Test
    fun `Schedule 9 Non-Statutory Reserves seeds 7 Tamil heads, posts B to P&L Exp and C to P&L Inc, and Check 7 matches Prior BS total`() {
        val baseHeads = SystemHeadSeeds.createForSociety(socId)
        val sch9Heads = baseHeads.filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES }
        assertEquals(7, sch9Heads.size)
        val expectedTamilNames = setOf(
            "தளவாடங்களின் மீதான தேய்மான ஒதுக்கீடு",
            "பழுதடைந்த தளவாடங்களின் மீதான தேய்மான ஒதுக்கீடு",
            "இருப்பு குறைவு தளவாடங்கள்",
            "வரவேண்டிய இனங்களின் மீதான ஒதுக்கீடு",
            "ஒன்றிய பங்கு முதலீடு",
            "தரம் குறைந்த பாலின் மதிப்பு",
            "பால் குறைவு படி மதிப்பிற்கான ஒதுக்கீடு",
        )
        assertEquals(expectedTamilNames, sch9Heads.map { it.nameTa }.toSet())

        val hDepEquip = h(SystemHeadKeys.SCH9_EQUIP_DEPRECIATION)
        val hUnionShare = h(SystemHeadKeys.SCH9_UNION_SHARE_INVESTMENT)
        val manualOther = Head(
            id = "sch9-manual-other",
            societyId = socId,
            nameEn = "Special Equipment Reserve",
            nameTa = "சிறப்பு தளவாட ஒதுக்கீடு",
            schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
            kind = HeadKind.NON_STATUTORY_RESERVE,
            isSystem = false,
            sortOrder = 99,
            matchKey = "special equipment reserve",
        )

        // Opening Balance: Cash O/B 60,000 == Non-Statutory Reserves O/B (40,000 + 20,000 = 60,000)
        // Schedule 9 activity: B Made = 15,000 + 5,000 = 20,000; C Released = 6,000 + 2,000 = 8,000
        // Closing Sch 9 = 60,000 + 20,000 - 8,000 = 72,000
        val input = baseInput(
            heads = baseHeads + manualOther,
            openingBalances = listOf(
                OpeningBalance("ob-cash", yearId, OpeningKind.CASH_OB, null, Money.ofRupees(60_000)),
                OpeningBalance("ob-nsr-1", yearId, OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB, hDepEquip, Money.ofRupees(40_000)),
                OpeningBalance("ob-nsr-2", yearId, OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB, hUnionShare, Money.ofRupees(20_000)),
            ),
            priorLines = listOf(
                PriorYearStatementLine("pr-a-cash", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_IN_HAND, "Cash in hand", "கைரொக்கம்", 1, Money.ofRupees(60_000)),
                PriorYearStatementLine("pr-l-nsr", yearId, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES, "Non-Statutory Reserves", "சட்டப்பூர்வமற்ற காப்பு நிதிகள்", 1, Money.ofRupees(60_000)),
            ),
            scheduleInputs = listOf(
                ScheduleInput("si-b1", yearId, ScheduleId.SCH_9_NON_STATUTORY_RESERVES, hDepEquip, ScheduleColumn.COL_9B_RESERVATION_MADE, Money.ofRupees(15_000)),
                ScheduleInput("si-c1", yearId, ScheduleId.SCH_9_NON_STATUTORY_RESERVES, hDepEquip, ScheduleColumn.COL_9C_RESERVATION_RELEASED, Money.ofRupees(6_000)),
                ScheduleInput("si-b2", yearId, ScheduleId.SCH_9_NON_STATUTORY_RESERVES, manualOther.id, ScheduleColumn.COL_9B_RESERVATION_MADE, Money.ofRupees(5_000)),
                ScheduleInput("si-c2", yearId, ScheduleId.SCH_9_NON_STATUTORY_RESERVES, hUnionShare, ScheduleColumn.COL_9C_RESERVATION_RELEASED, Money.ofRupees(2_000)),
            ),
            unionPending = Money.ZERO,
            milkSales = emptyList(),
            bankUnionReceipt = Money.ZERO,
        )

        val res = AuditEngine.compute(input)

        val sch9 = res.schedules.getValue(ScheduleId.SCH_9_NON_STATUTORY_RESERVES)
        assertEquals(3, sch9.rows.size)
        assertEquals(Money.ofRupees(60_000), sch9.totalA)
        assertEquals(Money.ofRupees(20_000), sch9.totalB)
        assertEquals(Money.ofRupees(8_000), sch9.totalC)
        assertEquals(Money.ofRupees(72_000), sch9.totalClosingOrTotal)

        // P&L Expenditure includes B = 20,000; P&L Income includes C = 8,000
        assertEquals(Money.ofRupees(20_000), res.plExpenditure.single { it.lineKey == "pl_non_stat_res_made" }.currentAmount)
        assertEquals(Money.ofRupees(8_000), res.plIncome.single { it.lineKey == "pl_non_stat_res_released" }.currentAmount)

        // Net Loss = 20,000 - 8,000 = 12,000 -> BS Assets = Cash 60,000 + Net Loss 12,000 = 72,000
        assertEquals(Money.ofRupees(12_000), res.netLoss)

        // Single consolidated BS Liability line "Non-Statutory Reserves" = 72,000 (Prior = 60,000)
        val bsNsr = res.bsLiabilities.single { it.lineKey == StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES }
        assertEquals(Money.ofRupees(72_000), bsNsr.currentAmount)
        assertEquals(Money.ofRupees(60_000), bsNsr.priorAmount)

        assertEquals(res.rcReceiptsTotal, res.rcChargesTotal)
        assertEquals(res.bsLiabilitiesTotal, res.bsAssetsTotal)
        assertFalse(res.checkReport.hasBlockingFailures)

        // Check #7 must FAIL when Prior BS "Non-Statutory Reserves" differs from sum(Sch 9 O/B A)
        val mismatched = input.copy(
            priorYearStatements = input.priorYearStatements.map {
                if (it.lineKey == StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES) it.copy(amount = Money.ofRupees(55_000)) else it
            },
        )
        val misRes = AuditEngine.compute(mismatched)
        val chk7 = misRes.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }
        assertEquals(CheckStatus.FAIL, chk7.status)
        assertTrue(chk7.messageEn.contains("Non-Statutory Reserves"))
    }
}

