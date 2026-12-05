package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.Sch6BaseProfitMode
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.ValidationConfirmation
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden dataset test suite for TPD 728 (2024-25).
 * NOTE: Expected figures are hand-computed independently of the engine and tagged:
 * [Tpd728GoldenDataset.STATUS_BANNER].
 */
class GoldenDatasetEngineTest {

    private fun h(sysKey: String): String =
        SystemHeadSeeds.deterministicHeadId(Tpd728GoldenDataset.SOCIETY_ID, sysKey)

    @Test
    fun `TPD 728 golden dataset matches hand-computed totals across all schedules and statements`() {
        val input = Tpd728GoldenDataset.buildInput()
        val result = AuditEngine.compute(input)

        // All 10 blocking checks pass
        assertFalse(result.checkReport.hasBlockingFailures) {
            "Expected all checks to pass, failures: " +
                result.checkReport.items.filter { it.status == CheckStatus.FAIL }
                    .joinToString { "${it.checkId}: ${it.messageEn}" }
        }
        assertTrue(result.checkReport.canExportFinalReport)

        // Schedule 1 – Trading Expenses
        val sch1 = result.schedules.getValue(ScheduleId.SCH_1_TRADING_EXPENSES)
        assertEquals(Money.ofRupees(16_000), sch1.totalA)
        assertEquals(Money.ofRupees(800), sch1.totalB)
        assertEquals(Money.ofRupees(16_800), sch1.totalAPlusB)
        assertEquals(Money.ofRupees(1_200), sch1.totalC)
        assertEquals(Money.ofRupees(15_600), sch1.totalClosingOrTotal)

        // Schedule 2 – E&C Expenses (includes 72,000 salary - 2,000 bank error reversal + bank comm + free milk + society shares)
        val sch2 = result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES)
        assertEquals(Money.ofRupees(1_12_000), sch2.totalA)
        assertEquals(Money.ofRupees(12_900), sch2.totalB)
        assertEquals(Money.ofRupees(1_24_900), sch2.totalAPlusB)
        assertEquals(Money.ofRupees(15_800), sch2.totalC)
        assertEquals(Money.ofRupees(1_09_100), sch2.totalClosingOrTotal)

        // Schedule 3 – Misc Income
        val sch3 = result.schedules.getValue(ScheduleId.SCH_3_MISC_INCOME)
        assertEquals(Money.ofRupees(14_000), sch3.totalA)
        assertEquals(Money.ofRupees(2_500), sch3.totalB)
        assertEquals(Money.ofRupees(16_500), sch3.totalAPlusB)
        assertEquals(Money.ofRupees(1_500), sch3.totalC)
        assertEquals(Money.ofRupees(15_000), sch3.totalClosingOrTotal)

