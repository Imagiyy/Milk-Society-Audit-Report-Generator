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
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * Property-based invariant tests over 100 randomized valid audit inputs (Section 18).
 */
class PropertyAccountingTest {

    @Test
    fun `100 randomized balanced societies maintain R and C balance, BS balance, and zero Union difference`() {
        val socId = "prop-soc"
        val yearId = "prop-year"
        val heads = SystemHeadSeeds.createForSociety(socId)
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)

        repeat(100) { seed ->
            val rng = Random(seed + 1000)
            fun randPaise(maxRupees: Int): Money = Money(rng.nextLong(100L, maxRupees * 100L + 1L))

            val cashOb = randPaise(5_000)
            val bankOb = randPaise(1_00_000)
            val fdOb = randPaise(2_00_000)
            val unionOb = randPaise(50_000)
            val faOb = randPaise(1_00_000)
            val stockOb = randPaise(20_000)

            val scOb = randPaise(80_000)
            val resOb = randPaise(1_00_000)
            val credOb = randPaise(40_000)
            val sch2Ob = randPaise(10_000)
            val totalObAssets = cashOb + bankOb + fdOb + unionOb + faOb + stockOb
            val fixedLiab = scOb + resOb + credOb + sch2Ob
            // Balance opening by placing residual into Undivided Profit O/B or Accum Loss O/B
            val (upOb, accLossOb) = if (totalObAssets >= fixedLiab) {
                (totalObAssets - fixedLiab) to Money.ZERO
            } else {
                Money.ZERO to (fixedLiab - totalObAssets)
            }

            val cowPurchase = randPaise(5_00_000)
            val bufPurchase = randPaise(2_00_000)
            val localSale = randPaise(1_00_000)
            val unionCowSale = randPaise(5_00_000)
            val unionBufSale = randPaise(2_00_000)
            val staffFreeSale = randPaise(5_000)
            val unionPending = randPaise(60_000)

            val dLy = randPaise(5_000)
            val aLy = randPaise(2_000)
            val dCyFeed = randPaise(30_000)
            val dCyAnna = randPaise(10_000)
            val dCyTds = randPaise(3_000)
            val dCyLn2 = randPaise(4_000)
            val aCyBmc = randPaise(15_000)
            val dPd = randPaise(4_000)
            val aPd = randPaise(1_500)

            val expectedUnionCash =
                (unionOb - dLy + aLy) +
                    ((unionCowSale + unionBufSale) - (dCyFeed + dCyAnna + dCyTds + dCyLn2) + aCyBmc) -
                    (unionPending - dPd + aPd)

            val salaryPaid = randPaise(40_000)
            val errorReversal = Money(minOf(salaryPaid.paise, rng.nextLong(100L, 5_000_00L)))

            val sch6Pct = if (upOb > Money.ofRupees(1_000)) {
                val reserveBps = BasisPoints(2500L)
                val eduBps = BasisPoints(200L)
                listOf(
                    Schedule6Row("p-s6-1", yearId, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT, reserveBps.value, Sch6HeadType.RETAINED),
                    Schedule6Row("p-s6-2", yearId, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), Sch6EntryMode.PERCENT, eduBps.value, Sch6HeadType.PAYABLE),
                )
            } else {
                emptyList()
            }

            val assumptions = AccountingAssumptions(
                sch6PercentRoundingMode = if (seed % 2 == 0) Sch6PercentRoundingMode.EACH_HALF_UP_EXACT else Sch6PercentRoundingMode.PUSH_RESIDUAL_WHEN_100_PCT,
                defaultExtraMilkSaleCounterTarget = MilkSaleCounterTarget.entries[seed % MilkSaleCounterTarget.entries.size],
            )

