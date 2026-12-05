package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.assumptions.Sch6PercentRoundingMode
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleInput
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.domain.ValidationConfirmation
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * Property-based invariant tests over [NUM_CASES] randomized valid audit inputs
 * using deterministic seed base [BASE_SEED] (case seeds `BASE_SEED + index`).
 *
 * Explicitly exercises:
 * - Profit years AND loss years (Gross Loss / Net Loss)
 * - Negative debtors/creditors (Check #9 unconfirmed vs confirmed)
 * - Zero amounts across entries
 * - Bank error reversals
 * - Retained + Payable Schedule 6 mixes
 * - Multiple FDs (placed & matured)
 * - Opening & Closing stock items
 * - Custom "Others" heads and explicit mapping entries
 */
class PropertyAccountingTest {

    companion object {
        const val NUM_CASES = 200
        const val BASE_SEED = 20240401L
    }

    @Test
    fun `200 randomized audit societies preserve R and C, BS, cash, bank, and Union invariants`() {
        val socId = "prop-soc"
        val yearId = "prop-year"
        val baseHeads = SystemHeadSeeds.createForSociety(socId)
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)

        var profitYearsSeen = 0
        var lossYearsSeen = 0
        var zeroProfitYearsSeen = 0
        var negativePartiesSeen = 0
        var zeroAmountsSeen = 0
        var zeroAmountCasesSeen = 0
        var bankErrorReversalsSeen = 0
        var sch6MixesSeen = 0
        var multiFdCasesSeen = 0
        var openingStockCasesSeen = 0
        var othersHeadCasesSeen = 0

        for (caseIndex in 0 until NUM_CASES) {
            var caseHadZero = false
            val rng = Random(BASE_SEED + caseIndex)
            fun randPaise(maxRupees: Int, allowZero: Boolean = false): Money {
                if (allowZero && rng.nextInt(5) == 0) {
                    zeroAmountsSeen++
                    caseHadZero = true
                    return Money.ZERO
                }
                return Money(rng.nextLong(100L, maxRupees * 100L + 1L))
            }

            // Custom "Others" heads per case
            val otherExpHead = Head("oth-exp-$caseIndex", socId, null, null, "Custom Expense $caseIndex", "பிற செலவு $caseIndex", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, false, 99, null, "custom expense $caseIndex")
            val otherIncHead = Head("oth-inc-$caseIndex", socId, null, null, "Custom Income $caseIndex", "பிற வருமானம் $caseIndex", ScheduleId.SCH_3_MISC_INCOME, HeadKind.INCOME, false, 99, null, "custom income $caseIndex")
            val otherSaleHead = Head("oth-sale-$caseIndex", socId, null, null, "Other Milk Sale $caseIndex", "பிற விற்பனை $caseIndex", ScheduleId.MILK_SALE, HeadKind.MILK_SALE, false, 99, null, "other milk sale $caseIndex")
            val heads = baseHeads + listOf(otherExpHead, otherIncHead, otherSaleHead)

            val forceZeroProfitYear = caseIndex % 50 == 2
            val forceLossYear = !forceZeroProfitYear && caseIndex % 3 == 0

            val cashOb = randPaise(5_000, allowZero = true)
            val bankOb = randPaise(1_00_000)
            val fd1Ob = randPaise(1_50_000)
            val fd2Ob = randPaise(1_00_000)
            val unionOb = randPaise(50_000)
            val faOb = randPaise(1_00_000)
            val stock1Ob = if (forceZeroProfitYear) Money.ofRupees(10_000) else randPaise(25_000)
            val stock2Ob = if (forceZeroProfitYear) Money.ofRupees(5_000) else randPaise(10_000, allowZero = true)
            val closingStockVal = if (forceZeroProfitYear) stock1Ob + stock2Ob else randPaise(25_000)

            val scOb = randPaise(80_000)
            val resOb = randPaise(1_00_000)
            val credOb = randPaise(40_000)
            val dLy = randPaise(5_000, allowZero = true)
            val sch2Ob = if (forceZeroProfitYear) Money.ofRupees(1_000) else randPaise(10_000)
            val totalObAssets = cashOb + bankOb + fd1Ob + fd2Ob + unionOb + faOb + stock1Ob + stock2Ob
            val fixedLiab = scOb + resOb + credOb + sch2Ob + dLy
            val (upOb, accLossOb) = if (totalObAssets >= fixedLiab) {
                (totalObAssets - fixedLiab) to Money.ZERO
            } else {
                Money.ZERO to (fixedLiab - totalObAssets)
            }

            // Force loss year (~32%) and exact zero-profit breakeven year (caseIndex % 50 == 2)
            val cowPurchase = when {
                forceZeroProfitYear -> Money.ofRupees(2_00_000)
                forceLossYear -> randPaise(8_00_000) + Money.ofRupees(5_00_000)
                else -> randPaise(5_00_000)
            }
            val bufPurchase = if (forceZeroProfitYear) Money.ofRupees(50_000) else randPaise(2_00_000)
            val localSale = when {
                forceZeroProfitYear -> Money.ofRupees(25_000)
                forceLossYear -> randPaise(50_000)
                else -> randPaise(1_00_000)
            }
            val unionCowSale = when {
                forceZeroProfitYear -> Money.ofRupees(1_50_000)
                forceLossYear -> randPaise(2_00_000)
                else -> randPaise(5_00_000)
            }
            val unionBufSale = when {
                forceZeroProfitYear -> Money.ofRupees(80_000)
                forceLossYear -> randPaise(80_000)
                else -> randPaise(2_00_000)
            }
            val staffFreeSale = if (forceZeroProfitYear) Money.ZERO else randPaise(5_000, allowZero = true)
            val extraMilkSaleAmt = if (forceZeroProfitYear) Money.ZERO else randPaise(10_000, allowZero = true)
            val unionPending = randPaise(60_000, allowZero = true)

            val aLy = randPaise(2_000, allowZero = true)
            val dCyFeed = randPaise(30_000)
            val dCyAnna = if (forceZeroProfitYear) Money.ofRupees(110) else randPaise(10_000)
            val dCyTds = randPaise(3_000)
            val dCyLn2 = if (forceZeroProfitYear) Money.ofRupees(3_000) else randPaise(4_000)
            val dCyCustomSplit = if (forceZeroProfitYear) Money.ofRupees(80) else randPaise(7_000, allowZero = true)
            val aCyBmc = randPaise(15_000)
            val dPd = randPaise(4_000, allowZero = true)
            val aPd = randPaise(1_500, allowZero = true)

            val expectedUnionCash =
                (unionOb - dLy + aLy) +
                    ((unionCowSale + unionBufSale) - (dCyFeed + dCyAnna + dCyTds + dCyLn2 + dCyCustomSplit) + aCyBmc) -
                    (unionPending - dPd + aPd)

            val canWeldingPaid = if (forceZeroProfitYear) Money.ofRupees(2_000) else randPaise(3_000)
            val salaryPaid = if (forceZeroProfitYear) Money.ofRupees(20_000) else randPaise(40_000) + Money.ofRupees(10_000)
            val otherExpPaid = if (forceZeroProfitYear) Money.ZERO else randPaise(2_500)
            val bankCommPaid = if (forceZeroProfitYear) Money.ZERO else randPaise(500, allowZero = true)
            val bankOtherPaid = if (forceZeroProfitYear) Money.ZERO else randPaise(400)
            val errorReversal = if (forceZeroProfitYear) Money.ZERO else Money(minOf(salaryPaid.paise, rng.nextLong(100L, 5_000_00L)))
            val sch2Due = if (forceZeroProfitYear) Money.ofRupees(2_000) else randPaise(8_000, allowZero = true)
            val otherIncAmt = if (forceZeroProfitYear) Money.ofRupees(10_000) else randPaise(1_000)
            val bankIntAmt = if (forceZeroProfitYear) Money.ofRupees(10_000) else randPaise(5_000)
            val sch3Due = if (forceZeroProfitYear) Money.ofRupees(2_000) else randPaise(2_000, allowZero = true)
            val depreciationAmt = if (forceZeroProfitYear) Money.ofRupees(500) else randPaise(5_000)
            val otherProvisionsAmt = if (forceZeroProfitYear) Money.ofRupees(440) else randPaise(2_000, allowZero = true)

            // Force negative creditor or debtor on some cases to test Check #9
            val forceNegativeParty = caseIndex % 4 == 1
            val milkDisbursed = if (forceNegativeParty) cowPurchase + bufPurchase + credOb + Money.ofRupees(25_000) else randPaise(3_00_000)
            val cattleFeedCollected = if (forceNegativeParty) dCyFeed + Money.ofRupees(15_000) else randPaise(15_000)

            val sch6Mix = if (upOb > Money.ofRupees(2_000)) {
                listOf(
                    Schedule6Row("p-s6-1", yearId, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT, BasisPoints(2500L).value, Sch6HeadType.RETAINED),
                    Schedule6Row("p-s6-2", yearId, h(SystemHeadKeys.SCH6_BUILDING_FUND), Sch6EntryMode.AMOUNT, Money.ofRupees(500).paise, Sch6HeadType.RETAINED),
                    Schedule6Row("p-s6-3", yearId, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), Sch6EntryMode.PERCENT, BasisPoints(200L).value, Sch6HeadType.PAYABLE),
                    Schedule6Row("p-s6-4", yearId, h(SystemHeadKeys.SCH6_MEMBERS_BONUS), Sch6EntryMode.AMOUNT, Money.ofRupees(400).paise, Sch6HeadType.PAYABLE),
                )
            } else {
                emptyList()
            }

            val extraCounterTarget = if (forceZeroProfitYear) {
                MilkSaleCounterTarget.CASH_DAYBOOK
            } else {
                MilkSaleCounterTarget.entries[caseIndex % MilkSaleCounterTarget.entries.size]
            }
            val extraCounterHeadId = when (extraCounterTarget) {
                MilkSaleCounterTarget.DEBTOR_SCH5 -> h(SystemHeadKeys.SCH5_MEMBER_ADVANCE)
                MilkSaleCounterTarget.EXPENSE_SCH2 -> otherExpHead.id
                else -> null
            }

            val assumptions = AccountingAssumptions(
                sch6PercentRoundingMode = if (caseIndex % 2 == 0) Sch6PercentRoundingMode.EACH_HALF_UP_EXACT else Sch6PercentRoundingMode.PUSH_RESIDUAL_WHEN_100_PCT,
                defaultExtraMilkSaleCounterTarget = extraCounterTarget,
            )

            val input = AuditInput(
                society = Society(socId, "PROP $caseIndex", "Property $caseIndex", "மாதிரி $caseIndex", 1L, 1L),
                year = AuditYear(yearId, socId, "2024-25", "2024-04-01", "2025-03-31", AuditYearStatus.DRAFT, assumptions = assumptions, createdAtEpochMs = 1L, updatedAtEpochMs = 1L),
                heads = heads,
                scheduleRowConfigs = emptyList(),
                openingBalances = listOf(
                    OpeningBalance("ob1", yearId, OpeningKind.CASH_OB, null, cashOb),
                    OpeningBalance("ob2", yearId, OpeningKind.BANK_OB, null, bankOb),
                    OpeningBalance("ob3", yearId, OpeningKind.FIXED_ASSETS_OB, null, faOb),
                    OpeningBalance("ob4", yearId, OpeningKind.SHARE_CAPITAL_OB, null, scOb),
                    OpeningBalance("ob5", yearId, OpeningKind.UNDIVIDED_PROFIT_OB, null, upOb),
                    OpeningBalance("ob6", yearId, OpeningKind.ACCUMULATED_LOSS_OB, null, accLossOb),
                    OpeningBalance("ob7", yearId, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_RESERVE_FUND), resOb),
                    OpeningBalance("ob8", yearId, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), credOb),
                    OpeningBalance("ob9", yearId, OpeningKind.SCH2_LAST_YEAR_DUE_C, h(SystemHeadKeys.SCH2_SALARY), sch2Ob),
                    OpeningBalance("ob10", yearId, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), unionOb),
                ),
                priorYearStatements = emptyList(),
                milkPurchases = listOf(
                    MilkPurchase("mp1", yearId, h(SystemHeadKeys.MILK_PURCHASE_COW), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(1000_00L), cowPurchase),
                    MilkPurchase("mp2", yearId, h(SystemHeadKeys.MILK_PURCHASE_BUFFALO), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(500_00L), bufPurchase),
                ),
                milkSales = listOf(
                    MilkSale("ms1", yearId, MilkSaleType.LOCAL, h(SystemHeadKeys.MILK_SALE_LOCAL), null, null, Litres(200_00L), localSale),
                    MilkSale("ms2", yearId, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), null, null, Litres(800_00L), unionCowSale),
                    MilkSale("ms3", yearId, MilkSaleType.UNION_BUFFALO, h(SystemHeadKeys.MILK_SALE_UNION_BUFFALO), null, null, Litres(400_00L), unionBufSale),
                    MilkSale("ms4", yearId, MilkSaleType.STAFF_FREE, h(SystemHeadKeys.MILK_SALE_STAFF_FREE), null, null, Litres(20_00L), staffFreeSale),
                    MilkSale("ms5", yearId, MilkSaleType.OTHER, otherSaleHead.id, extraCounterTarget, extraCounterHeadId, Litres(50_00L), extraMilkSaleAmt),
                ),
                dayBookEntries = listOf(
                    DayBookEntry("db1", yearId, DayBookPart.RECEIPT, DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED, h(SystemHeadKeys.SHARE_CAPITAL), amount = randPaise(10_000, allowZero = true)),
                    DayBookEntry("db2", yearId, DayBookPart.RECEIPT, DayBookCategory.R1B_DIRECT_INCOME_MISC, otherIncHead.id, amount = otherIncAmt),
                    DayBookEntry("db2c", yearId, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_CATTLE_FEED), amount = cattleFeedCollected),
                    DayBookEntry("db3", yearId, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(SystemHeadKeys.SCH1_CAN_WELDING), amount = canWeldingPaid),
                    DayBookEntry("db4", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = salaryPaid),
                    DayBookEntry("db4o", yearId, DayBookPart.PAYMENT, DayBookCategory.P2_OTHER, otherExpHead.id, ScheduleId.SCH_2_EC_EXPENSES, ScheduleColumn.COL_A_PAID_OR_RECEIVED, amount = otherExpPaid),
                    DayBookEntry("db5", yearId, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), amount = milkDisbursed),
                    DayBookEntry("db6", yearId, DayBookPart.PAYMENT, DayBookCategory.P2J_FIXED_ASSET_PURCHASED, h(SystemHeadKeys.FIXED_ASSETS), amount = randPaise(10_000, allowZero = true)),
                ),
                bankEntries = listOf(
                    BankEntry("bk1", yearId, BankSide.DEBIT, BankCategory.D_CASH_WITHDRAWN, h(SystemHeadKeys.SHARE_CAPITAL), amount = randPaise(3_00_000)),
                    BankEntry("bk2", yearId, BankSide.DEBIT, BankCategory.D_BANK_COMMISSION, h(SystemHeadKeys.SCH2_BANK_COMMISSION), amount = bankCommPaid),
                    BankEntry("bk2o", yearId, BankSide.DEBIT, BankCategory.D_OTHER, otherExpHead.id, ScheduleId.SCH_2_EC_EXPENSES, ScheduleColumn.COL_A_PAID_OR_RECEIVED, bankOtherPaid),
                    BankEntry("bk3", yearId, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = expectedUnionCash),
                    BankEntry("bk4", yearId, BankSide.CREDIT, BankCategory.C_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), amount = bankIntAmt),
                    BankEntry("bk5", yearId, BankSide.CREDIT, BankCategory.C_PAYMENT_RETURNED_ERROR, h(SystemHeadKeys.SCH2_SALARY), ScheduleId.SCH_2_EC_EXPENSES, ScheduleColumn.COL_A_PAID_OR_RECEIVED, errorReversal),
                    BankEntry("bk6", yearId, BankSide.CREDIT, BankCategory.C_CASH_DEPOSIT, h(SystemHeadKeys.SHARE_CAPITAL), amount = randPaise(50_000, allowZero = true)),
                ),
                unionPendingDue = unionPending,
                unionLines = listOf(
                    UnionLine("ul1", yearId, UnionSection.LAST_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), dLy),
                    UnionLine("ul2", yearId, UnionSection.LAST_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), aLy),
                    UnionLine("ul3", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), dCyFeed),
                    UnionLine("ul4", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_ANNA_FUND, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), dCyAnna),
                    UnionLine("ul4b", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_OTHER, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), dCyCustomSplit, splitNumerator = 3, splitDenominator = 8, memberHeadId = h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), societyHeadId = h(SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY)),
                    UnionLine("ul5", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_TDS_Q, h(SystemHeadKeys.SCH5_TDS_Q), dCyTds),
                    UnionLine("ul6", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_LN2, h(SystemHeadKeys.SCH1_LN2), dCyLn2),
                    UnionLine("ul7", yearId, UnionSection.CURRENT_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), aCyBmc),
                    UnionLine("ul8", yearId, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), dPd),
                    UnionLine("ul9", yearId, UnionSection.PENDING, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), aPd),
                ),
                scheduleInputs = listOf(
                    ScheduleInput("si1", yearId, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_SALARY), ScheduleColumn.COL_B_YEAR_END_DUE, sch2Due),
                    ScheduleInput("si2", yearId, ScheduleId.SCH_3_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), ScheduleColumn.COL_B_YEAR_END_DUE, sch3Due),
                ),
                schedule6Rows = sch6Mix,
                stockItems = listOf(
                    StockItem("st1", yearId, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 1000L, stock1Ob, stock1Ob, isOverrideValue = true, isOpening = true),
                    StockItem("st2", yearId, h(SystemHeadKeys.SCH5_MINERAL_MIXTURE), "Mineral mixture", "தாது உப்புக் கலவை", 500L, stock2Ob, stock2Ob, isOverrideValue = true, isOpening = true),
                    StockItem("st3", yearId, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 1200L, closingStockVal, closingStockVal, isOverrideValue = true, isOpening = false),
                ),
                fixedDeposits = listOf(
                    FixedDeposit("fd1", yearId, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "SBI", "FD-A-$caseIndex", fd1Ob, randPaise(20_000, allowZero = true), randPaise(10_000, allowZero = true)),
                    FixedDeposit("fd2", yearId, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "DCCB", "FD-B-$caseIndex", fd2Ob, randPaise(15_000), Money.ZERO),
                ),
                manualAdjustments = ManualAdjustments(yearId, depreciation = depreciationAmt, otherProvisions = otherProvisionsAmt),
                confirmations = emptyList(),
            )

            val firstRun = AuditEngine.compute(input)
            assertEquals(firstRun.rcReceiptsTotal, firstRun.rcChargesTotal, "Case $caseIndex R&C unbalanced")
            assertEquals(firstRun.bsLiabilitiesTotal, firstRun.bsAssetsTotal, "Case $caseIndex BS unbalanced")
            assertEquals(Money.ZERO, firstRun.unionReconciliation.receiptDifference, "Case $caseIndex Union diff != 0")
            assertEquals(firstRun.dayBookCashCb, firstRun.bsAssets.first { it.lineKey == StatementLineKeys.BS_ASSET_CASH_IN_HAND }.currentAmount)
            assertEquals(firstRun.bankCb, firstRun.bsAssets.first { it.lineKey == StatementLineKeys.BS_ASSET_CASH_AT_BANK }.currentAmount)

            if (firstRun.netProfit.isPositive) profitYearsSeen++
            if (firstRun.netLoss.isPositive) lossYearsSeen++
            if (firstRun.netProfit.isZero && firstRun.netLoss.isZero) zeroProfitYearsSeen++
            if (forceZeroProfitYear) {
                assertEquals(Money.ZERO, firstRun.netProfit, "Case $caseIndex should have 0 netProfit")
                assertEquals(Money.ZERO, firstRun.netLoss, "Case $caseIndex should have 0 netLoss")
            }
            if (caseHadZero) zeroAmountCasesSeen++
            if (input.bankEntries.any { it.category == BankCategory.C_PAYMENT_RETURNED_ERROR && it.amount.isPositive }) {
                bankErrorReversalsSeen++
            }
            if (input.schedule6Rows.any { it.headType == Sch6HeadType.RETAINED } &&
                input.schedule6Rows.any { it.headType == Sch6HeadType.PAYABLE }
            ) {
                sch6MixesSeen++
            }
            if (input.fixedDeposits.size >= 2) multiFdCasesSeen++
            if (input.stockItems.any { it.isOpening && it.value.isPositive }) openingStockCasesSeen++
            if (input.dayBookEntries.any { it.category == DayBookCategory.P2_OTHER }) othersHeadCasesSeen++

            val negRows = (
                firstRun.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows +
                    firstRun.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows
                ).filter { it.closingOrTotal.isNegative }

            if (negRows.isNotEmpty()) {
                negativePartiesSeen++
                // Must fail Check #9 before confirmation
                assertEquals(CheckStatus.FAIL, firstRun.checkReport.items.first { it.checkId == CheckIds.CHK_9_NEGATIVE_PARTY }.status)
                val negConfs = negRows.map {
                    ValidationConfirmation("c-${it.headId}", yearId, CheckIds.CHK_9_NEGATIVE_PARTY, it.headId, it.closingOrTotal.paise.toString(), 1L)
                }
                val confirmedRun = AuditEngine.compute(input.copy(confirmations = negConfs))
                assertFalse(confirmedRun.checkReport.hasBlockingFailures, "Case $caseIndex failed after neg confirmation")
            } else {
                assertFalse(firstRun.checkReport.hasBlockingFailures, "Case $caseIndex failed checks")
            }
        }

        println(
            "PropertyAccountingTest ($NUM_CASES cases, seed=$BASE_SEED): " +
                "profitYears=$profitYearsSeen, lossYears=$lossYearsSeen, zeroProfitYears=$zeroProfitYearsSeen, " +
                "negativeParties=$negativePartiesSeen, " +
                "zeroAmountCases=$zeroAmountCasesSeen (zeroEntries=$zeroAmountsSeen), " +
                "bankErrorReversals=$bankErrorReversalsSeen, sch6RetainedPayableMixes=$sch6MixesSeen, " +
                "multiFdCases=$multiFdCasesSeen, openingStockCases=$openingStockCasesSeen, " +
                "othersHeadCases=$othersHeadCasesSeen",
        )
        assertTrue(profitYearsSeen > 0, "Generator must produce profit years")
        assertTrue(lossYearsSeen > 0, "Generator must produce loss years")
        assertTrue(zeroProfitYearsSeen > 0, "Generator must produce exact zero-profit breakeven years")
        assertTrue(negativePartiesSeen > 0, "Generator must produce negative debtors/creditors")
        assertTrue(zeroAmountsSeen > 0, "Generator must include zero-amount entries")
        assertTrue(bankErrorReversalsSeen > 0, "Generator must cover bank error reversals")
        assertTrue(sch6MixesSeen > 0, "Generator must cover retained+payable Sch 6 mixes")
        assertTrue(multiFdCasesSeen > 0, "Generator must cover multiple FDs")
        assertTrue(openingStockCasesSeen > 0, "Generator must cover opening stock")
        assertTrue(othersHeadCasesSeen > 0, "Generator must cover Others heads")
    }
}
