package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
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
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.OpeningSubHeadCatalog
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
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
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StatementConsolidationAndSubHeadTest {

    private fun h(socId: String, key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)

    @Test
    fun `R and C and Balance Sheet sum Trading, Misc Income, EC, Creditors and Debtors into single heads without per-item rows`() {
        val socId = "cons-soc"
        val yearId = "cons-24-25"
        val heads = SystemHeadSeeds.createForSociety(socId)

        val input = AuditInput(
            society = Society(socId, "CONS 01", "Consolidation Society", "ஒருங்கிணைப்பு சங்கம்", 1L, 1L),
            year = AuditYear(
                id = yearId,
                societyId = socId,
                label = "2024-25",
                startDateIso = "2024-04-01",
                endDateIso = "2025-03-31",
                status = AuditYearStatus.DRAFT,
                assumptions = AccountingAssumptions(),
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L,
            ),
            heads = heads,
            scheduleRowConfigs = emptyList(),
            openingBalances = listOf(
                OpeningBalance("ob-cash", yearId, OpeningKind.CASH_OB, null, Money.ofRupees(20_000)),
                OpeningBalance("ob-cred1", yearId, OpeningKind.SCH4_CREDITOR_OB, h(socId, SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Money.ofRupees(10_000)),
                OpeningBalance("ob-cred2", yearId, OpeningKind.SCH4_CREDITOR_OB, h(socId, SystemHeadKeys.SCH4_SECRETARY_ADVANCE), Money.ofRupees(4_000)),
                OpeningBalance("ob-deb1", yearId, OpeningKind.SCH5_DEBTOR_OB, h(socId, SystemHeadKeys.SCH5_UNION_MILK_SALES), Money.ofRupees(8_000)),
                OpeningBalance("ob-deb2", yearId, OpeningKind.SCH5_DEBTOR_OB, h(socId, SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(3_000)),
                OpeningBalance("ob-cap", yearId, OpeningKind.SHARE_CAPITAL_OB, null, Money.ofRupees(17_000)),
            ),
            priorYearStatements = listOf(
                // Multi-item prior BS lines should aggregate into the single BS creditor/debtor lines & keep Check 7 PASS
                PriorYearStatementLine("pr-cash", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_IN_HAND, "Cash", "ரொக்கம்", 1, Money.ofRupees(20_000)),
                PriorYearStatementLine("pr-d1", yearId, PriorStatementType.BS_ASSETS, h(socId, SystemHeadKeys.SCH5_UNION_MILK_SALES), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(socId, SystemHeadKeys.SCH5_UNION_MILK_SALES), "Union", "ஒன்றியம்", 2, Money.ofRupees(8_000)),
                PriorYearStatementLine("pr-d2", yearId, PriorStatementType.BS_ASSETS, h(socId, SystemHeadKeys.SCH5_CATTLE_FEED), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(socId, SystemHeadKeys.SCH5_CATTLE_FEED), "Feed", "தீவனம்", 3, Money.ofRupees(3_000)),
                PriorYearStatementLine("pr-cap", yearId, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_SHARE_CAPITAL, "Share Cap", "பங்கு", 1, Money.ofRupees(17_000)),
                PriorYearStatementLine("pr-c1", yearId, PriorStatementType.BS_LIABILITIES, h(socId, SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(socId, SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), "Milk Cred", "பால்", 2, Money.ofRupees(10_000)),
                PriorYearStatementLine("pr-c2", yearId, PriorStatementType.BS_LIABILITIES, h(socId, SystemHeadKeys.SCH4_SECRETARY_ADVANCE), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(socId, SystemHeadKeys.SCH4_SECRETARY_ADVANCE), "Sec Adv", "செயலர்", 3, Money.ofRupees(4_000)),
                // Prior R&C multi-items should roll up into single consolidated R&C rows
                PriorYearStatementLine("pr-rc-s1a", yearId, PriorStatementType.RC_CHARGES, null, "rc_chg_sch1_a", "Sch1 A", "அ1", 1, Money.ofRupees(1_200)),
                PriorYearStatementLine("pr-rc-s1b", yearId, PriorStatementType.RC_CHARGES, null, "rc_chg_sch1_b", "Sch1 B", "அ1", 2, Money.ofRupees(800)),
                PriorYearStatementLine("pr-rc-s3a", yearId, PriorStatementType.RC_RECEIPTS, null, "rc_rec_sch3_a", "Sch3 A", "அ3", 1, Money.ofRupees(500)),
            ),
            milkPurchases = emptyList(),
            milkSales = emptyList(),
            dayBookEntries = listOf(
                // Two Trading Expense items (Sch 1)
                DayBookEntry("db-t1", yearId, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(socId, SystemHeadKeys.SCH1_CAN_WELDING), amount = Money.ofRupees(1_000)),
                DayBookEntry("db-t2", yearId, DayBookPart.PAYMENT, DayBookCategory.P2_OTHER, h(socId, SystemHeadKeys.SCH1_OTHER_EXPENSES), customTargetSchedule = ScheduleId.SCH_1_TRADING_EXPENSES, customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED, amount = Money.ofRupees(600), note = "Cans"),
                // Two E&C Expense items (Sch 2)
                DayBookEntry("db-e1", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(socId, SystemHeadKeys.SCH2_SALARY), amount = Money.ofRupees(5_000)),
                DayBookEntry("db-e2", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(socId, SystemHeadKeys.SCH2_BANK_COMMISSION), amount = Money.ofRupees(2_000)),
                // Two Misc Income items (Sch 3)
                DayBookEntry("db-i1", yearId, DayBookPart.RECEIPT, DayBookCategory.R1B_DIRECT_INCOME_MISC, h(socId, SystemHeadKeys.SCH3_ADMISSION_FEES), amount = Money.ofRupees(300)),
                DayBookEntry("db-i2", yearId, DayBookPart.RECEIPT, DayBookCategory.R1_OTHER, h(socId, SystemHeadKeys.SCH3_OTHER_INCOMES), customTargetSchedule = ScheduleId.SCH_3_MISC_INCOME, customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED, amount = Money.ofRupees(700), note = "Grant"),
                // Sundry Creditor receipts & payments (Sch 4)
                DayBookEntry("db-c1", yearId, DayBookPart.RECEIPT, DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED, h(socId, SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), amount = Money.ofRupees(900)),
                DayBookEntry("db-c2", yearId, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(socId, SystemHeadKeys.SCH4_SECRETARY_ADVANCE), amount = Money.ofRupees(500)),
                // Sundry Debtor receipts & payments (Sch 5)
                DayBookEntry("db-d1", yearId, DayBookPart.PAYMENT, DayBookCategory.P2C_SUNDRY_DEBTOR_PAID, h(socId, SystemHeadKeys.SCH5_CATTLE_FEED), amount = Money.ofRupees(1_500)),
                DayBookEntry("db-d2", yearId, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(socId, SystemHeadKeys.SCH5_CATTLE_FEED), amount = Money.ofRupees(400)),
            ),
            bankEntries = emptyList(),
            unionPendingDue = Money.ofRupees(8_000),
            unionLines = emptyList(),
            scheduleInputs = listOf(
                ScheduleInput("si-t1", yearId, ScheduleId.SCH_1_TRADING_EXPENSES, h(socId, SystemHeadKeys.SCH1_CAN_WELDING), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(200)),
                ScheduleInput("si-e1", yearId, ScheduleId.SCH_2_EC_EXPENSES, h(socId, SystemHeadKeys.SCH2_SALARY), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(400)),
                ScheduleInput("si-i1", yearId, ScheduleId.SCH_3_MISC_INCOME, h(socId, SystemHeadKeys.SCH3_ADMISSION_FEES), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(100)),
            ),
            schedule6Rows = emptyList(),
            stockItems = emptyList(),
            fixedDeposits = emptyList(),
            manualAdjustments = ManualAdjustments(yearId),
            confirmations = emptyList(),
        )

        val result = AuditEngine.compute(input)

        // R&C Receipts must have exactly one Misc Income, one Sundry Creditors, one Sundry Debtors line (no per-head rows)
        assertEquals(listOf(StatementLineKeys.RC_REC_MISC_INCOME), result.rcReceipts.filter { it.lineKey.startsWith("rc_rec_sch3") }.map { it.lineKey })
        assertEquals(Money.ofRupees(1_000), result.rcReceipts.single { it.lineKey == StatementLineKeys.RC_REC_MISC_INCOME }.currentAmount)
        assertEquals(Money.ofRupees(500), result.rcReceipts.single { it.lineKey == StatementLineKeys.RC_REC_MISC_INCOME }.priorAmount)
        assertEquals(listOf("rc_rec_adj_creditors"), result.rcReceipts.filter { it.lineKey.contains("creditors") }.map { it.lineKey })
        assertEquals(Money.ofRupees(900), result.rcReceipts.single { it.lineKey == "rc_rec_adj_creditors" }.currentAmount)
        assertEquals(listOf("rc_rec_adj_debtors"), result.rcReceipts.filter { it.lineKey.contains("debtors") }.map { it.lineKey })
        assertEquals(Money.ofRupees(400), result.rcReceipts.single { it.lineKey == "rc_rec_adj_debtors" }.currentAmount)

        // R&C Charges must have exactly one Trading Expenses, one E&C Expenses, one Sundry Creditors Paid, one Sundry Debtors Paid
        assertEquals(listOf(StatementLineKeys.RC_CHG_TRADE_EXPENSES), result.rcCharges.filter { it.lineKey.startsWith("rc_chg_sch1") }.map { it.lineKey })
        assertEquals(Money.ofRupees(1_600), result.rcCharges.single { it.lineKey == StatementLineKeys.RC_CHG_TRADE_EXPENSES }.currentAmount)
        assertEquals(Money.ofRupees(2_000), result.rcCharges.single { it.lineKey == StatementLineKeys.RC_CHG_TRADE_EXPENSES }.priorAmount)
        assertEquals(listOf(StatementLineKeys.RC_CHG_EC_EXPENSES), result.rcCharges.filter { it.lineKey.startsWith("rc_chg_sch2") }.map { it.lineKey })
        assertEquals(Money.ofRupees(7_000), result.rcCharges.single { it.lineKey == StatementLineKeys.RC_CHG_EC_EXPENSES }.currentAmount)
        assertEquals(Money.ofRupees(500), result.rcCharges.single { it.lineKey == "rc_chg_adj_creditors" }.currentAmount)
        assertEquals(Money.ofRupees(1_500), result.rcCharges.single { it.lineKey == "rc_chg_adj_debtors" }.currentAmount)

        // Check #1 (R&C agreement) must PASS
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_1_RC_BALANCE }.status)

        // Balance Sheet: single Sundry Creditors liability line + single Sundry Debtors asset line
        val bsCreds = result.bsLiabilities.filter { it.lineKey.startsWith(StatementLineKeys.BS_LIAB_CREDITOR_PREFIX) }
        assertEquals(listOf(StatementLineKeys.BS_LIAB_SUNDRY_CREDITORS), bsCreds.map { it.lineKey })
        assertEquals(Money.ofRupees(14_400), bsCreds.single().currentAmount)
        assertEquals(Money.ofRupees(14_000), bsCreds.single().priorAmount)

        val bsDebs = result.bsAssets.filter { it.lineKey.startsWith(StatementLineKeys.BS_ASSET_DEBTOR_PREFIX) }
        assertEquals(listOf(StatementLineKeys.BS_ASSET_SUNDRY_DEBTORS), bsDebs.map { it.lineKey })
        assertEquals(Money.ofRupees(12_100), bsDebs.single().currentAmount)
        assertEquals(Money.ofRupees(11_000), bsDebs.single().priorAmount)

        // Check #6 (BS balance) and Check #7 (Opening vs Prior Balance Sheet) must PASS
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_6_BS_BALANCE }.status)
        assertEquals(CheckStatus.PASS, result.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }.status)
    }

    @Test
    fun `OpeningSubHeadCatalog includes current year category subheadings and notes across all schedules`() {
        val socId = "cat-soc"
        val yearId = "cat-year"
        val baseHeads = SystemHeadSeeds.createForSociety(socId)
        val crossHeadId = "custom-cross-sch2"
        val crossHead = Head(
            id = crossHeadId,
            societyId = socId,
            nameEn = "Cross Posted Expense",
            nameTa = "குறுக்கு செலவு",
            schedule = ScheduleId.SCH_2_EC_EXPENSES,
            kind = HeadKind.EXPENSE,
            isSystem = false,
            sortOrder = 910,
            matchKey = "cross_posted",
        )
        val input = AuditInput(
            society = Society(socId, "CAT1", "Catalog Test", "சோதனை", 1L, 1L),
            year = AuditYear(
                id = yearId,
                societyId = socId,
                label = "2024-25",
                startDateIso = "2024-04-01",
                endDateIso = "2025-03-31",
                status = AuditYearStatus.DRAFT,
                assumptions = AccountingAssumptions(),
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L,
            ),
            heads = baseHeads + crossHead,
            scheduleRowConfigs = emptyList(),
            openingBalances = emptyList(),
            priorYearStatements = emptyList(),
            milkPurchases = emptyList(),
            milkSales = emptyList(),
            dayBookEntries = listOf(
                DayBookEntry(
                    id = "db-x1",
                    yearId = yearId,
                    part = DayBookPart.PAYMENT,
                    category = DayBookCategory.P2_OTHER,
                    headId = crossHeadId,
                    customTargetSchedule = ScheduleId.SCH_1_TRADING_EXPENSES,
                    customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                    amount = Money.ofRupees(500),
                    note = "Filter Bags CY",
                ),
                DayBookEntry(
                    id = "db-x2",
                    yearId = yearId,
                    part = DayBookPart.PAYMENT,
                    category = DayBookCategory.P2J_FIXED_ASSET_PURCHASED,
                    headId = h(socId, SystemHeadKeys.FIXED_ASSETS),
                    amount = Money.ofRupees(2_000),
                    note = "Lactometer Set",
                ),
            ),
            bankEntries = listOf(
                BankEntry(
                    id = "bk-x1",
                    yearId = yearId,
                    side = BankSide.CREDIT,
                    category = BankCategory.C_MISC_INCOME,
                    headId = h(socId, SystemHeadKeys.SCH3_BANK_INTEREST),
                    amount = Money.ofRupees(250),
                ),
            ),
            unionPendingDue = Money.ZERO,
            unionLines = listOf(
                UnionLine("u-x1", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_FLAG_DAY, h(socId, SystemHeadKeys.SCH1_FLAG_DAY), Money.ofRupees(100)),
            ),
            scheduleInputs = listOf(
                ScheduleInput("si-x7", yearId, ScheduleId.SCH_7_RESERVES_FUNDS, h(socId, SystemHeadKeys.SCH7_RESERVE_FUND), ScheduleColumn.COL_A_PAID_OR_RECEIVED, Money.ofRupees(300)),
            ),
            schedule6Rows = listOf(
                Schedule6Row("s6-x", yearId, h(socId, SystemHeadKeys.SCH6_MEMBERS_BONUS), Sch6EntryMode.AMOUNT, Money.ofRupees(500).paise, Sch6HeadType.PAYABLE),
            ),
            stockItems = emptyList(),
            fixedDeposits = listOf(
                FixedDeposit("fd-x", yearId, h(socId, SystemHeadKeys.SCH8_FIXED_DEPOSIT), "SBI", "FD-99", Money.ofRupees(10_000), Money.ZERO, Money.ZERO),
            ),
            manualAdjustments = ManualAdjustments(yearId),
            confirmations = emptyList(),
        )

        val sch1Heads = OpeningSubHeadCatalog.headsForSchedule(input, ScheduleId.SCH_1_TRADING_EXPENSES)
        assertTrue(sch1Heads.any { it.id == crossHeadId })
        assertTrue(crossHeadId in OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, ScheduleId.SCH_1_TRADING_EXPENSES))
        assertTrue(h(socId, SystemHeadKeys.SCH1_FLAG_DAY) in OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, ScheduleId.SCH_1_TRADING_EXPENSES))
        assertTrue("Filter Bags CY" in OpeningSubHeadCatalog.currentYearNotesForSchedule(input, ScheduleId.SCH_1_TRADING_EXPENSES))

        assertTrue(h(socId, SystemHeadKeys.SCH3_BANK_INTEREST) in OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, ScheduleId.SCH_3_MISC_INCOME))
        assertTrue(h(socId, SystemHeadKeys.SCH6_MEMBERS_BONUS) in OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, ScheduleId.SCH_6_NET_PROFIT_SHARE))
        assertTrue(h(socId, SystemHeadKeys.SCH7_RESERVE_FUND) in OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, ScheduleId.SCH_7_RESERVES_FUNDS))
        assertTrue(h(socId, SystemHeadKeys.SCH8_FIXED_DEPOSIT) in OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, ScheduleId.SCH_8_FIXED_DEPOSITS))
        assertTrue("Lactometer Set" in OpeningSubHeadCatalog.currentYearNotesForSchedule(input, ScheduleId.FIXED_ASSETS))
    }
}
