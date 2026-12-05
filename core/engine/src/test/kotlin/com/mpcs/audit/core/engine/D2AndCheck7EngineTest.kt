package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class D2AndCheck7EngineTest {

    private fun h(sysKey: String): String =
        SystemHeadSeeds.deterministicHeadId(Tpd728GoldenDataset.SOCIETY_ID, sysKey)

    @Test
    fun `D2 mode balances R and C and Balance Sheet to the paisa with last-year, current-year, and pending Union deductions and additions`() {
        val base = Tpd728GoldenDataset.buildInput()
        // Add odd-paisa custom split and extra pending addition/deduction across all 3 sections
        val extraUnionLines = listOf(
            UnionLine("u-ly-x", base.year.id, UnionSection.LAST_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_KALAIGNAR_FUND, h(SystemHeadKeys.SCH5_KALAIGNAR_FUND), Money(1_234_57L)),
            UnionLine("u-cy-x", base.year.id, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_OTHER, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), Money(10_000_03L), splitNumerator = 3, splitDenominator = 7, memberHeadId = h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), societyHeadId = h(SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY)),
            UnionLine("u-pd-x", base.year.id, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_KALAIGNAR_FUND, h(SystemHeadKeys.SCH5_KALAIGNAR_FUND), Money(234_57L)),
            UnionLine("u-pd-add", base.year.id, UnionSection.PENDING, UnionDirection.ADDITION, UnionLineCategory.ADD_OTHER, h(SystemHeadKeys.SCH4_OMISSION), Money(500_25L), customTargetSchedule = ScheduleId.SCH_4_SUNDRY_CREDITORS, customTargetHeadId = h(SystemHeadKeys.SCH4_OMISSION), customTargetColumn = ScheduleColumn.COL_4B_RECEIVED),
            UnionLine("u-cy-add", base.year.id, UnionSection.CURRENT_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_OTHER, h(SystemHeadKeys.SCH4_OMISSION), Money(1_500_25L), customTargetSchedule = ScheduleId.SCH_4_SUNDRY_CREDITORS, customTargetHeadId = h(SystemHeadKeys.SCH4_OMISSION), customTargetColumn = ScheduleColumn.COL_4B_RECEIVED),
        )
        // Expected shift in calculated Union cash:
        // -D_ly(1234.57) - D_cy(10000.03) + D_pd(234.57) + A_cy(1500.25) - A_pd(500.25) = -10,000.03
        val newUnionReceipt = Money.ofRupees(14_30_400) - Money(10_000_03L)
        val extraLy = Money(1_234_57L)
        val input = base.copy(
            openingBalances = base.openingBalances.map {
                if (it.id == "ob-bank") it.copy(amount = it.amount + extraLy) else it
            },
            priorYearStatements = base.priorYearStatements.map {
                if (it.id == "p-a-bank") it.copy(amount = it.amount + extraLy) else it
            } + com.mpcs.audit.core.model.domain.PriorYearStatementLine(
                id = "p-l-kalaignar-ly",
                yearId = base.year.id,
                statementType = PriorStatementType.BS_LIABILITIES,
                headId = h(SystemHeadKeys.SCH5_KALAIGNAR_FUND),
                lineKey = StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(SystemHeadKeys.SCH5_KALAIGNAR_FUND),
                labelEn = "Kalaignar fund",
                labelTa = "கலைஞர் நிதி",
                sortOrder = 99,
                amount = extraLy,
            ),
            unionLines = base.unionLines + extraUnionLines,
            bankEntries = base.bankEntries.map {
                if (it.id == "bk-c-uni") it.copy(amount = newUnionReceipt) else it
            },
        )

        val result = AuditEngine.compute(input)

        assertEquals(Money.ZERO, result.unionReconciliation.receiptDifference)
        assertEquals(result.rcReceiptsTotal, result.rcChargesTotal)
        assertEquals(result.bsLiabilitiesTotal, result.bsAssetsTotal)
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_1_RC_BALANCE }.status)
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }.status)
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_6_BS_BALANCE }.status)
    }

    @Test
    fun `Check 7 compares net equity when netPriorProfitAndLossOnCarryForward is true while closed year BS keeps lines separate`() {
        val base = Tpd728GoldenDataset.buildInput(
            assumptions = AccountingAssumptions(netPriorProfitAndLossOnCarryForward = true),
            includePriorBsLines = false,
        )
        // Closed year had Undivided Profit earlier = 1,50,000, Net Profit = 80,000, AND Accumulated Loss = 30,000
        // Net equity = (1,50,000 + 80,000) - 30,000 = 2,00,000 (which equals opening UNDIVIDED_PROFIT_OB = 2,00,000!)
        // Total BS prior Assets (incl. 30,000 Accum Loss) = 6,94,000 + 30,000 = 7,24,000;
        // Total BS prior Liab (1,50,000 + 80,000 instead of 2,00,000) = 6,94,000 + 30,000 = 7,24,000.
        val separatePriorLines = Tpd728GoldenDataset.buildInput(includePriorBsLines = true).priorYearStatements
            .filter {
                it.lineKey != StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER &&
                    it.lineKey != StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR
            } + listOf(
            PriorYearStatementLine("p-l-up2", base.year.id, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER, "Undivided Profit of earlier years", "முந்தைய ஆண்டுகளின் பிரிக்கப்படாத இலாபம்", 15, Money.ofRupees(1_50_000)),
            PriorYearStatementLine("p-l-np2", base.year.id, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR, "Net Profit of the year", "நடப்பு ஆண்டு நிகர இலாபம்", 16, Money.ofRupees(80_000)),
            PriorYearStatementLine("p-a-loss2", base.year.id, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_ACCUMULATED_LOSS, "Accumulated Loss", "திரண்ட நட்டம்", 10, Money.ofRupees(30_000)),
        )

        val nettedOpeningInput = base.copy(priorYearStatements = separatePriorLines)
        val passResult = AuditEngine.compute(nettedOpeningInput)
        assertEquals(CheckStatus.PASS, passResult.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }.status)

        // When netPriorProfitAndLossOnCarryForward = false, netted opening (2,00,000 profit / 0 loss) differs from separate (2,30,000 profit / 30,000 loss)
        val unnettedConfigInput = nettedOpeningInput.copy(
            year = nettedOpeningInput.year.copy(
                assumptions = AccountingAssumptions(netPriorProfitAndLossOnCarryForward = false),
            ),
        )
        val failResult = AuditEngine.compute(unnettedConfigInput)
        assertEquals(CheckStatus.FAIL, failResult.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }.status)

        // When un-netted opening matches separate prior lines (2,30,000 profit O/B & 30,000 accum loss O/B), it passes!
        val unnettedMatchingOpening = unnettedConfigInput.copy(
            openingBalances = unnettedConfigInput.openingBalances.map {
                if (it.kind == OpeningKind.UNDIVIDED_PROFIT_OB) it.copy(amount = Money.ofRupees(2_30_000)) else it
            } + OpeningBalance("ob-al", base.year.id, OpeningKind.ACCUMULATED_LOSS_OB, null, Money.ofRupees(30_000)),
        )
        val passUnnetted = AuditEngine.compute(unnettedMatchingOpening)
        assertEquals(CheckStatus.PASS, passUnnetted.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }.status)

        // Verify current closed-year BS keeps Undivided Profit of earlier years and Net Profit of the year separate
        assertTrue(passResult.bsLiabilities.any { it.lineKey == StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER })
        assertTrue(passResult.bsLiabilities.any { it.lineKey == StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR })
    }
}

