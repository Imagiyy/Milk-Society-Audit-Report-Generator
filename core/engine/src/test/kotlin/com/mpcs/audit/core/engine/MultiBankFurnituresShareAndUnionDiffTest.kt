package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MultiBankFurnituresShareAndUnionDiffTest {

    private val socId = "soc-mbf"
    private val yearId = "yr-mbf"
    private fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)

    @Test
    fun `multi-bank opening daybook links, furnitures, fixed assets, and share investments reflect in R&C, BS, and Bank`() {
        val baseHeads = SystemHeadSeeds.createForSociety(socId)
        val bank1Id = h(SystemHeadKeys.BANK_PRIMARY)
        val bank2Head = Head(
            id = "bank-dccb-2",
            societyId = socId,
            nameEn = "DCCB Savings Bank",
            nameTa = "மாவட்ட கூட்டுறவு வங்கி",
            schedule = ScheduleId.BANK_ACCOUNT,
            kind = HeadKind.BANK_ACCOUNT,
            isSystem = false,
            sortOrder = 950,
            matchKey = "dccb savings bank",
        )
        val furnHead = h(SystemHeadKeys.FURNITURES)
        val shareInvHead = h(SystemHeadKeys.SHARE_INVESTMENT_UNION)
        val bankIntHead = h(SystemHeadKeys.SCH3_BANK_INTEREST)
        val unionDebtorHead = h(SystemHeadKeys.SCH5_UNION_MILK_SALES)

        val input = AuditInput(
            society = Society(socId, "MBF1", "Multi Bank Society", "பல வங்கி சங்கம்", 1L, 1L),
            year = AuditYear(yearId, socId, "2024-25", "2024-04-01", "2025-03-31", AuditYearStatus.DRAFT, assumptions = AccountingAssumptions(), createdAtEpochMs = 1L, updatedAtEpochMs = 1L),
            heads = baseHeads + bank2Head,
            scheduleRowConfigs = emptyList(),
            openingBalances = listOf(
                OpeningBalance("ob-sc", yearId, OpeningKind.SHARE_CAPITAL_OB, null, Money.ofRupees(100_000)),
                OpeningBalance("ob-cash", yearId, OpeningKind.CASH_OB, null, Money.ofRupees(10_000)),
                OpeningBalance("ob-b1", yearId, OpeningKind.BANK_OB, bank1Id, Money.ofRupees(25_000)),
                OpeningBalance("ob-b2", yearId, OpeningKind.BANK_OB, bank2Head.id, Money.ofRupees(15_000)),
                OpeningBalance("ob-fa", yearId, OpeningKind.FIXED_ASSETS_OB, null, Money.ofRupees(20_000)),
                OpeningBalance("ob-furn", yearId, OpeningKind.FURNITURES_OB, null, Money.ofRupees(12_000)),
                OpeningBalance("ob-sinv", yearId, OpeningKind.SHARE_INVESTMENT_OB, null, Money.ofRupees(18_000)),
            ),
            priorYearStatements = listOf(
                PriorYearStatementLine("pr-sc", yearId, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_SHARE_CAPITAL, "Share Capital", "பங்கு மூலதனம்", 1, Money.ofRupees(100_000)),
                PriorYearStatementLine("pr-cash", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_IN_HAND, "Cash", "ரொக்கம்", 1, Money.ofRupees(10_000)),
                PriorYearStatementLine("pr-b1", yearId, PriorStatementType.BS_ASSETS, bank1Id, "${StatementLineKeys.BS_ASSET_BANK_PREFIX}$bank1Id", "Bank 1", "வங்கி 1", 2, Money.ofRupees(25_000)),
                PriorYearStatementLine("pr-b2", yearId, PriorStatementType.BS_ASSETS, bank2Head.id, "${StatementLineKeys.BS_ASSET_BANK_PREFIX}${bank2Head.id}", "Bank 2", "வங்கி 2", 3, Money.ofRupees(15_000)),
                PriorYearStatementLine("pr-fa", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET, "Fixed Assets", "நிரந்தர சொத்து", 4, Money.ofRupees(20_000)),
                PriorYearStatementLine("pr-furn", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_FURNITURES_NET, "Furnitures", "தளவாடங்கள்", 5, Money.ofRupees(12_000)),
                PriorYearStatementLine("pr-sinv", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_SHARE_INVESTMENTS, "Share Investments", "பங்கு முதலீடு", 6, Money.ofRupees(18_000)),
            ),
            milkPurchases = emptyList(),
            milkSales = listOf(
                // Other milk sale credited straight to Bank 2
                MilkSale("ms-b2", yearId, MilkSaleType.OTHER, h(SystemHeadKeys.MILK_SALE_LOCAL), MilkSaleCounterTarget.BANK_CREDIT, null, Litres(100_00L), Money.ofRupees(1_000), bankHeadId = bank2Head.id),
            ),
            dayBookEntries = listOf(
                // Receipt from Bank 2 -> auto maps to Bank 2 D_CASH_WITHDRAWN
                DayBookEntry("db-wd", yearId, DayBookPart.RECEIPT, DayBookCategory.R1E_BANK_WITHDRAWN, bank2Head.id, amount = Money.ofRupees(5_000), note = "Chq 101"),
                // Payment deposit into Bank 2 -> auto maps to Bank 2 C_CASH_DEPOSIT
                DayBookEntry("db-dep", yearId, DayBookPart.PAYMENT, DayBookCategory.P2K_BANK_CASH_DEPOSIT, bank2Head.id, amount = Money.ofRupees(3_000), note = "Cash dep"),
                DayBookEntry("db-furn", yearId, DayBookPart.PAYMENT, DayBookCategory.P2L_FURNITURE_PURCHASED, furnHead, amount = Money.ofRupees(4_000), note = "Steel Almira"),
                DayBookEntry("db-sinv", yearId, DayBookPart.PAYMENT, DayBookCategory.P2M_SHARE_INVESTMENT_PAID, shareInvHead, amount = Money.ofRupees(6_000), note = "Union shares"),
            ),
            bankEntries = listOf(
                // Bank 1 earns interest
                BankEntry("bk-1-int", yearId, BankSide.CREDIT, BankCategory.C_MISC_INCOME, bankIntHead, amount = Money.ofRupees(2_000), note = "Int", bankHeadId = bank1Id),
                // Avoid Check 5 failure by keeping zero union sales/receipts
            ).filter { it.headId != unionDebtorHead || it.amount.isPositive },
            unionPendingDue = Money.ZERO,
            unionLines = emptyList(),
            scheduleInputs = emptyList(),
            schedule6Rows = emptyList(),
            stockItems = emptyList(),
            fixedDeposits = emptyList(),
            manualAdjustments = ManualAdjustments(yearId),
            confirmations = emptyList(),
        )

        val result = AuditEngine.compute(input)

        // Two distinct active banks reflected in BankAccountSummary
        assertEquals(2, result.bankAccounts.size)
        val b1Summary = result.bankAccounts.single { it.bankHeadId == bank1Id }
        val b2Summary = result.bankAccounts.single { it.bankHeadId == bank2Head.id }
        assertEquals(Money.ofRupees(25_000), b1Summary.openingBalance)
        assertEquals(Money.ofRupees(2_000), b1Summary.creditsTotal)
        assertEquals(Money.ZERO, b1Summary.debitsTotal)
        assertEquals(Money.ofRupees(27_000), b1Summary.closingBalance)

        // Bank 2 receives DayBook deposit (3,000) + MilkSale BANK_CREDIT (1,000) = 4,000 cr; and DayBook withdrawn = 5,000 dr
        assertEquals(Money.ofRupees(15_000), b2Summary.openingBalance)
        assertEquals(Money.ofRupees(4_000), b2Summary.creditsTotal)
        assertEquals(Money.ofRupees(5_000), b2Summary.debitsTotal)
        assertEquals(Money.ofRupees(14_000), b2Summary.closingBalance)

        // AutoEntryExtractor associates auto rows to Bank 2 accurately
        val b2AutoCredits = AutoEntryExtractor.extractAutoBankRows(input, result, isDebit = false, bankHeadId = bank2Head.id)
        val b2AutoDebits = AutoEntryExtractor.extractAutoBankRows(input, result, isDebit = true, bankHeadId = bank2Head.id)
        assertEquals(2, b2AutoCredits.size)
        assertEquals(1, b2AutoDebits.size)
        assertTrue(AutoEntryExtractor.extractAutoBankRows(input, result, isDebit = true, bankHeadId = bank1Id).isEmpty())

        // Per-bank R&C lines
        assertEquals(Money.ofRupees(5_000), result.rcReceipts.single { it.lineKey == "rc_rec_from_bank_${bank2Head.id}" }.currentAmount)
        assertEquals(Money.ofRupees(2_000), result.rcCharges.single { it.lineKey == "rc_chg_to_bank_$bank1Id" }.currentAmount)
        assertEquals(Money.ofRupees(4_000), result.rcCharges.single { it.lineKey == "rc_chg_to_bank_${bank2Head.id}" }.currentAmount)

        // Per-bank Balance Sheet Assets + Furnitures, Fixed Assets, Share Investments separate lines
        assertEquals(Money.ofRupees(27_000), result.bsAssets.single { it.lineKey == "${StatementLineKeys.BS_ASSET_BANK_PREFIX}$bank1Id" }.currentAmount)
        assertEquals(Money.ofRupees(14_000), result.bsAssets.single { it.lineKey == "${StatementLineKeys.BS_ASSET_BANK_PREFIX}${bank2Head.id}" }.currentAmount)
        assertEquals(Money.ofRupees(20_000), result.bsAssets.single { it.lineKey == StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET }.currentAmount)
        assertEquals(Money.ofRupees(16_000), result.bsAssets.single { it.lineKey == StatementLineKeys.BS_ASSET_FURNITURES_NET }.currentAmount)
        assertEquals(Money.ofRupees(24_000), result.bsAssets.single { it.lineKey == StatementLineKeys.BS_ASSET_SHARE_INVESTMENTS }.currentAmount)

        // Net Profit = 1,000 milk sale + 2,000 interest = 3,000; BS Assets Total = 2,000 + 27,000 + 14,000 + 24,000 + 20,000 + 16,000 = 103,000
        assertEquals(Money.ofRupees(3_000), result.netProfit)
        assertEquals(Money.ofRupees(103_000), result.bsAssetsTotal)
        assertEquals(result.bsAssetsTotal, result.bsLiabilitiesTotal)
        assertEquals(result.rcReceiptsTotal, result.rcChargesTotal)
        assertFalse(result.checkReport.hasBlockingFailures, "Checks failed: ${result.checkReport.items.filter { it.status == CheckStatus.FAIL }}")
    }

    @Test
    fun `union difference within 5 rupees auto-posts to Sch 1 Trade Expenses and passes Check 5 while 5_01 fails`() {
        val baseHeads = SystemHeadSeeds.createForSociety(socId)
        val bank1Id = h(SystemHeadKeys.BANK_PRIMARY)

        fun runWithBankUnionReceipt(bankAmtPaise: Long): AuditResult {
            val input = AuditInput(
                society = Society(socId, "UD5", "Union Diff Society", "ஒன்றிய வேறுபாடு", 1L, 1L),
                year = AuditYear(yearId, socId, "2024-25", "2024-04-01", "2025-03-31", AuditYearStatus.DRAFT, assumptions = AccountingAssumptions(), createdAtEpochMs = 1L, updatedAtEpochMs = 1L),
                heads = baseHeads,
                scheduleRowConfigs = emptyList(),
                openingBalances = emptyList(),
                priorYearStatements = emptyList(),
                milkPurchases = emptyList(),
                milkSales = listOf(
                    MilkSale("ms-u", yearId, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), litres = Litres(1000_00L), amount = Money.ofRupees(50_000)),
                ),
                dayBookEntries = emptyList(),
                bankEntries = listOf(
                    BankEntry("bk-u", yearId, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = Money(bankAmtPaise), bankHeadId = bank1Id),
                ),
                unionPendingDue = Money.ofRupees(10_000),
                unionLines = emptyList(),
                scheduleInputs = emptyList(),
                schedule6Rows = emptyList(),
                stockItems = emptyList(),
                fixedDeposits = emptyList(),
                manualAdjustments = ManualAdjustments(yearId),
                confirmations = emptyList(),
            )
            return AuditEngine.compute(input)
        }

        // Case A: Calculated 40,000 vs Bank 39,996.50 -> diff = +3.50 (<= 5.00 -> PASS + Sch 1 Trade Expense)
        val resPos = runWithBankUnionReceipt(3_999_650L)
        assertEquals(Money(350L), resPos.unionPaymentDifferencePosted)
        assertEquals(CheckStatus.PASS, resPos.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }.status)
        val sch1Pos = resPos.schedules.getValue(ScheduleId.SCH_1_TRADING_EXPENSES)
        assertEquals(Money(350L), sch1Pos.rows.single { it.headId == h(SystemHeadKeys.SCH1_UNION_PAYMENT_DIFF) }.colA)
        assertEquals(resPos.rcReceiptsTotal, resPos.rcChargesTotal)
        assertEquals(resPos.bsAssetsTotal, resPos.bsLiabilitiesTotal)
        assertFalse(resPos.checkReport.hasBlockingFailures)

        // Case B: Calculated 40,000 vs Bank 40,004.25 -> diff = -4.25 (<= 5.00 -> PASS + balanced)
        val resNeg = runWithBankUnionReceipt(4_000_425L)
        assertEquals(Money(-425L), resNeg.unionPaymentDifferencePosted)
        assertEquals(CheckStatus.PASS, resNeg.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }.status)
        assertEquals(resNeg.rcReceiptsTotal, resNeg.rcChargesTotal)
        assertEquals(resNeg.bsAssetsTotal, resNeg.bsLiabilitiesTotal)

        // Case C: Boundary exact 5.00 -> PASS
        val resBoundary = runWithBankUnionReceipt(3_999_500L)
        assertEquals(Money(500L), resBoundary.unionPaymentDifferencePosted)
        assertEquals(CheckStatus.PASS, resBoundary.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }.status)
        assertFalse(resBoundary.checkReport.hasBlockingFailures)

        // Case D: Exceeds 5.00 (5.01) -> FAIL and NOT auto-posted
        val resOver = runWithBankUnionReceipt(3_999_499L)
        assertEquals(Money.ZERO, resOver.unionPaymentDifferencePosted)
        assertEquals(CheckStatus.FAIL, resOver.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }.status)
    }

    @Test
    fun `prior year R&C data and Sch 1-3 OB dues flow through Trading and P&L prior columns`() {
        val baseHeads = SystemHeadSeeds.createForSociety(socId)
        val input = AuditInput(
            society = Society(socId, "PR1", "Prior Flow Co-op", "முந்தைய", 1L, 1L),
            year = AuditYear(yearId, socId, "2024-25", "2024-04-01", "2025-03-31", AuditYearStatus.DRAFT, assumptions = AccountingAssumptions(), createdAtEpochMs = 1L, updatedAtEpochMs = 1L),
            heads = baseHeads,
            scheduleRowConfigs = emptyList(),
            openingBalances = listOf(
                // Sch 1 Due = 2,000, Sch 2 Due = 1,500, Sch 3 Due = 500
                OpeningBalance("ob-s1", yearId, OpeningKind.SCH1_LAST_YEAR_DUE_C, h(SystemHeadKeys.SCH1_OTHER_EXPENSES), Money.ofRupees(2_000)),
                OpeningBalance("ob-s2", yearId, OpeningKind.SCH2_LAST_YEAR_DUE_C, h(SystemHeadKeys.SCH2_SALARY), Money.ofRupees(1_500)),
                OpeningBalance("ob-s3", yearId, OpeningKind.SCH3_LAST_YEAR_DUE_C, h(SystemHeadKeys.SCH3_OTHER_INCOMES), Money.ofRupees(500)),
            ),
            priorYearStatements = listOf(
                PriorYearStatementLine("pr-sale", yearId, PriorStatementType.RC_RECEIPTS, h(SystemHeadKeys.MILK_SALE_LOCAL), "rc_sale_${h(SystemHeadKeys.MILK_SALE_LOCAL)}", "Local Milk Sales", "உள்ளூர் விற்பனை", 1, Money.ofRupees(100_000)),
                PriorYearStatementLine("pr-purch", yearId, PriorStatementType.RC_CHARGES, h(SystemHeadKeys.MILK_PURCHASE_COW), "rc_purch_${h(SystemHeadKeys.MILK_PURCHASE_COW)}", "Milk Purchase", "பால் கொள்முதல்", 1, Money.ofRupees(70_000)),
                PriorYearStatementLine("pr-trd", yearId, PriorStatementType.RC_CHARGES, null, StatementLineKeys.RC_CHG_TRADE_EXPENSES, "Trade Expenses", "வியாபாரச் செலவு", 2, Money.ofRupees(3_000)),
                PriorYearStatementLine("pr-ec", yearId, PriorStatementType.RC_CHARGES, null, StatementLineKeys.RC_CHG_EC_EXPENSES, "E&C Expenses", "நிர்வாகச் செலவு", 3, Money.ofRupees(8_500)),
                PriorYearStatementLine("pr-misc", yearId, PriorStatementType.RC_RECEIPTS, null, StatementLineKeys.RC_REC_MISC_INCOME, "Misc Income", "பல்வகை வருமானம்", 2, Money.ofRupees(2_500)),
                PriorYearStatementLine("pr-ostk", yearId, PriorStatementType.TRADING_EXPENDITURE, null, "tr_opening_stock", "Opening Stock", "தொடக்க சரக்கு", 1, Money.ofRupees(4_000)),
                PriorYearStatementLine("pr-cstk", yearId, PriorStatementType.TRADING_INCOME, null, "tr_closing_stock", "Closing Stock", "இறுதி சரக்கு", 2, Money.ofRupees(6_000)),
                PriorYearStatementLine("pr-dep", yearId, PriorStatementType.PL_EXPENDITURE, null, "pl_depreciation", "Depreciation", "தேய்மானம்", 3, Money.ofRupees(1_000)),
            ),
            milkPurchases = emptyList(),
            milkSales = emptyList(),
            dayBookEntries = emptyList(),
            bankEntries = emptyList(),
            unionPendingDue = Money.ZERO,
            unionLines = emptyList(),
            scheduleInputs = emptyList(),
            schedule6Rows = emptyList(),
            stockItems = emptyList(),
            fixedDeposits = emptyList(),
            manualAdjustments = ManualAdjustments(yearId),
            confirmations = emptyList(),
        )
        val res = AuditEngine.compute(input)

        // Trading Prior: Income = Sales 100,000 + ClosingStock 6,000 = 106,000
        // Trading Exp = OpenStk 4,000 + Purchases 70,000 + TradeExp (3,000 + Sch1 Due 2,000 = 5,000) = 79,000
        // Gross Profit = 106,000 - 79,000 = 27,000
        assertEquals(Money.ofRupees(70_000), res.tradingExpenditure.single { it.lineKey == "tr_purchases" }.priorAmount)
        assertEquals(Money.ofRupees(5_000), res.tradingExpenditure.single { it.lineKey == "tr_trade_expenses" }.priorAmount)
        assertEquals(Money.ofRupees(100_000), res.tradingIncome.single { it.lineKey == "tr_sales" }.priorAmount)
        assertEquals(Money.ofRupees(27_000), res.tradingExpenditure.single { it.lineKey == "tr_gross_profit" }.priorAmount)

        // P&L Prior: Income = GP 27,000 + Misc (2,500 + Sch3 Due 500 = 3,000) = 30,000
        // P&L Exp = EC (8,500 + Sch2 Due 1,500 = 10,000) + Dep 1,000 = 11,000 -> Net Profit = 19,000
        assertEquals(Money.ofRupees(27_000), res.plIncome.single { it.lineKey == "pl_gross_profit_bd" }.priorAmount)
        assertEquals(Money.ofRupees(10_000), res.plExpenditure.single { it.lineKey == "pl_ec_expenses" }.priorAmount)
        assertEquals(Money.ofRupees(3_000), res.plIncome.single { it.lineKey == "pl_misc_income" }.priorAmount)
        assertEquals(Money.ofRupees(19_000), res.plExpenditure.single { it.lineKey == "pl_net_profit" }.priorAmount)
    }
}