            val baseInput = AuditInput(
                society = Society(socId, "PROP $seed", "Property $seed", "மாதிரி $seed", 1L, 1L),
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
                ),
                dayBookEntries = listOf(
                    DayBookEntry("db1", yearId, DayBookPart.RECEIPT, DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED, h(SystemHeadKeys.SHARE_CAPITAL), amount = randPaise(10_000)),
                    DayBookEntry("db2", yearId, DayBookPart.RECEIPT, DayBookCategory.R1B_DIRECT_INCOME_MISC, h(SystemHeadKeys.SCH3_PAISA_VARAVU), amount = randPaise(1_000)),
                    DayBookEntry("db3", yearId, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(SystemHeadKeys.SCH1_CAN_WELDING), amount = randPaise(3_000)),
                    DayBookEntry("db4", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = salaryPaid),
                    DayBookEntry("db5", yearId, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), amount = randPaise(4_00_000)),
                    DayBookEntry("db6", yearId, DayBookPart.PAYMENT, DayBookCategory.P2J_FIXED_ASSET_PURCHASED, h(SystemHeadKeys.FIXED_ASSETS), amount = randPaise(10_000)),
                ),
                bankEntries = listOf(
                    BankEntry("bk1", yearId, BankSide.DEBIT, BankCategory.D_CASH_WITHDRAWN, h(SystemHeadKeys.SHARE_CAPITAL), amount = randPaise(3_00_000)),
                    BankEntry("bk2", yearId, BankSide.DEBIT, BankCategory.D_BANK_COMMISSION, h(SystemHeadKeys.SCH2_BANK_COMMISSION), amount = randPaise(500)),
                    BankEntry("bk3", yearId, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = expectedUnionCash),
                    BankEntry("bk4", yearId, BankSide.CREDIT, BankCategory.C_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), amount = randPaise(5_000)),
                    BankEntry("bk5", yearId, BankSide.CREDIT, BankCategory.C_PAYMENT_RETURNED_ERROR, h(SystemHeadKeys.SCH2_SALARY), ScheduleId.SCH_2_EC_EXPENSES, ScheduleColumn.COL_A_PAID_OR_RECEIVED, errorReversal),
                    BankEntry("bk6", yearId, BankSide.CREDIT, BankCategory.C_CASH_DEPOSIT, h(SystemHeadKeys.SHARE_CAPITAL), amount = randPaise(50_000)),
                ),
                unionPendingDue = unionPending,
                unionLines = listOf(
                    UnionLine("ul1", yearId, UnionSection.LAST_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), dLy),
                    UnionLine("ul2", yearId, UnionSection.LAST_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), aLy),
                    UnionLine("ul3", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), dCyFeed),
                    UnionLine("ul4", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_ANNA_FUND, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), dCyAnna),
                    UnionLine("ul5", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_TDS_Q, h(SystemHeadKeys.SCH5_TDS_Q), dCyTds),
                    UnionLine("ul6", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_LN2, h(SystemHeadKeys.SCH1_LN2), dCyLn2),
                    UnionLine("ul7", yearId, UnionSection.CURRENT_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), aCyBmc),
                    UnionLine("ul8", yearId, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), dPd),
                    UnionLine("ul9", yearId, UnionSection.PENDING, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), aPd),
                ),
                scheduleInputs = listOf(
                    ScheduleInput("si1", yearId, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_SALARY), ScheduleColumn.COL_B_YEAR_END_DUE, randPaise(8_000)),
                    ScheduleInput("si2", yearId, ScheduleId.SCH_3_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), ScheduleColumn.COL_B_YEAR_END_DUE, randPaise(2_000)),
                ),
                schedule6Rows = sch6Pct,
                stockItems = listOf(
                    StockItem("st1", yearId, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 1000L, stockOb, stockOb, isOverrideValue = true, isOpening = true),
                    StockItem("st2", yearId, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 1000L, randPaise(25_000), randPaise(25_000), isOverrideValue = true, isOpening = false),
                ),
                fixedDeposits = listOf(
                    FixedDeposit("fd1", yearId, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "SBI", "FD-$seed", fdOb, randPaise(20_000), randPaise(10_000)),
                ),
                manualAdjustments = ManualAdjustments(yearId, depreciation = randPaise(5_000), otherProvisions = randPaise(2_000)),
                confirmations = emptyList(),
            )

            val firstRun = AuditEngine.compute(baseInput)
            // Core accounting invariants MUST hold unconditionally for any valid mapped input
            assertEquals(firstRun.rcReceiptsTotal, firstRun.rcChargesTotal, "Seed $seed R&C unbalanced")
            assertEquals(firstRun.bsLiabilitiesTotal, firstRun.bsAssetsTotal, "Seed $seed BS unbalanced")
            assertEquals(Money.ZERO, firstRun.unionReconciliation.receiptDifference, "Seed $seed Union diff != 0")
            assertEquals(firstRun.dayBookCashCb, firstRun.bsAssets.first { it.lineKey == StatementLineKeys.BS_ASSET_CASH_IN_HAND }.currentAmount)
            assertEquals(firstRun.bankCb, firstRun.bsAssets.first { it.lineKey == StatementLineKeys.BS_ASSET_CASH_AT_BANK }.currentAmount)

            // Confirm any negative Sch 4/5 balances generated by random amounts, then all 10 blocking checks pass
            val negConfirmations = (
                firstRun.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows +
                    firstRun.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows
                )
                .filter { it.closingOrTotal.isNegative }
                .map {
                    ValidationConfirmation("c-${it.headId}", yearId, CheckIds.CHK_9_NEGATIVE_PARTY, it.headId, it.closingOrTotal.paise.toString(), 1L)
                }
            val verifiedRun = AuditEngine.compute(baseInput.copy(confirmations = negConfirmations))
            assertFalse(verifiedRun.checkReport.hasBlockingFailures, "Seed $seed failed checks: ${verifiedRun.checkReport.items.filter { it.status == CheckStatus.FAIL }}")
        }
    }
}
