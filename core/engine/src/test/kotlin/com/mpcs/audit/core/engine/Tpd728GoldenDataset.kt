package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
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
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money

/**
 * TEST FIXTURE ONLY — UNVERIFIED BY ACCOUNTANT.
 *
 * Synthetic golden dataset for "TPD 728" (2024-25, ended 31-03-2025) constructed with
 * hand-computed expected values across all 8 schedules, Union 3-section calc (D2),
 * Bank entries including an error reversal, Fixed Deposits, Schedule 6 percentage & amount
 * divisions, and opening/prior-BS agreement (Check #7).
 *
 * Replace with a real audited report fixture once supplied by the domain auditor.
 */
object Tpd728GoldenDataset {
    const val STATUS_BANNER = "UNVERIFIED BY ACCOUNTANT / FAKE TEST DATA"
    const val SOCIETY_ID = "soc-tpd-728"
    const val YEAR_ID = "year-tpd-728-2024-25"

    private fun h(sysKey: String): String = SystemHeadSeeds.deterministicHeadId(SOCIETY_ID, sysKey)

    fun buildInput(
        assumptions: AccountingAssumptions = AccountingAssumptions(),
        includePriorBsLines: Boolean = true,
    ): AuditInput {
        val society = Society(
            id = SOCIETY_ID,
            code = "TPD 728",
            nameEn = "TPD 728 Sample Primary Milk Producers' Cooperative Society",
            nameTa = "TPD 728 மாதிரி பால் உற்பத்தியாளர் கூட்டுறவு சங்கம்",
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L,
        )
        val year = AuditYear(
            id = YEAR_ID,
            societyId = SOCIETY_ID,
            label = "2024-25",
            startDateIso = "2024-04-01",
            endDateIso = "2025-03-31",
            status = AuditYearStatus.DRAFT,
            assumptions = assumptions,
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L,
        )
        val heads = SystemHeadSeeds.createForSociety(SOCIETY_ID)

        val openingBalances = listOf(
            OpeningBalance("ob-cash", YEAR_ID, OpeningKind.CASH_OB, null, Money.ofRupees(2_500)),
            OpeningBalance("ob-bank", YEAR_ID, OpeningKind.BANK_OB, null, Money.ofRupees(1_90_000)),
            OpeningBalance("ob-sc", YEAR_ID, OpeningKind.SHARE_CAPITAL_OB, null, Money.ofRupees(1_10_000)),
            OpeningBalance("ob-fa", YEAR_ID, OpeningKind.FIXED_ASSETS_OB, null, Money.ofRupees(1_20_000)),
            OpeningBalance("ob-up", YEAR_ID, OpeningKind.UNDIVIDED_PROFIT_OB, null, Money.ofRupees(2_00_000)),
            OpeningBalance("ob-prov", YEAR_ID, OpeningKind.PROVISIONS_OB, null, Money.ofRupees(10_000)),
            // Sch 1-3 last-year dues (col C)
            OpeningBalance("ob-s1-weld", YEAR_ID, OpeningKind.SCH1_LAST_YEAR_DUE_C, h(SystemHeadKeys.SCH1_CAN_WELDING), Money.ofRupees(1_200)),
            OpeningBalance("ob-s2-sal", YEAR_ID, OpeningKind.SCH2_LAST_YEAR_DUE_C, h(SystemHeadKeys.SCH2_SALARY), Money.ofRupees(14_000)),
            OpeningBalance("ob-s2-eb", YEAR_ID, OpeningKind.SCH2_LAST_YEAR_DUE_C, h(SystemHeadKeys.SCH2_EB_BILL), Money.ofRupees(1_800)),
            OpeningBalance("ob-s3-int", YEAR_ID, OpeningKind.SCH3_LAST_YEAR_DUE_C, h(SystemHeadKeys.SCH3_BANK_INTEREST), Money.ofRupees(1_500)),
            // Sch 4 Creditors O/B
            OpeningBalance("ob-s4-milk", YEAR_ID, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Money.ofRupees(85_000)),
            OpeningBalance("ob-s4-bmc", YEAR_ID, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), Money.ofRupees(4_000)),
            OpeningBalance("ob-s4-epf", YEAR_ID, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_EPF), Money.ofRupees(3_000)),
            // Sch 5 Debtors O/B
            OpeningBalance("ob-s5-union", YEAR_ID, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), Money.ofRupees(95_000)),
            OpeningBalance("ob-s5-cf", YEAR_ID, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(12_000)),
            OpeningBalance("ob-s5-mem", YEAR_ID, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), Money.ofRupees(8_000)),
            // Sch 6 Payable O/B
            OpeningBalance("ob-s6-rd", YEAR_ID, OpeningKind.SCH6_PAYABLE_OB, h(SystemHeadKeys.SCH6_COOP_RD_FUND), Money.ofRupees(3_000)),
            OpeningBalance("ob-s6-edu", YEAR_ID, OpeningKind.SCH6_PAYABLE_OB, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), Money.ofRupees(2_000)),
            OpeningBalance("ob-s6-ebonus", YEAR_ID, OpeningKind.SCH6_PAYABLE_OB, h(SystemHeadKeys.SCH6_EMPLOYEES_BONUS), Money.ofRupees(8_000)),
            OpeningBalance("ob-s6-div", YEAR_ID, OpeningKind.SCH6_PAYABLE_OB, h(SystemHeadKeys.SCH6_MEMBERS_DIVIDEND), Money.ofRupees(12_000)),
            // Sch 7 Reserves O/B
            OpeningBalance("ob-s7-rf", YEAR_ID, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_RESERVE_FUND), Money.ofRupees(1_40_000)),
            OpeningBalance("ob-s7-bf", YEAR_ID, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_BUILDING_FUND), Money.ofRupees(60_000)),
            OpeningBalance("ob-s7-cdf", YEAR_ID, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_CATTLE_DEV_FUND), Money.ofRupees(25_000)),
            OpeningBalance("ob-s7-gwf", YEAR_ID, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_GENERAL_WELFARE_FUND), Money.ofRupees(15_000)),
        )

        val priorBs = if (!includePriorBsLines) emptyList() else listOf(
            PriorYearStatementLine("p-l-sc", YEAR_ID, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_SHARE_CAPITAL, "Share Capital", "பங்கு மூலதனம்", 1, Money.ofRupees(1_10_000)),
            PriorYearStatementLine("p-l-rf", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH7_RESERVE_FUND), StatementLineKeys.BS_LIAB_RESERVE_PREFIX + h(SystemHeadKeys.SCH7_RESERVE_FUND), "Reserve Fund", "காப்புநிதி", 2, Money.ofRupees(1_40_000)),
            PriorYearStatementLine("p-l-bf", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH7_BUILDING_FUND), StatementLineKeys.BS_LIAB_RESERVE_PREFIX + h(SystemHeadKeys.SCH7_BUILDING_FUND), "Building Fund", "கட்டிட நிதி", 3, Money.ofRupees(60_000)),
            PriorYearStatementLine("p-l-cdf", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH7_CATTLE_DEV_FUND), StatementLineKeys.BS_LIAB_RESERVE_PREFIX + h(SystemHeadKeys.SCH7_CATTLE_DEV_FUND), "Cattle Development Fund", "கால்நடை மேம்பாட்டு நிதி", 4, Money.ofRupees(25_000)),
            PriorYearStatementLine("p-l-gwf", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH7_GENERAL_WELFARE_FUND), StatementLineKeys.BS_LIAB_RESERVE_PREFIX + h(SystemHeadKeys.SCH7_GENERAL_WELFARE_FUND), "General Welfare Fund", "பொதுநல நிதி", 5, Money.ofRupees(15_000)),
            PriorYearStatementLine("p-l-rd", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH6_COOP_RD_FUND), StatementLineKeys.BS_LIAB_NET_PROFIT_SHARE_PREFIX + h(SystemHeadKeys.SCH6_COOP_RD_FUND), "Co-operative R&D Fund", "கூட்டுறவு ஆராய்ச்சி நிதி", 6, Money.ofRupees(3_000)),
            PriorYearStatementLine("p-l-edu", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), StatementLineKeys.BS_LIAB_NET_PROFIT_SHARE_PREFIX + h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), "Co-operative Education Fund", "கூட்டுறவு கல்வி நிதி", 7, Money.ofRupees(2_000)),
            PriorYearStatementLine("p-l-eb", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH6_EMPLOYEES_BONUS), StatementLineKeys.BS_LIAB_NET_PROFIT_SHARE_PREFIX + h(SystemHeadKeys.SCH6_EMPLOYEES_BONUS), "Employees' Bonus", "ஊழியர்கள் மிகை ஊதியம்", 8, Money.ofRupees(8_000)),
            PriorYearStatementLine("p-l-div", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH6_MEMBERS_DIVIDEND), StatementLineKeys.BS_LIAB_NET_PROFIT_SHARE_PREFIX + h(SystemHeadKeys.SCH6_MEMBERS_DIVIDEND), "Dividend on Members' Shares", "பங்கு ஈவுத்தொகை", 9, Money.ofRupees(12_000)),
            PriorYearStatementLine("p-l-cm", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), "Milk purchase payable", "பால் கொள்முதல் கொடுக்க வேண்டியது", 10, Money.ofRupees(85_000)),
            PriorYearStatementLine("p-l-cb", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(SystemHeadKeys.SCH4_BMC_HONORARIUM), "BMC honorarium", "BMC மதிப்பூதியம்", 11, Money.ofRupees(4_000)),
            PriorYearStatementLine("p-l-ce", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH4_EPF), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(SystemHeadKeys.SCH4_EPF), "EPF", "EPF", 12, Money.ofRupees(3_000)),
            PriorYearStatementLine("p-l-cf", YEAR_ID, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH5_CATTLE_FEED), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 13, Money.ofRupees(10_000)),
            PriorYearStatementLine("p-l-oe", YEAR_ID, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_OUTSTANDING_EXPENSES, "Outstanding expenses", "கொடுபட வேண்டிய செலவுகள்", 14, Money.ofRupees(17_000)),
            PriorYearStatementLine("p-l-pr", YEAR_ID, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_PROVISIONS, "Provisions", "ஒதுக்கீடுகள்", 14, Money.ofRupees(10_000)),
            // Closed prior year keeps Undivided Profit of earlier years (1,20,000) & Net Profit of the year (80,000) SEPARATE
            PriorYearStatementLine("p-l-up", YEAR_ID, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER, "Undivided Profit of earlier years", "முந்தைய ஆண்டுகளின் பிரிக்கப்படாத இலாபம்", 15, Money.ofRupees(1_20_000)),
            PriorYearStatementLine("p-l-np", YEAR_ID, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR, "Net Profit of the year", "நடப்பு ஆண்டு நிகர இலாபம்", 16, Money.ofRupees(80_000)),
            // Assets
            PriorYearStatementLine("p-a-cash", YEAR_ID, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_IN_HAND, "Cash in hand", "கைரொக்கம்", 1, Money.ofRupees(2_500)),
            PriorYearStatementLine("p-a-bank", YEAR_ID, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_AT_BANK, "Cash at bank", "வங்கி ரொக்கம்", 2, Money.ofRupees(1_90_000)),
            PriorYearStatementLine("p-a-fd", YEAR_ID, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_FIXED_DEPOSITS, "Fixed Deposits", "நிரந்தர வைப்புத் தொகைகள்", 3, Money.ofRupees(2_50_000)),
            PriorYearStatementLine("p-a-du", YEAR_ID, PriorStatementType.BS_ASSETS, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(SystemHeadKeys.SCH5_UNION_MILK_SALES), "Union milk sales", "ஒன்றிய பால் விற்பனை", 4, Money.ofRupees(95_000)),
            PriorYearStatementLine("p-a-dcf", YEAR_ID, PriorStatementType.BS_ASSETS, h(SystemHeadKeys.SCH5_CATTLE_FEED), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 5, Money.ofRupees(12_000)),
            PriorYearStatementLine("p-a-dm", YEAR_ID, PriorStatementType.BS_ASSETS, h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), "Member advance", "உறுப்பினர் முன்பணம்", 6, Money.ofRupees(8_000)),
            PriorYearStatementLine("p-a-ir", YEAR_ID, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_INCOME_RECEIVABLE, "Income receivable", "வரவேண்டிய வருமானம்", 7, Money.ofRupees(1_500)),
            PriorYearStatementLine("p-a-stk", YEAR_ID, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CLOSING_STOCK, "Closing Stock", "இறுதி இருப்பு சரக்கு", 8, Money.ofRupees(25_000)),
            PriorYearStatementLine("p-a-fa", YEAR_ID, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET, "Fixed Assets (net)", "நிரந்தர சொத்துக்கள் (நிகர)", 9, Money.ofRupees(1_20_000)),
        )

        val milkPurchases = listOf(
            MilkPurchase("mp-cow", YEAR_ID, h(SystemHeadKeys.MILK_PURCHASE_COW), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(40_000_00L), Money.ofRupees(14_00_000)),
            MilkPurchase("mp-buf", YEAR_ID, h(SystemHeadKeys.MILK_PURCHASE_BUFFALO), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(5_000_00L), Money.ofRupees(2_25_000)),
        )

        val milkSales = listOf(
            MilkSale("ms-local", YEAR_ID, MilkSaleType.LOCAL, h(SystemHeadKeys.MILK_SALE_LOCAL), null, null, Litres(4_500_00L), Money.ofRupees(1_80_000)),
            MilkSale("ms-ucow", YEAR_ID, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), null, null, Litres(35_400_00L), Money.ofRupees(13_45_200)),
            MilkSale("ms-ubuf", YEAR_ID, MilkSaleType.UNION_BUFFALO, h(SystemHeadKeys.MILK_SALE_UNION_BUFFALO), null, null, Litres(4_900_00L), Money.ofRupees(2_35_200)),
            MilkSale("ms-free", YEAR_ID, MilkSaleType.STAFF_FREE, h(SystemHeadKeys.MILK_SALE_STAFF_FREE), null, null, Litres(120_00L), Money.ofRupees(4_800)),
        )

        val dayBookEntries = listOf(
            // Part 1 Receipts
            DayBookEntry("db-r-sc", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(15_000)),
            DayBookEntry("db-r-pv", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1B_DIRECT_INCOME_MISC, h(SystemHeadKeys.SCH3_PAISA_VARAVU), amount = Money.ofRupees(800)),
            DayBookEntry("db-r-adm", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1B_DIRECT_INCOME_MISC, h(SystemHeadKeys.SCH3_ADMISSION_FEES), amount = Money.ofRupees(1_200)),
            DayBookEntry("db-r-d-cf", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_CATTLE_FEED), amount = Money.ofRupees(1_15_000)),
            DayBookEntry("db-r-d-bp", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_BY_PRODUCTS), amount = Money.ofRupees(14_000)),
            DayBookEntry("db-r-d-mm", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_MINERAL_MIXTURE), amount = Money.ofRupees(11_000)),
            DayBookEntry("db-r-d-sem", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_SEMEN), amount = Money.ofRupees(5_500)),
            DayBookEntry("db-r-d-mem", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), amount = Money.ofRupees(6_000)),
            DayBookEntry("db-r-d-tds", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_TDS_Q), amount = Money.ofRupees(2_000)),
            DayBookEntry("db-r-d-nlm", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_NLM_INSURANCE), amount = Money.ofRupees(3_200)),
            DayBookEntry("db-r-d-anna", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), amount = Money.ofRupees(9_500)),
            DayBookEntry("db-r-d-exg", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_EX_GRATIA_MEMBER), amount = Money.ofRupees(1_800)),
            DayBookEntry("db-r-c-epf", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED, h(SystemHeadKeys.SCH4_EPF_MEMBER_DED), amount = Money.ofRupees(6_000)),
            DayBookEntry("db-r-c-fbf", YEAR_ID, DayBookPart.RECEIPT, DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED, h(SystemHeadKeys.SCH4_FBF_MEMBER_DED), amount = Money.ofRupees(1_200)),
            // Part 2 Payments
            DayBookEntry("db-p-weld", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(SystemHeadKeys.SCH1_CAN_WELDING), amount = Money.ofRupees(3_500)),
            DayBookEntry("db-p-clean", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(SystemHeadKeys.SCH1_CLEANING_MATERIALS), amount = Money.ofRupees(2_500)),
            DayBookEntry("db-p-sal", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = Money.ofRupees(72_000)),
            DayBookEntry("db-p-rent", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SOCIETY_RENT), amount = Money.ofRupees(12_000)),
            DayBookEntry("db-p-eb", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_EB_BILL), amount = Money.ofRupees(8_400)),
            DayBookEntry("db-p-stat", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_STATIONERY), amount = Money.ofRupees(2_200)),
            DayBookEntry("db-p-aud", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_AUDIT_FEES), amount = Money.ofRupees(5_000)),
            DayBookEntry("db-p-pong", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_PONGAL_PARISU), amount = Money.ofRupees(6_000)),
            DayBookEntry("db-p-d-mem", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2C_SUNDRY_DEBTOR_PAID, h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), amount = Money.ofRupees(10_000)),
            DayBookEntry("db-p-c-milk", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), amount = Money.ofRupees(16_16_000)),
            DayBookEntry("db-p-c-bmc", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), amount = Money.ofRupees(46_000)),
            DayBookEntry("db-p-c-epf", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_EPF), amount = Money.ofRupees(2_500)),
            DayBookEntry("db-p-nps-rd", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2F_NET_PROFIT_SHARE_PAID, h(SystemHeadKeys.SCH6_COOP_RD_FUND), amount = Money.ofRupees(3_000)),
            DayBookEntry("db-p-nps-edu", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2F_NET_PROFIT_SHARE_PAID, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), amount = Money.ofRupees(2_000)),
            DayBookEntry("db-p-nps-eb", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2F_NET_PROFIT_SHARE_PAID, h(SystemHeadKeys.SCH6_EMPLOYEES_BONUS), amount = Money.ofRupees(8_000)),
            DayBookEntry("db-p-nps-div", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2F_NET_PROFIT_SHARE_PAID, h(SystemHeadKeys.SCH6_MEMBERS_DIVIDEND), amount = Money.ofRupees(10_000)),
            DayBookEntry("db-p-sc-ret", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2G_SHARE_CAPITAL_RETURNED, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(5_000)),
            DayBookEntry("db-p-fund-use", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2I_FUNDS_UTILISED, h(SystemHeadKeys.SCH7_GENERAL_WELFARE_FUND), amount = Money.ofRupees(4_000)),
            DayBookEntry("db-p-fa", YEAR_ID, DayBookPart.PAYMENT, DayBookCategory.P2J_FIXED_ASSET_PURCHASED, h(SystemHeadKeys.FIXED_ASSETS), amount = Money.ofRupees(15_000)),
        )

        val bankEntries = listOf(
            // Debits (out of bank)
            BankEntry("bk-d-wd", YEAR_ID, BankSide.DEBIT, BankCategory.D_CASH_WITHDRAWN, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(16_35_000)),
            BankEntry("bk-d-com", YEAR_ID, BankSide.DEBIT, BankCategory.D_BANK_COMMISSION, h(SystemHeadKeys.SCH2_BANK_COMMISSION), amount = Money.ofRupees(600)),
            // Credits (into bank)
            BankEntry("bk-c-uni", YEAR_ID, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = Money.ofRupees(14_30_400)),
            BankEntry("bk-c-int", YEAR_ID, BankSide.CREDIT, BankCategory.C_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), amount = Money.ofRupees(12_000)),
            BankEntry(
                id = "bk-c-rev",
                yearId = YEAR_ID,
                side = BankSide.CREDIT,
                category = BankCategory.C_PAYMENT_RETURNED_ERROR,
                headId = h(SystemHeadKeys.SCH2_SALARY),
                customTargetSchedule = ScheduleId.SCH_2_EC_EXPENSES,
                customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                amount = Money.ofRupees(2_000),
            ),
            BankEntry("bk-c-dep", YEAR_ID, BankSide.CREDIT, BankCategory.C_CASH_DEPOSIT, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(1_20_000)),
        )

        val unionLines = listOf(
            // Last year due (A1/D1)
            UnionLine("ul-ly-cf", YEAR_ID, UnionSection.LAST_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(10_000)),
            UnionLine("ul-ly-ln2", YEAR_ID, UnionSection.LAST_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_LN2, h(SystemHeadKeys.SCH1_LN2), Money.ofRupees(500)),
            UnionLine("ul-ly-bmc", YEAR_ID, UnionSection.LAST_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), Money.ofRupees(4_000)),
            // Current year (A2/D2)
            UnionLine("ul-cy-cf", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(1_20_000)),
            UnionLine("ul-cy-bp", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_BY_PRODUCTS, h(SystemHeadKeys.SCH5_BY_PRODUCTS), Money.ofRupees(15_000)),
            UnionLine("ul-cy-mm", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_MINERAL_MIXTURE, h(SystemHeadKeys.SCH5_MINERAL_MIXTURE), Money.ofRupees(12_000)),
            UnionLine("ul-cy-sem", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_SEMEN, h(SystemHeadKeys.SCH5_SEMEN), Money.ofRupees(6_000)),
            UnionLine("ul-cy-ln2", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_LN2, h(SystemHeadKeys.SCH1_LN2), Money.ofRupees(6_000)),
            UnionLine("ul-cy-flag", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_FLAG_DAY, h(SystemHeadKeys.SCH1_FLAG_DAY), Money.ofRupees(1_000)),
            UnionLine("ul-cy-inc", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_MPCS_INCENTIVE, h(SystemHeadKeys.SCH1_MPCS_INCENTIVE), Money.ofRupees(3_000)),
            UnionLine("ul-cy-tds", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_TDS_Q, h(SystemHeadKeys.SCH5_TDS_Q), Money.ofRupees(2_400)),
            UnionLine("ul-cy-nlm", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_NLM_INSURANCE, h(SystemHeadKeys.SCH5_NLM_INSURANCE), Money.ofRupees(3_600)),
            UnionLine("ul-cy-anna", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_ANNA_FUND, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), Money.ofRupees(11_000)),
            UnionLine("ul-cy-exg", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_EX_GRATIA, h(SystemHeadKeys.SCH5_EX_GRATIA_MEMBER), Money.ofRupees(4_000)),
            UnionLine("ul-cy-bmc", YEAR_ID, UnionSection.CURRENT_YEAR, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), Money.ofRupees(48_000)),
            // Pending at year end (A3/D3)
            UnionLine("ul-pd-cf", YEAR_ID, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(11_000)),
            UnionLine("ul-pd-ln2", YEAR_ID, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_LN2, h(SystemHeadKeys.SCH1_LN2), Money.ofRupees(500)),
            UnionLine("ul-pd-bmc", YEAR_ID, UnionSection.PENDING, UnionDirection.ADDITION, UnionLineCategory.ADD_BMC_HONORARIUM, h(SystemHeadKeys.SCH4_BMC_HONORARIUM), Money.ofRupees(4_000)),
        )

        val scheduleInputs = listOf(
            ScheduleInput("si-1-weld", YEAR_ID, ScheduleId.SCH_1_TRADING_EXPENSES, h(SystemHeadKeys.SCH1_CAN_WELDING), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(800)),
            ScheduleInput("si-2-sal", YEAR_ID, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_SALARY), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(6_000)),
            ScheduleInput("si-2-rent", YEAR_ID, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_SOCIETY_RENT), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(1_000)),
            ScheduleInput("si-2-eb", YEAR_ID, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_EB_BILL), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(900)),
            ScheduleInput("si-2-aud", YEAR_ID, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_AUDIT_FEES), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(5_000)),
            ScheduleInput("si-3-int", YEAR_ID, ScheduleId.SCH_3_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(2_500)),
        )

        // TEST FIXTURE ONLY — sample rates in basis points (100 bps = 1.00%)
        val schedule6Rows = listOf(
            Schedule6Row("s6-rf", YEAR_ID, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT, BasisPoints(2500L).value, Sch6HeadType.RETAINED),
            Schedule6Row("s6-rd", YEAR_ID, h(SystemHeadKeys.SCH6_COOP_RD_FUND), Sch6EntryMode.PERCENT, BasisPoints(300L).value, Sch6HeadType.PAYABLE),
            Schedule6Row("s6-edu", YEAR_ID, h(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND), Sch6EntryMode.PERCENT, BasisPoints(200L).value, Sch6HeadType.PAYABLE),
            Schedule6Row("s6-bf", YEAR_ID, h(SystemHeadKeys.SCH6_BUILDING_FUND), Sch6EntryMode.PERCENT, BasisPoints(1000L).value, Sch6HeadType.RETAINED),
            Schedule6Row("s6-cdf", YEAR_ID, h(SystemHeadKeys.SCH6_CATTLE_DEV_FUND), Sch6EntryMode.AMOUNT, Money.ofRupees(10_000).paise, Sch6HeadType.RETAINED),
            Schedule6Row("s6-gwf", YEAR_ID, h(SystemHeadKeys.SCH6_GENERAL_WELFARE_FUND), Sch6EntryMode.AMOUNT, Money.ofRupees(5_000).paise, Sch6HeadType.RETAINED),
            Schedule6Row("s6-eb", YEAR_ID, h(SystemHeadKeys.SCH6_EMPLOYEES_BONUS), Sch6EntryMode.AMOUNT, Money.ofRupees(15_000).paise, Sch6HeadType.PAYABLE),
            Schedule6Row("s6-div", YEAR_ID, h(SystemHeadKeys.SCH6_MEMBERS_DIVIDEND), Sch6EntryMode.AMOUNT, Money.ofRupees(20_000).paise, Sch6HeadType.PAYABLE),
            Schedule6Row("s6-mb", YEAR_ID, h(SystemHeadKeys.SCH6_MEMBERS_BONUS), Sch6EntryMode.AMOUNT, Money.ofRupees(30_000).paise, Sch6HeadType.PAYABLE),
        )

        val stockItems = listOf(
            StockItem("st-ob-cf", YEAR_ID, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 2000L, Money.ofRupees(1_200), Money.ofRupees(24_000), isOverrideValue = false, isOpening = true),
            StockItem("st-ob-mm", YEAR_ID, h(SystemHeadKeys.SCH5_MINERAL_MIXTURE), "Mineral mixture", "தாது உப்புக் கலவை", 1000L, Money.ofRupees(100), Money.ofRupees(1_000), isOverrideValue = false, isOpening = true),
            StockItem("st-cb-cf", YEAR_ID, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 2500L, Money.ofRupees(1_200), Money.ofRupees(30_000), isOverrideValue = false, isOpening = false),
            StockItem("st-cb-mm", YEAR_ID, h(SystemHeadKeys.SCH5_MINERAL_MIXTURE), "Mineral mixture", "தாது உப்புக் கலவை", 2000L, Money.ofRupees(100), Money.ofRupees(2_000), isOverrideValue = false, isOpening = false),
        )

        val fixedDeposits = listOf(
            FixedDeposit("fd-1", YEAR_ID, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "SBI Perambalur", "FD-001", Money.ofRupees(1_50_000), Money.ZERO, Money.ofRupees(50_000)),
            FixedDeposit("fd-2", YEAR_ID, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "DCCB Perambalur", "FD-002", Money.ofRupees(1_00_000), Money.ofRupees(1_00_000), Money.ZERO),
        )

        return AuditInput(
            society = society,
            year = year,
            heads = heads,
            scheduleRowConfigs = emptyList(),
            openingBalances = openingBalances,
            priorYearStatements = priorBs,
            milkPurchases = milkPurchases,
            milkSales = milkSales,
            dayBookEntries = dayBookEntries,
            bankEntries = bankEntries,
            unionPendingDue = Money.ofRupees(1_10_000),
            unionLines = unionLines,
            scheduleInputs = scheduleInputs,
            schedule6Rows = schedule6Rows,
            stockItems = stockItems,
            fixedDeposits = fixedDeposits,
            manualAdjustments = ManualAdjustments(
                yearId = YEAR_ID,
                depreciation = Money.ofRupees(12_000),
                otherProvisions = Money.ofRupees(5_000),
                otherLiabilities = Money.ZERO,
            ),
            confirmations = emptyList(),
        )
    }
}