        // Schedule 4 – Sundry Creditors (includes Union deduction rows: LastYear A, CurYear B, Paid C = A+B-Due, Closing Due)
        val sch4 = result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS)
        assertEquals(Money.ofRupees(1_02_000), sch4.totalA)
        assertEquals(Money.ofRupees(18_51_200), sch4.totalB)
        assertEquals(Money.ofRupees(19_53_200), sch4.totalAPlusB)
        assertEquals(Money.ofRupees(18_34_500), sch4.totalC)
        assertEquals(Money.ofRupees(1_18_700), sch4.totalClosingOrTotal)
        assertEquals("Milk purchase payable", sch4.rows.first().labelEn)
        assertEquals(Money.ofRupees(94_000), sch4.rows.first().closingOrTotal)

        // Schedule 5 – Sundry Debtors (Union deductions post ONLY Current Year to Col B)
        val sch5 = result.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS)
        assertEquals(Money.ofRupees(1_15_000), sch5.totalA)
        assertEquals(Money.ofRupees(17_61_400), sch5.totalB)
        assertEquals(Money.ofRupees(18_76_400), sch5.totalAPlusB)
        assertEquals(Money.ofRupees(17_33_400), sch5.totalC)
        assertEquals(Money.ofRupees(1_43_000), sch5.totalClosingOrTotal)
        assertEquals("Union milk sales", sch5.rows.first().labelEn)
        assertEquals(Money.ofRupees(15_65_400), sch5.rows.first().colC)
        assertEquals(Money.ofRupees(1_10_000), sch5.rows.first().closingOrTotal)

        // Schedule 6 – Net Profit Share
        val sch6 = result.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE)
        assertEquals(Money.ofRupees(25_000), sch6.totalA)
        assertEquals(Money.ofRupees(1_60_000), sch6.totalB)
        assertEquals(Money.ofRupees(23_000), sch6.totalC)
        assertEquals(Money.ofRupees(77_000), sch6.totalClosingOrTotal) // PAYABLE heads only

        // Schedule 7 – Reserves and Funds
        val sch7 = result.schedules.getValue(ScheduleId.SCH_7_RESERVES_FUNDS)
        assertEquals(Money.ofRupees(2_40_000), sch7.totalA)
        assertEquals(Money.ofRupees(85_000), sch7.totalB)
        assertEquals(Money.ofRupees(3_25_000), sch7.totalAPlusB)
        assertEquals(Money.ofRupees(4_000), sch7.totalC)
        assertEquals(Money.ofRupees(3_21_000), sch7.totalClosingOrTotal)

        // Schedule 8 – Fixed Deposits
        val sch8 = result.schedules.getValue(ScheduleId.SCH_8_FIXED_DEPOSITS)
        assertEquals(Money.ofRupees(2_50_000), sch8.totalA) // O/B
        assertEquals(Money.ofRupees(1_00_000), sch8.totalB) // Placed
        assertEquals(Money.ofRupees(50_000), sch8.totalC)   // Matured
        assertEquals(Money.ofRupees(3_00_000), sch8.totalClosingOrTotal) // C/B

        // Day Book & Bank Cash Balances
        assertEquals(Money.ofRupees(2_500), result.dayBookCashOb)
        assertEquals(Money.ofRupees(20_57_200), result.dayBookReceiptsTotal)
        assertEquals(Money.ofRupees(20_53_100), result.dayBookPaymentsTotal)
        assertEquals(Money.ofRupees(6_600), result.dayBookCashCb)

        assertEquals(Money.ofRupees(1_90_000), result.bankOb)
        assertEquals(Money.ofRupees(16_35_600), result.bankDebitsTotal)
        assertEquals(Money.ofRupees(15_64_400), result.bankCreditsTotal)
        assertEquals(Money.ofRupees(1_18_800), result.bankCb)

        // Union Reconciliation
        val union = result.unionReconciliation
        assertEquals(Money.ofRupees(88_500), union.netLastYearReceivableA)
        assertEquals(Money.ofRupees(14_44_400), union.netCurrentYearReceivableB)
        assertEquals(Money.ofRupees(1_02_500), union.netPendingDueC)
        assertEquals(Money.ofRupees(14_30_400), union.calculatedUnionReceipt)
        assertEquals(Money.ofRupees(14_30_400), union.bankEnteredUnionReceipt)
        assertEquals(Money.ZERO, union.receiptDifference)
        assertEquals(Money.ofRupees(1_83_000), union.netSettledDeductions)
        assertEquals(Money.ofRupees(48_000), union.netSettledAdditions)
        assertEquals(Money.ofRupees(15_65_400), union.grossUnionDueCleared)

        // R&C Statement
        assertEquals(Money.ofRupees(73_79_900), result.rcReceiptsTotal)
        assertEquals(Money.ofRupees(73_79_900), result.rcChargesTotal)

        // Trading Account
        assertEquals(Money.ofRupees(19_50_200), result.tradingTotal)
        assertEquals(Money.ofRupees(1_31_600), result.grossProfit)
        assertEquals(Money.ZERO, result.grossLoss)

        // Profit and Loss Account
        assertEquals(Money.ofRupees(1_46_600), result.plTotal)
        assertEquals(Money.ofRupees(20_500), result.netProfit)
        assertEquals(Money.ZERO, result.netLoss)

        // Balance Sheet (including separate Undivided Profit earlier & Net Profit of the year lines)
        assertEquals(Money.ofRupees(7_25_900), result.bsLiabilitiesTotal)
        assertEquals(Money.ofRupees(7_25_900), result.bsAssetsTotal)
        val earlierProfitLine = result.bsLiabilities.first { it.lineKey == StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER }
        val currentProfitLine = result.bsLiabilities.first { it.lineKey == StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR }
        assertEquals(Money.ofRupees(40_000), earlierProfitLine.currentAmount)
        assertEquals(Money.ofRupees(20_500), currentProfitLine.currentAmount)
    }

    @Test
    fun `posting traces allow drill-down from schedule cells back to source entries`() {
        val result = AuditEngine.compute(Tpd728GoldenDataset.buildInput())
        val sch2 = result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES)
        val salaryRow = sch2.rows.first { it.headId == h(SystemHeadKeys.SCH2_SALARY) }
        val traces = result.postingLines.filter { it.id in salaryRow.tracePostingLineIds }

        // 72,000 Day Book Salary + (-2,000) Bank returned error reversal = 70,000
        assertEquals(2, traces.size)
        assertTrue(traces.any { it.sourceEntryId == "db-p-sal" && it.signedAmount == Money.ofRupees(72_000) })
        assertTrue(traces.any { it.sourceEntryId == "bk-c-rev" && it.signedAmount == Money.ofRupees(-2_000) })
    }

    @Test
    fun `edit propagation updates all dependent schedules and statements immediately`() {
        val base = Tpd728GoldenDataset.buildInput()
        val updatedDayBook = base.dayBookEntries.map {
            if (it.id == "db-p-rent") it.copy(amount = Money.ofRupees(15_000)) else it // +3,000 rent paid
        }
        val res = AuditEngine.compute(base.copy(dayBookEntries = updatedDayBook))

        assertEquals(Money.ofRupees(3_600), res.dayBookCashCb) // 6,600 - 3,000
        assertEquals(Money.ofRupees(1_15_000), res.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalA)
        assertEquals(Money.ofRupees(17_500), res.netProfit) // 20,500 - 3,000
        assertEquals(Money.ofRupees(7_22_900), res.bsAssetsTotal)
        assertEquals(Money.ofRupees(7_22_900), res.bsLiabilitiesTotal)
        assertEquals(res.rcReceiptsTotal, res.rcChargesTotal)
        assertFalse(res.checkReport.hasBlockingFailures)
    }

    @Test
    fun `negative tests block report on union mismatch, sch6 over-limit, unmapped Other, and unconfirmed negative debtor`() {
        val base = Tpd728GoldenDataset.buildInput()

        // 1. Union difference != 0 blocks Check #5
        val wrongUnionBank = base.copy(
            bankEntries = base.bankEntries.map {
                if (it.id == "bk-c-uni") it.copy(amount = Money.ofRupees(14_00_000)) else it
            },
        )
        val rUnion = AuditEngine.compute(wrongUnionBank)
        assertEquals(CheckStatus.FAIL, rUnion.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }.status)
        assertFalse(rUnion.checkReport.canExportFinalReport)

        // 2. Sch 6 ΣB > Undivided Profit O/B blocks Check #8
        val overDivided = base.copy(
            schedule6Rows = base.schedule6Rows + Schedule6Row(
                id = "s6-extra",
                yearId = Tpd728GoldenDataset.YEAR_ID,
                headId = h(SystemHeadKeys.SCH6_MEMBERS_BONUS),
                mode = Sch6EntryMode.AMOUNT,
                valueScaled = Money.ofRupees(90_000).paise, // pushes total above 2,00,000
                headType = Sch6HeadType.PAYABLE,
            ),
        )
        val rSch6 = AuditEngine.compute(
            overDivided.copy(
                schedule6Rows = base.schedule6Rows.map {
                    if (it.id == "s6-mb") it.copy(valueScaled = Money.ofRupees(90_000).paise) else it
                },
            ),
        )
        assertEquals(CheckStatus.FAIL, rSch6.checkReport.items.first { it.checkId == CheckIds.CHK_8_SCH6_LIMIT }.status)
        assertFalse(rSch6.checkReport.canExportFinalReport)

        // 3. Unmapped Others entry blocks Check #10
        val unmappedOther = base.copy(
            dayBookEntries = base.dayBookEntries + DayBookEntry(
                id = "db-unmapped",
                yearId = Tpd728GoldenDataset.YEAR_ID,
                part = DayBookPart.PAYMENT,
                category = DayBookCategory.P2_OTHER,
                headId = h(SystemHeadKeys.SCH2_STATIONERY),
                customTargetSchedule = null,
                customTargetColumn = null,
                amount = Money.ofRupees(100),
            ),
        )
        val rUnmapped = AuditEngine.compute(unmappedOther)
        assertEquals(CheckStatus.FAIL, rUnmapped.checkReport.items.first { it.checkId == CheckIds.CHK_10_UNMAPPED }.status)

        // 4. Negative debtor requires confirmation (Check #9), passes when confirmed with exact signature
        val negDebtorHead = h(SystemHeadKeys.SCH5_MEMBER_ADVANCE)
        val withNegDebtor = base.copy(
            dayBookEntries = base.dayBookEntries + DayBookEntry(
                id = "db-over-recover",
                yearId = Tpd728GoldenDataset.YEAR_ID,
                part = DayBookPart.RECEIPT,
                category = DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED,
                headId = negDebtorHead,
                amount = Money.ofRupees(20_000), // O/B 8,000 + Paid 10,000 - Rec (6,000+20,000) = -8,000
            ),
        )
        val rNegUnconfirmed = AuditEngine.compute(withNegDebtor)
        assertEquals(CheckStatus.FAIL, rNegUnconfirmed.checkReport.items.first { it.checkId == CheckIds.CHK_9_NEGATIVE_PARTY }.status)

        val rNegConfirmed = AuditEngine.compute(
            withNegDebtor.copy(
                confirmations = listOf(
                    ValidationConfirmation(
                        id = "conf-1",
                        yearId = Tpd728GoldenDataset.YEAR_ID,
                        checkId = CheckIds.CHK_9_NEGATIVE_PARTY,
                        targetKey = negDebtorHead,
                        snapshotSignature = Money.ofRupees(-8_000).paise.toString(),
                        confirmedAtEpochMs = 100L,
                    ),
                ),
            ),
        )
        assertEquals(CheckStatus.PASS, rNegConfirmed.checkReport.items.first { it.checkId == CheckIds.CHK_9_NEGATIVE_PARTY }.status)
        assertTrue(rNegConfirmed.checkReport.canExportFinalReport)
    }

    @Test
    fun `posting_rules markdown generator documents every rule from PostingRuleTable`() {
        val md = PostingRuleTable.generatePostingRulesMarkdown()
        assertTrue(md.contains("Posting Rules Reference"))
        assertTrue(md.contains("MILK_PURCHASE"))
        assertTrue(md.contains("UNION_DED_SPLIT_ANNA"))
        assertTrue(md.contains("BANK_C_RETURNED_REVERSAL"))
        assertTrue(md.contains("10/11"))
    }

    @Test
    fun `sch6 percentage residual push rounds exact 100 percent divisions without losing paise`() {
        val base = Tpd728GoldenDataset.buildInput(
            assumptions = AccountingAssumptions(
                sch6PercentRoundingMode = com.mpcs.audit.core.model.assumptions.Sch6PercentRoundingMode.PUSH_RESIDUAL_WHEN_100_PCT,
            ),
        )
        // Base = 2,00,000.01 (odd paise) split 33.33% + 33.33% + 33.34% = 100.00%
        val oddInput = base.copy(
            year = base.year.copy(sch6BaseOverride = Money(2_00_000_01L)),
            schedule6Rows = listOf(
                Schedule6Row("p1", base.year.id, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT, 3333L, Sch6HeadType.RETAINED),
                Schedule6Row("p2", base.year.id, h(SystemHeadKeys.SCH6_BUILDING_FUND), Sch6EntryMode.PERCENT, 3333L, Sch6HeadType.RETAINED),
                Schedule6Row("p3", base.year.id, h(SystemHeadKeys.SCH6_MEMBERS_BONUS), Sch6EntryMode.PERCENT, 3334L, Sch6HeadType.PAYABLE),
            ),
            dayBookEntries = base.dayBookEntries.filterNot { it.category == DayBookCategory.P2F_NET_PROFIT_SHARE_PAID },
        )
        // Note: overridden base > O/B by 1 paisa, test with base <= O/B (1,99,999.99):
        val withinOb = oddInput.copy(year = oddInput.year.copy(sch6BaseOverride = Money(1_99_999_99L)))
        val res = AuditEngine.compute(withinOb)
        assertEquals(Money(1_99_999_99L), res.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE).totalB)
        assertEquals(res.rcReceiptsTotal, res.rcChargesTotal)
        assertEquals(res.bsLiabilitiesTotal, res.bsAssetsTotal)
    }

    @Test
    fun `extra milk sale OTHER maintains R and C and Balance Sheet balance across all counter targets`() {
        val base = Tpd728GoldenDataset.buildInput()
        val extraHead = com.mpcs.audit.core.model.domain.Head(
            id = "extra-milk-sale-head",
            societyId = Tpd728GoldenDataset.SOCIETY_ID,
            nameEn = "School Milk Sale",
            nameTa = "பள்ளி பால் விற்பனை",
            schedule = ScheduleId.MILK_SALE,
            kind = com.mpcs.audit.core.model.domain.HeadKind.MILK_SALE,
            isSystem = false,
            sortOrder = 99,
            matchKey = "school milk sale",
        )
        com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget.entries.forEach { target ->
            val counterHeadId = when (target) {
                com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget.DEBTOR_SCH5 -> h(SystemHeadKeys.SCH5_MEMBER_ADVANCE)
                com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget.EXPENSE_SCH2 -> h(SystemHeadKeys.SCH2_FREE_MILK_EMPLOYEES)
                else -> null
            }
            val input = base.copy(
                heads = base.heads + extraHead,
                milkSales = base.milkSales + com.mpcs.audit.core.model.domain.MilkSale(
                    id = "ms-other-$target",
                    yearId = base.year.id,
                    saleType = com.mpcs.audit.core.model.domain.MilkSaleType.OTHER,
                    headId = extraHead.id,
                    customCounterTarget = target,
                    customCounterHeadId = counterHeadId,
                    litres = com.mpcs.audit.core.model.types.Litres(100_00L),
                    amount = Money.ofRupees(5_000),
                ),
            )
            val res = AuditEngine.compute(input)
            assertEquals(res.rcReceiptsTotal, res.rcChargesTotal, "R&C failed for counterTarget=$target")
            assertEquals(res.bsLiabilitiesTotal, res.bsAssetsTotal, "BS failed for counterTarget=$target")
            assertFalse(res.checkReport.hasBlockingFailures, "Checks failed for counterTarget=$target")
        }
    }

    @Test
    fun `engine recomputes 500-row society in well under 300ms and exports golden review markdown`() {
        val base = Tpd728GoldenDataset.buildInput()
        val extraEntries = (1..500).map { i ->
            DayBookEntry(
                id = "perf-$i",
                yearId = base.year.id,
                part = DayBookPart.PAYMENT,
                category = DayBookCategory.P2B_EC_EXPENSE,
                headId = h(SystemHeadKeys.SCH2_STATIONERY),
                amount = Money.ofRupees(10),
            )
        }
        val largeInput = base.copy(dayBookEntries = base.dayBookEntries + extraEntries)
        // Warm-up call
        AuditEngine.compute(largeInput)
        val t0 = System.nanoTime()
        AuditEngine.compute(largeInput)
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
        assertTrue(elapsedMs < 300L, "Expected < 300ms for 500+ rows, took ${elapsedMs}ms")

        val goldenResult = AuditEngine.compute(base)
        val reviewMd = AuditMarkdownExporter.exportReadableTables(base, goldenResult, Tpd728GoldenDataset.STATUS_BANNER)
        assertTrue(reviewMd.contains("73,79,900.00"))
        assertTrue(reviewMd.contains("7,25,900.00"))
        val outFile = if (java.io.File("../../settings.gradle.kts").exists()) {
            java.io.File("../../GOLDEN_TPD728_REVIEW.md")
        } else {
            java.io.File("build/GOLDEN_TPD728_REVIEW.md")
        }
        outFile.writeText(reviewMd, Charsets.UTF_8)
    }
}
