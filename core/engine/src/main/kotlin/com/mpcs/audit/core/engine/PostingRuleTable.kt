package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SourceScreen
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionReconciliationResult
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Money

enum class HeadResolution {
    ENTRY_HEAD,
    MILK_PURCHASE_CREDITOR,
    CUSTOM_TARGET_HEAD,
    CUSTOM_MEMBER_HEAD,
    CUSTOM_SOCIETY_HEAD,
    SYSTEM_UNION_MILK_SALES,
    SYSTEM_FREE_MILK_EMPLOYEES,
    SYSTEM_ANNA_FUND_MEMBER,
    SYSTEM_ANNA_FUND_SOCIETY,
    SYSTEM_EX_GRATIA_MEMBER,
    SYSTEM_EX_GRATIA_SOCIETY,
    SYSTEM_BMC_HONORARIUM,
    SYSTEM_BANK_COMMISSION,
}

sealed interface AmountSlice {
    data object Full : AmountSlice
    data class Rational(val numerator: Int, val denominator: Int, val complement: Boolean = false) : AmountSlice
    data class CustomSplit(val isMember: Boolean) : AmountSlice
}

enum class UnionSectionFilter {
    ALL_NET_SETTLED,
    CURRENT_YEAR_ONLY,
}

data class PostingLegSpec(
    val targetArea: PostingTargetArea?,
    val targetColumn: ScheduleColumn?,
    val sign: Int,
    val headResolution: HeadResolution,
    val slice: AmountSlice = AmountSlice.Full,
    val explicitOverride: Boolean = false,
    val unionSectionFilter: UnionSectionFilter = UnionSectionFilter.ALL_NET_SETTLED,
)

data class PostingRule(
    val ruleId: String,
    val sourceCategoryLabel: String,
    val sectionRef: String,
    val descriptionEn: String,
    val descriptionTa: String,
    val legs: List<PostingLegSpec>,
)

/**
 * Pure data-driven posting rule table implementing Section 7 exactly.
 * All non-"Others" entries resolve target schedule/column exclusively from these descriptors.
 */
object PostingRuleTable {

    private val scheduleColumnAreaMap: Map<Pair<ScheduleId, ScheduleColumn>, PostingTargetArea> = mapOf(
        (ScheduleId.SCH_1_TRADING_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED) to PostingTargetArea.SCH_1,
        (ScheduleId.SCH_2_EC_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED) to PostingTargetArea.SCH_2,
        (ScheduleId.SCH_3_MISC_INCOME to ScheduleColumn.COL_A_PAID_OR_RECEIVED) to PostingTargetArea.SCH_3,
        (ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4B_RECEIVED) to PostingTargetArea.SCH_4,
        (ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4C_PAID) to PostingTargetArea.SCH_4,
        (ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5B_PAID) to PostingTargetArea.SCH_5,
        (ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5C_RECEIVED) to PostingTargetArea.SCH_5,
        (ScheduleId.SCH_6_NET_PROFIT_SHARE to ScheduleColumn.COL_6C_PAID) to PostingTargetArea.SCH_6,
        (ScheduleId.SCH_7_RESERVES_FUNDS to ScheduleColumn.COL_7C_UTILISED) to PostingTargetArea.SCH_7,
        (ScheduleId.SCH_8_FIXED_DEPOSITS to ScheduleColumn.COL_8_PLACED) to PostingTargetArea.SCH_8,
        (ScheduleId.SCH_8_FIXED_DEPOSITS to ScheduleColumn.COL_8_MATURED) to PostingTargetArea.SCH_8,
        (ScheduleId.SHARE_CAPITAL to ScheduleColumn.DIRECT_RECEIPT) to PostingTargetArea.BS_SHARE_CAPITAL,
        (ScheduleId.SHARE_CAPITAL to ScheduleColumn.DIRECT_PAYMENT) to PostingTargetArea.BS_SHARE_CAPITAL,
        (ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_RECEIPT) to PostingTargetArea.BS_FIXED_ASSETS,
        (ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_PAYMENT) to PostingTargetArea.BS_FIXED_ASSETS,
        (ScheduleId.FURNITURES to ScheduleColumn.DIRECT_RECEIPT) to PostingTargetArea.BS_FURNITURES,
        (ScheduleId.FURNITURES to ScheduleColumn.DIRECT_PAYMENT) to PostingTargetArea.BS_FURNITURES,
        (ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_RECEIPT) to PostingTargetArea.BS_SHARE_INVESTMENTS,
        (ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_PAYMENT) to PostingTargetArea.BS_SHARE_INVESTMENTS,
    )

    private val receiptInflowTargets: Set<Pair<PostingTargetArea, ScheduleColumn?>> = setOf(
        PostingTargetArea.SCH_3 to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
        PostingTargetArea.SCH_4 to ScheduleColumn.COL_4B_RECEIVED,
        PostingTargetArea.SCH_5 to ScheduleColumn.COL_5C_RECEIVED,
        PostingTargetArea.SCH_8 to ScheduleColumn.COL_8_MATURED,
        PostingTargetArea.BS_SHARE_CAPITAL to ScheduleColumn.DIRECT_RECEIPT,
        PostingTargetArea.BS_FIXED_ASSETS to ScheduleColumn.DIRECT_RECEIPT,
        PostingTargetArea.BS_FURNITURES to ScheduleColumn.DIRECT_RECEIPT,
        PostingTargetArea.BS_SHARE_INVESTMENTS to ScheduleColumn.DIRECT_RECEIPT,
    )

    val milkPurchaseRule = PostingRule(
        ruleId = "MILK_PURCHASE",
        sourceCategoryLabel = "Milk Purchase (Cow / Buffalo / More heads)",
        sectionRef = "7.2",
        descriptionEn = "Posts milk purchase to Sch 4 Milk purchase payable (B), R&C Purchases, and Trading Purchases",
        descriptionTa = "பால் கொள்முதல் → அட்டவணை 4 (B), வரவு-செலவு கொள்முதல், வியாபாரக் கணக்கு கொள்முதல்",
        legs = listOf(
            PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4B_RECEIVED, +1, HeadResolution.MILK_PURCHASE_CREDITOR),
            PostingLegSpec(PostingTargetArea.RC_CHARGES_PURCHASES, null, +1, HeadResolution.ENTRY_HEAD),
            PostingLegSpec(PostingTargetArea.TRADING_PURCHASES, null, +1, HeadResolution.ENTRY_HEAD),
        ),
    )

    val milkSaleRules: Map<MilkSaleType, PostingRule> = mapOf(
        MilkSaleType.LOCAL to PostingRule(
            ruleId = "MILK_SALE_LOCAL",
            sourceCategoryLabel = "Milk Sale – Local",
            sectionRef = "7.3",
            descriptionEn = "Auto-generates Day Book Part 1 receipt, R&C Sales, and Trading Sales",
            descriptionTa = "உள்ளூர் பால் விற்பனை → நாள் புத்தகம் பகுதி 1 வரவு, வரவு-செலவு விற்பனை, வியாபாரக் கணக்கு விற்பனை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        MilkSaleType.UNION_COW to PostingRule(
            ruleId = "MILK_SALE_UNION_COW",
            sourceCategoryLabel = "Milk Sale – Union Cow",
            sectionRef = "7.3",
            descriptionEn = "Posts to Sch 5 Union milk sales Paid (B), R&C Sales, and Trading Sales",
            descriptionTa = "ஒன்றிய பசும்பால் விற்பனை → அட்டவணை 5 (B), வரவு-செலவு விற்பனை, வியாபாரக் கணக்கு விற்பனை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID, +1, HeadResolution.SYSTEM_UNION_MILK_SALES),
                PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        MilkSaleType.UNION_BUFFALO to PostingRule(
            ruleId = "MILK_SALE_UNION_BUFFALO",
            sourceCategoryLabel = "Milk Sale – Union Buffalo",
            sectionRef = "7.3",
            descriptionEn = "Posts to Sch 5 Union milk sales Paid (B), R&C Sales, and Trading Sales",
            descriptionTa = "ஒன்றிய எருமைப்பால் விற்பனை → அட்டவணை 5 (B), வரவு-செலவு விற்பனை, வியாபாரக் கணக்கு விற்பனை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID, +1, HeadResolution.SYSTEM_UNION_MILK_SALES),
                PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        MilkSaleType.STAFF_FREE to PostingRule(
            ruleId = "MILK_SALE_STAFF_FREE",
            sourceCategoryLabel = "Milk Sale – Free milk to employees",
            sectionRef = "7.3",
            descriptionEn = "Posts to Sch 2 Free milk to employees (A), R&C Sales, and Trading Sales",
            descriptionTa = "ஊழியர் இலவசப் பால் → அட்டவணை 2 (A), வரவு-செலவு விற்பனை, வியாபாரக் கணக்கு விற்பனை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.SCH_2, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.SYSTEM_FREE_MILK_EMPLOYEES),
                PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
    )

    val extraMilkSaleCounterRules: Map<MilkSaleCounterTarget, PostingRule> = mapOf(
        MilkSaleCounterTarget.CASH_DAYBOOK to PostingRule(
            ruleId = "MILK_SALE_OTHER_CASH",
            sourceCategoryLabel = "Milk Sale – Other (Cash counter-leg)",
            sectionRef = "7.3 / G3",
            descriptionEn = "Posts to Day Book Part 1, R&C Sales, and Trading Sales",
            descriptionTa = "கூடுதல் பால் விற்பனை (ரொக்கம்) → நாள் புத்தகம் 1, வரவு-செலவு விற்பனை, வியாபாரக் கணக்கு",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        MilkSaleCounterTarget.DEBTOR_SCH5 to PostingRule(
            ruleId = "MILK_SALE_OTHER_DEBTOR",
            sourceCategoryLabel = "Milk Sale – Other (Sch 5 Debtor counter-leg)",
            sectionRef = "7.3 / G3",
            descriptionEn = "Posts to Sch 5 Paid (B), R&C Sales, and Trading Sales",
            descriptionTa = "கூடுதல் பால் விற்பனை (அட்டவணை 5 B) → வரவேண்டிய இனங்கள், விற்பனை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID, +1, HeadResolution.CUSTOM_TARGET_HEAD),
                PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        MilkSaleCounterTarget.EXPENSE_SCH2 to PostingRule(
            ruleId = "MILK_SALE_OTHER_EXPENSE",
            sourceCategoryLabel = "Milk Sale – Other (Sch 2 Expense counter-leg)",
            sectionRef = "7.3 / G3",
            descriptionEn = "Posts to Sch 2 (A), R&C Sales, and Trading Sales",
            descriptionTa = "கூடுதல் பால் விற்பனை (அட்டவணை 2 A) → நிருவாகச் செலவு, விற்பனை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.SCH_2, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.CUSTOM_TARGET_HEAD),
                PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        MilkSaleCounterTarget.BANK_CREDIT to PostingRule(
            ruleId = "MILK_SALE_OTHER_BANK",
            sourceCategoryLabel = "Milk Sale – Other (Bank Credit counter-leg)",
            sectionRef = "7.3 / G3",
            descriptionEn = "Posts directly to Bank Credit Total, R&C Sales, and Trading Sales",
            descriptionTa = "கூடுதல் பால் விற்பனை (வங்கி வரவு) → வங்கி வரவு, விற்பனை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_CREDIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
    )

    val dayBookRules: Map<DayBookCategory, PostingRule> = mapOf(
        DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED to PostingRule(
            ruleId = "DB_1A_SHARE_CAPITAL_REC",
            sourceCategoryLabel = "Day Book Part 1 a – Share Capital received",
            sectionRef = "7.4.1a",
            descriptionEn = "Posts to Day Book Receipt and Balance Sheet Share Capital (+)",
            descriptionTa = "நாள் புத்தகம் வரவு மற்றும் பங்கு மூலதனம் (+)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.BS_SHARE_CAPITAL, ScheduleColumn.DIRECT_RECEIPT, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.R1B_DIRECT_INCOME_MISC to PostingRule(
            ruleId = "DB_1B_DIRECT_INCOME",
            sourceCategoryLabel = "Day Book Part 1 b – Direct incomes (Paisa varavu / Admission fees / Others)",
            sectionRef = "7.4.1b",
            descriptionEn = "Posts to Day Book Receipt and Sch 3 Misc Income (A)",
            descriptionTa = "நாள் புத்தகம் வரவு மற்றும் அட்டவணை 3 (A)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_3, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED to PostingRule(
            ruleId = "DB_1C_DEBTOR_RECEIVED",
            sourceCategoryLabel = "Day Book Part 1 c – Sundry Debtors received",
            sectionRef = "7.4.1c",
            descriptionEn = "Posts to Day Book Receipt and Sch 5 Sundry Debtors Received (C)",
            descriptionTa = "நாள் புத்தகம் வரவு மற்றும் அட்டவணை 5 வரவு (C)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_5, ScheduleColumn.COL_5C_RECEIVED, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED to PostingRule(
            ruleId = "DB_1D_CREDITOR_RECEIVED",
            sourceCategoryLabel = "Day Book Part 1 d – Sundry Creditors received",
            sectionRef = "7.4.1d",
            descriptionEn = "Posts to Day Book Receipt and Sch 4 Sundry Creditors Received (B)",
            descriptionTa = "நாள் புத்தகம் வரவு மற்றும் அட்டவணை 4 வரவு (B)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4B_RECEIVED, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.R1E_BANK_WITHDRAWN to PostingRule(
            ruleId = "DB_1E_BANK_WITHDRAWN",
            sourceCategoryLabel = "Day Book Part 1 e – Bank withdrawn",
            sectionRef = "7.4.1e / 7.6",
            descriptionEn = "Posts to Day Book Receipt and maps to the selected Bank's Cash Withdrawn (Debit a)",
            descriptionTa = "நாள் புத்தகம் வரவு மற்றும் தேர்ந்தெடுத்த வங்கியின் ரொக்கம் எடுத்தது (பற்று a)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.BANK_DEBIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.R1_OTHER to PostingRule(
            ruleId = "DB_1_OTHER",
            sourceCategoryLabel = "Day Book Part 1 – Others (explicit mapping)",
            sectionRef = "7.4.1",
            descriptionEn = "Posts to Day Book Receipt and user-selected target schedule/column",
            descriptionTa = "நாள் புத்தகம் வரவு மற்றும் பயனர் தேர்ந்தெடுத்த அட்டவணை/நெடுவரிசை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(null, null, +1, HeadResolution.ENTRY_HEAD, explicitOverride = true),
            ),
        ),
        DayBookCategory.P2A_TRADE_EXPENSE to PostingRule(
            ruleId = "DB_2A_TRADE_EXP",
            sourceCategoryLabel = "Day Book Part 2 a – Trade expenses",
            sectionRef = "7.4.2a",
            descriptionEn = "Posts to Day Book Payment and Sch 1 Trade Expenses (A)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் அட்டவணை 1 (A)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_1, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2B_EC_EXPENSE to PostingRule(
            ruleId = "DB_2B_EC_EXP",
            sourceCategoryLabel = "Day Book Part 2 b – E&C expenses",
            sectionRef = "7.4.2b",
            descriptionEn = "Posts to Day Book Payment and Sch 2 E&C Expenses (A)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் அட்டவணை 2 (A)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_2, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2C_SUNDRY_DEBTOR_PAID to PostingRule(
            ruleId = "DB_2C_DEBTOR_PAID",
            sourceCategoryLabel = "Day Book Part 2 c – Sundry Debtors paid",
            sectionRef = "7.4.2c",
            descriptionEn = "Posts to Day Book Payment and Sch 5 Sundry Debtors Paid (B)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் அட்டவணை 5 கொடுத்தது (B)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2D_SUNDRY_CREDITOR_PAID to PostingRule(
            ruleId = "DB_2D_CREDITOR_PAID",
            sourceCategoryLabel = "Day Book Part 2 d – Sundry Creditors paid",
            sectionRef = "7.4.2d",
            descriptionEn = "Posts to Day Book Payment and Sch 4 Sundry Creditors Paid (C)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் அட்டவணை 4 செலுத்தியது (C)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4C_PAID, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2F_NET_PROFIT_SHARE_PAID to PostingRule(
            ruleId = "DB_2F_NPS_PAID",
            sourceCategoryLabel = "Day Book Part 2 f – Net Profit Share paid",
            sectionRef = "7.4.2f",
            descriptionEn = "Posts to Day Book Payment and Sch 6 Paid (C)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் அட்டவணை 6 செலுத்தியது (C)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_6, ScheduleColumn.COL_6C_PAID, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2G_SHARE_CAPITAL_RETURNED to PostingRule(
            ruleId = "DB_2G_SHARE_CAPITAL_RET",
            sourceCategoryLabel = "Day Book Part 2 g – Share Capital returned",
            sectionRef = "7.4.2g",
            descriptionEn = "Posts to Day Book Payment and reduces Balance Sheet Share Capital (-)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் பங்கு மூலதனம் திருப்பியது (-)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.BS_SHARE_CAPITAL, ScheduleColumn.DIRECT_PAYMENT, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2I_FUNDS_UTILISED to PostingRule(
            ruleId = "DB_2I_FUNDS_UTILISED",
            sourceCategoryLabel = "Day Book Part 2 i – Funds utilised",
            sectionRef = "7.4.2i",
            descriptionEn = "Posts to Day Book Payment and Sch 7 Utilised (C)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் அட்டவணை 7 பயன்படுத்தியது (C)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_7, ScheduleColumn.COL_7C_UTILISED, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2J_FIXED_ASSET_PURCHASED to PostingRule(
            ruleId = "DB_2J_FIXED_ASSET_PURCH",
            sourceCategoryLabel = "Day Book Part 2 j – Fixed asset purchased",
            sectionRef = "7.4.2j",
            descriptionEn = "Posts to Day Book Payment and adds to Balance Sheet Fixed Assets (+)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் நிரந்தர சொத்துக்கள் (+)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.BS_FIXED_ASSETS, ScheduleColumn.DIRECT_PAYMENT, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2K_BANK_CASH_DEPOSIT to PostingRule(
            ruleId = "DB_2K_BANK_CASH_DEPOSIT",
            sourceCategoryLabel = "Day Book Part 2 k – Bank cash deposit",
            sectionRef = "7.4.2e / 7.6",
            descriptionEn = "Posts to Day Book Payment and maps to the selected Bank's Cash Deposit (Credit d)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் தேர்ந்தெடுத்த வங்கியில் ரொக்கம் செலுத்தியது (வரவு d)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.BANK_CREDIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2L_FURNITURE_PURCHASED to PostingRule(
            ruleId = "DB_2L_FURNITURE_PURCH",
            sourceCategoryLabel = "Day Book Part 2 l – Furniture purchased",
            sectionRef = "7.4.2l",
            descriptionEn = "Posts to Day Book Payment and adds to Balance Sheet Furnitures (+)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் தளவாடங்கள் (+)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.BS_FURNITURES, ScheduleColumn.DIRECT_PAYMENT, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2M_SHARE_INVESTMENT_PAID to PostingRule(
            ruleId = "DB_2M_SHARE_INV_PAID",
            sourceCategoryLabel = "Day Book Part 2 m – Share invested in institutions",
            sectionRef = "7.4.2m",
            descriptionEn = "Posts to Day Book Payment and adds to Balance Sheet Share Invested in Institutions (+)",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் நிறுவனங்களில் பங்கு முதலீடு (+)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.BS_SHARE_INVESTMENTS, ScheduleColumn.DIRECT_PAYMENT, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        DayBookCategory.P2_OTHER to PostingRule(
            ruleId = "DB_2_OTHER",
            sourceCategoryLabel = "Day Book Part 2 – Others (explicit mapping)",
            sectionRef = "7.4.2",
            descriptionEn = "Posts to Day Book Payment and user-selected target schedule/column",
            descriptionTa = "நாள் புத்தகம் செலவு மற்றும் பயனர் தேர்ந்தெடுத்த அட்டவணை/நெடுவரிசை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(null, null, +1, HeadResolution.ENTRY_HEAD, explicitOverride = true),
            ),
        ),
    )

    val bankRules: Map<BankCategory, PostingRule> = mapOf(
        BankCategory.D_CASH_WITHDRAWN to PostingRule(
            ruleId = "BANK_D_CASH_WITHDRAWN",
            sourceCategoryLabel = "Bank Debit a – Cash withdrawn",
            sectionRef = "7.6 / 7.4.1e",
            descriptionEn = "Adds to Bank Debit Total and auto-generates Day Book Part 1 receipt (1e)",
            descriptionTa = "வங்கி பற்று மற்றும் நாள் புத்தகம் பகுதி 1 (1e) தானியங்கி வரவு",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_DEBIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        BankCategory.D_BANK_COMMISSION to PostingRule(
            ruleId = "BANK_D_COMMISSION",
            sourceCategoryLabel = "Bank Debit b – Bank commission",
            sectionRef = "7.6",
            descriptionEn = "Adds to Bank Debit Total and posts to Sch 2 Bank commission (A)",
            descriptionTa = "வங்கி பற்று மற்றும் அட்டவணை 2 வங்கி கமிஷன் (A)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_DEBIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_2, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.SYSTEM_BANK_COMMISSION),
            ),
        ),
        BankCategory.D_OTHER to PostingRule(
            ruleId = "BANK_D_OTHER",
            sourceCategoryLabel = "Bank Debit c – Others (explicit mapping)",
            sectionRef = "7.6",
            descriptionEn = "Adds to Bank Debit Total and posts to user-mapped target schedule/column",
            descriptionTa = "வங்கி பற்று மற்றும் பயனர் தேர்ந்தெடுத்த அட்டவணை/நெடுவரிசை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_DEBIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(null, null, +1, HeadResolution.ENTRY_HEAD, explicitOverride = true),
            ),
        ),
        BankCategory.C_UNION_BILL_PAYMENT to PostingRule(
            ruleId = "BANK_C_UNION_RECEIPT",
            sourceCategoryLabel = "Bank Credit a – Union bill payment received",
            sectionRef = "7.6 / 7.5",
            descriptionEn = "Adds to Bank Credit Total and Union cross-check; Sch 5 Union Received (C) comes from Union calculation",
            descriptionTa = "வங்கி வரவு மற்றும் ஒன்றிய பில் ஒப்பீடு (அட்டவணை 5 ஒன்றிய கணக்கீட்டிலிருந்து வரும்)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_CREDIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.BANK_UNION_CROSS_CHECK, null, +1, HeadResolution.SYSTEM_UNION_MILK_SALES),
            ),
        ),
        BankCategory.C_MISC_INCOME to PostingRule(
            ruleId = "BANK_C_MISC_INCOME",
            sourceCategoryLabel = "Bank Credit b – Misc income (e.g. interest)",
            sectionRef = "7.6",
            descriptionEn = "Adds to Bank Credit Total and posts to Sch 3 Misc Income (A)",
            descriptionTa = "வங்கி வரவு மற்றும் அட்டவணை 3 பல்வகை வருமானம் (A)",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_CREDIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.SCH_3, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        BankCategory.C_PAYMENT_RETURNED_ERROR to PostingRule(
            ruleId = "BANK_C_RETURNED_REVERSAL",
            sourceCategoryLabel = "Bank Credit c – Payment returned due to error",
            sectionRef = "7.6",
            descriptionEn = "Adds to Bank Credit Total and reverses original payment head/column with negative sign (-)",
            descriptionTa = "வங்கி வரவு மற்றும் அசல் செலவு தலைப்பு/நெடுவரிசையில் எதிர்மறை (-) திருப்புப் பதிவு",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_CREDIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(null, null, -1, HeadResolution.ENTRY_HEAD, explicitOverride = true),
            ),
        ),
        BankCategory.C_CASH_DEPOSIT to PostingRule(
            ruleId = "BANK_C_CASH_DEPOSIT",
            sourceCategoryLabel = "Bank Credit d – Cash deposit",
            sectionRef = "7.6 / 7.4.2e",
            descriptionEn = "Adds to Bank Credit Total and auto-generates Day Book Part 2 payment (2e)",
            descriptionTa = "வங்கி வரவு மற்றும் நாள் புத்தகம் பகுதி 2 (2e) தானியங்கி செலவு",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_CREDIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
            ),
        ),
        BankCategory.C_OTHER to PostingRule(
            ruleId = "BANK_C_OTHER",
            sourceCategoryLabel = "Bank Credit e – Others (explicit mapping)",
            sectionRef = "7.6",
            descriptionEn = "Adds to Bank Credit Total and posts to user-mapped target schedule/column",
            descriptionTa = "வங்கி வரவு மற்றும் பயனர் தேர்ந்தெடுத்த அட்டவணை/நெடுவரிசை",
            legs = listOf(
                PostingLegSpec(PostingTargetArea.BANK_CREDIT_TOTAL, null, +1, HeadResolution.ENTRY_HEAD),
                PostingLegSpec(null, null, +1, HeadResolution.ENTRY_HEAD, explicitOverride = true),
            ),
        ),
    )

    private fun unionPurchaseLegs(
        headRes: HeadResolution = HeadResolution.ENTRY_HEAD,
    ): List<PostingLegSpec> = listOf(
        PostingLegSpec(PostingTargetArea.RC_CHARGES_PURCHASES, null, +1, HeadResolution.ENTRY_HEAD, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.TRADING_PURCHASES, null, +1, HeadResolution.ENTRY_HEAD, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.RC_RECEIPTS_SALES, null, +1, HeadResolution.ENTRY_HEAD, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.TRADING_SALES, null, +1, HeadResolution.ENTRY_HEAD, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID, +1, headRes, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4B_RECEIVED, +1, headRes, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4C_PAID, +1, headRes, unionSectionFilter = UnionSectionFilter.ALL_NET_SETTLED),
    )

    private fun unionDuesLegs(
        headRes: HeadResolution = HeadResolution.ENTRY_HEAD,
    ): List<PostingLegSpec> = listOf(
        PostingLegSpec(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID, +1, headRes, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4B_RECEIVED, +1, headRes, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4C_PAID, +1, headRes, unionSectionFilter = UnionSectionFilter.ALL_NET_SETTLED),
    )

    private fun unionSplitLegs(
        memberHeadRes: HeadResolution,
        societyHeadRes: HeadResolution,
        memberSlice: AmountSlice,
        societySlice: AmountSlice,
    ): List<PostingLegSpec> = listOf(
        PostingLegSpec(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID, +1, memberHeadRes, memberSlice, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4B_RECEIVED, +1, memberHeadRes, memberSlice, unionSectionFilter = UnionSectionFilter.CURRENT_YEAR_ONLY),
        PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4C_PAID, +1, memberHeadRes, memberSlice, unionSectionFilter = UnionSectionFilter.ALL_NET_SETTLED),
        PostingLegSpec(PostingTargetArea.SCH_2, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, societyHeadRes, societySlice, unionSectionFilter = UnionSectionFilter.ALL_NET_SETTLED),
    )

    val unionRules: Map<UnionLineCategory, PostingRule> = mapOf(
        UnionLineCategory.DED_PURCHASE_CATTLE_FEED to PostingRule(
            "UNION_DED_PURCH_CF", "Union Deduction 1a – Cattle feed", "7.5.1a",
            "Posts Current Year to Purchases, Sales, Sch 5 Paid (B), Sch 4 Received (B); Net settled to Sch 4 Paid (C)", "ஒன்றிய கால்நடைத் தீவனம் → அட்டவணை 4 & 5",
            unionPurchaseLegs(),
        ),
        UnionLineCategory.DED_PURCHASE_BY_PRODUCTS to PostingRule(
            "UNION_DED_PURCH_BP", "Union Deduction 1a – By-products", "7.5.1a",
            "Posts Current Year to Purchases, Sales, Sch 5 Paid (B), Sch 4 Received (B); Net settled to Sch 4 Paid (C)", "ஒன்றிய உப பொருட்கள் → அட்டவணை 4 & 5",
            unionPurchaseLegs(),
        ),
        UnionLineCategory.DED_PURCHASE_MINERAL_MIXTURE to PostingRule(
            "UNION_DED_PURCH_MM", "Union Deduction 1a – Mineral mixture", "7.5.1a",
            "Posts Current Year to Purchases, Sales, Sch 5 Paid (B), Sch 4 Received (B); Net settled to Sch 4 Paid (C)", "ஒன்றிய தாது உப்புக் கலவை → அட்டவணை 4 & 5",
            unionPurchaseLegs(),
        ),
        UnionLineCategory.DED_PURCHASE_SEMEN to PostingRule(
            "UNION_DED_PURCH_SEM", "Union Deduction 1a – Frozen semen straw", "7.5.1a",
            "Posts Current Year to Purchases, Sales, Sch 5 Paid (B), Sch 4 Received (B); Net settled to Sch 4 Paid (C)", "ஒன்றிய உறைவிந்து குச்சி → அட்டவணை 4 & 5",
            unionPurchaseLegs(),
        ),
        UnionLineCategory.DED_PURCHASE_OTHER to PostingRule(
            "UNION_DED_PURCH_OTHER", "Union Deduction 1a – Other purchase", "7.5.1a",
            "Posts Current Year to Purchases, Sales, Sch 5 Paid (B), Sch 4 Received (B); Net settled to Sch 4 Paid (C)", "ஒன்றிய பிற கொள்முதல் → அட்டவணை 4 & 5",
            unionPurchaseLegs(HeadResolution.CUSTOM_TARGET_HEAD),
        ),
        UnionLineCategory.DED_TRADE_FLAG_DAY to PostingRule(
            "UNION_DED_TRADE_FLAG", "Union Deduction 1b – Flag day", "7.5.1b",
            "Posts to Sch 1 Trade expenses (A)", "கொடி நாள் → அட்டவணை 1 (A)",
            listOf(PostingLegSpec(PostingTargetArea.SCH_1, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.ENTRY_HEAD)),
        ),
        UnionLineCategory.DED_TRADE_LN2 to PostingRule(
            "UNION_DED_TRADE_LN2", "Union Deduction 1b – LN2", "7.5.1b",
            "Posts to Sch 1 Trade expenses (A)", "LN2 → அட்டவணை 1 (A)",
            listOf(PostingLegSpec(PostingTargetArea.SCH_1, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.ENTRY_HEAD)),
        ),
        UnionLineCategory.DED_TRADE_MPCS_INCENTIVE to PostingRule(
            "UNION_DED_TRADE_INC", "Union Deduction 1b – MPCS incentive", "7.5.1b",
            "Posts to Sch 1 Trade expenses (A)", "சங்க ஊக்கத்தொகை → அட்டவணை 1 (A)",
            listOf(PostingLegSpec(PostingTargetArea.SCH_1, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.ENTRY_HEAD)),
        ),
        UnionLineCategory.DED_TRADE_OTHER to PostingRule(
            "UNION_DED_TRADE_OTHER", "Union Deduction 1b – Other trade expense", "7.5.1b",
            "Posts to Sch 1 Trade expenses (A)", "பிற வியாபாரச் செலவு → அட்டவணை 1 (A)",
            listOf(PostingLegSpec(PostingTargetArea.SCH_1, ScheduleColumn.COL_A_PAID_OR_RECEIVED, +1, HeadResolution.ENTRY_HEAD)),
        ),
        UnionLineCategory.DED_DUES_TDS_Q to PostingRule(
            "UNION_DED_DUES_TDS", "Union Deduction 1c – TDS Q", "7.5.1c",
            "Posts Current Year to Sch 5 (B) & Sch 4 (B); Net settled to Sch 4 (C)", "TDS Q → அட்டவணை 4 & 5",
            unionDuesLegs(),
        ),
        UnionLineCategory.DED_DUES_NLM_INSURANCE to PostingRule(
            "UNION_DED_DUES_NLM", "Union Deduction 1c – NLM insurance", "7.5.1c",
            "Posts Current Year to Sch 5 (B) & Sch 4 (B); Net settled to Sch 4 (C)", "NLM காப்பீடு → அட்டவணை 4 & 5",
            unionDuesLegs(),
        ),
        UnionLineCategory.DED_DUES_KALAIGNAR_FUND to PostingRule(
            "UNION_DED_DUES_KALAIGNAR", "Union Deduction 1c – Kalaignar fund", "7.5.1c",
            "Posts Current Year to Sch 5 (B) & Sch 4 (B); Net settled to Sch 4 (C)", "கலைஞர் நிதி → அட்டவணை 4 & 5",
            unionDuesLegs(),
        ),
        UnionLineCategory.DED_DUES_OTHER to PostingRule(
            "UNION_DED_DUES_OTHER", "Union Deduction 1c – Other dues", "7.5.1c",
            "Posts Current Year to Sch 5 (B) & Sch 4 (B); Net settled to Sch 4 (C)", "பிற பிடித்தங்கள் → அட்டவணை 4 & 5",
            unionDuesLegs(HeadResolution.CUSTOM_TARGET_HEAD),
        ),
        UnionLineCategory.DED_SPLIT_ANNA_FUND to PostingRule(
            "UNION_DED_SPLIT_ANNA", "Union Deduction 1d – Anna Fund (10/11 member, 1/11 society)", "7.5.1d",
            "Splits 10/11 member share to Sch 4 & Sch 5 and 1/11 society share to Sch 2 (A)",
            "அண்ணா நிதி → 10/11 அட்டவணை 4 & 5, மீதி 1/11 அட்டவணை 2 (A)",
            unionSplitLegs(
                HeadResolution.SYSTEM_ANNA_FUND_MEMBER,
                HeadResolution.SYSTEM_ANNA_FUND_SOCIETY,
                AmountSlice.Rational(10, 11, complement = false),
                AmountSlice.Rational(10, 11, complement = true),
            ),
        ),
        UnionLineCategory.DED_SPLIT_EX_GRATIA to PostingRule(
            "UNION_DED_SPLIT_EXGRATIA", "Union Deduction 1d – Ex gratia (1/2 member, 1/2 society)", "7.5.1d",
            "Splits 1/2 member share to Sch 4 & Sch 5 and 1/2 society share to Sch 2 (A)",
            "கருணைத் தொகை → 1/2 அட்டவணை 4 & 5, மீதி 1/2 அட்டவணை 2 (A)",
            unionSplitLegs(
                HeadResolution.SYSTEM_EX_GRATIA_MEMBER,
                HeadResolution.SYSTEM_EX_GRATIA_SOCIETY,
                AmountSlice.Rational(1, 2, complement = false),
                AmountSlice.Rational(1, 2, complement = true),
            ),
        ),
        UnionLineCategory.DED_SPLIT_OTHER to PostingRule(
            "UNION_DED_SPLIT_OTHER", "Union Deduction 1d – Others (x/y member, remainder society)", "7.5.1d",
            "Splits x/y member share to Sch 4 & Sch 5 and remainder to Sch 2 society share (A)",
            "பிற பகிர்வு → x/y அட்டவணை 4 & 5, மீதி அட்டவணை 2 (A)",
            unionSplitLegs(
                HeadResolution.CUSTOM_MEMBER_HEAD,
                HeadResolution.CUSTOM_SOCIETY_HEAD,
                AmountSlice.CustomSplit(isMember = true),
                AmountSlice.CustomSplit(isMember = false),
            ),
        ),
        UnionLineCategory.ADD_BMC_HONORARIUM to PostingRule(
            "UNION_ADD_BMC", "Union Addition 2a – BMC honorarium", "7.5.2a",
            "Posts to Sch 4 BMC honorarium Received (B) as payable", "BMC மதிப்பூதியம் → அட்டவணை 4 வரவு (B)",
            listOf(PostingLegSpec(PostingTargetArea.SCH_4, ScheduleColumn.COL_4B_RECEIVED, +1, HeadResolution.SYSTEM_BMC_HONORARIUM)),
        ),
        UnionLineCategory.ADD_OTHER to PostingRule(
            "UNION_ADD_OTHER", "Union Addition 2b – Others (explicit mapping)", "7.5.2b",
            "Posts to user-mapped target head, schedule, and column", "பிற கூட்டல்கள் → பயனர் தேர்ந்தெடுத்த அட்டவணை/நெடுவரிசை",
            listOf(PostingLegSpec(null, null, +1, HeadResolution.CUSTOM_TARGET_HEAD, explicitOverride = true)),
        ),
    )

    val fdPlacedRule = PostingRule(
        ruleId = "SCH8_FD_PLACED",
        sourceCategoryLabel = "Schedule 8 – Fixed Deposit placed",
        sectionRef = "7.4.2h / 8",
        descriptionEn = "Posts to Sch 8 Placed and auto-generates Day Book Part 2 payment (2h)",
        descriptionTa = "நிரந்தர வைப்பு செலுத்தியது → அட்டவணை 8 மற்றும் நாள் புத்தகம் பகுதி 2 (2h)",
        legs = listOf(
            PostingLegSpec(PostingTargetArea.SCH_8, ScheduleColumn.COL_8_PLACED, +1, HeadResolution.ENTRY_HEAD),
            PostingLegSpec(PostingTargetArea.DAYBOOK_PAYMENT, null, +1, HeadResolution.ENTRY_HEAD),
        ),
    )

    val fdMaturedRule = PostingRule(
        ruleId = "SCH8_FD_MATURED",
        sourceCategoryLabel = "Schedule 8 – Fixed Deposit matured",
        sectionRef = "7.4.1f / 8",
        descriptionEn = "Posts to Sch 8 Matured and auto-generates Day Book Part 1 receipt (1f)",
        descriptionTa = "நிரந்தர வைப்பு முதிர்வு → அட்டவணை 8 மற்றும் நாள் புத்தகம் பகுதி 1 (1f)",
        legs = listOf(
            PostingLegSpec(PostingTargetArea.SCH_8, ScheduleColumn.COL_8_MATURED, +1, HeadResolution.ENTRY_HEAD),
            PostingLegSpec(PostingTargetArea.DAYBOOK_RECEIPT, null, +1, HeadResolution.ENTRY_HEAD),
        ),
    )

    fun allRules(): List<PostingRule> = buildList {
        add(milkPurchaseRule)
        addAll(milkSaleRules.values)
        addAll(extraMilkSaleCounterRules.values)
        addAll(dayBookRules.values)
        addAll(bankRules.values)
        addAll(unionRules.values)
        add(fdPlacedRule)
        add(fdMaturedRule)
    }

    fun resolveDefaultBankHeadId(input: AuditInput): String =
        input.heads.firstOrNull { it.systemKey == SystemHeadKeys.BANK_PRIMARY }?.id
            ?: input.heads.firstOrNull { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == HeadKind.BANK_ACCOUNT }?.id
            ?: "__primary_bank__"

    fun expand(input: AuditInput): List<PostingLine> {
        val headsById = input.heads.associateBy { it.id }
        val systemHeadsByKey = input.heads.filter { it.systemKey != null }.associateBy { it.systemKey!! }
        val defaultBankHeadId = resolveDefaultBankHeadId(input)
        val lines = mutableListOf<PostingLine>()
        var seq = 0
        fun nextId(ruleId: String): String = "$ruleId-${++seq}"

        fun resolveHeadId(res: HeadResolution, entryHeadId: String, customTargetHeadId: String? = null, customMemberId: String? = null, customSocietyId: String? = null): String? =
            when (res) {
                HeadResolution.ENTRY_HEAD -> entryHeadId
                HeadResolution.MILK_PURCHASE_CREDITOR -> customTargetHeadId
                HeadResolution.CUSTOM_TARGET_HEAD -> customTargetHeadId ?: entryHeadId
                HeadResolution.CUSTOM_MEMBER_HEAD -> customMemberId
                HeadResolution.CUSTOM_SOCIETY_HEAD -> customSocietyId
                HeadResolution.SYSTEM_UNION_MILK_SALES -> systemHeadsByKey[SystemHeadKeys.SCH5_UNION_MILK_SALES]?.id
                HeadResolution.SYSTEM_FREE_MILK_EMPLOYEES -> systemHeadsByKey[SystemHeadKeys.SCH2_FREE_MILK_EMPLOYEES]?.id
                HeadResolution.SYSTEM_ANNA_FUND_MEMBER -> systemHeadsByKey[SystemHeadKeys.SCH5_ANNA_FUND_MEMBER]?.id
                HeadResolution.SYSTEM_ANNA_FUND_SOCIETY -> systemHeadsByKey[SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY]?.id
                HeadResolution.SYSTEM_EX_GRATIA_MEMBER -> systemHeadsByKey[SystemHeadKeys.SCH5_EX_GRATIA_MEMBER]?.id
                HeadResolution.SYSTEM_EX_GRATIA_SOCIETY -> systemHeadsByKey[SystemHeadKeys.SCH2_EX_GRATIA_SOCIETY]?.id
                HeadResolution.SYSTEM_BMC_HONORARIUM -> systemHeadsByKey[SystemHeadKeys.SCH4_BMC_HONORARIUM]?.id
                HeadResolution.SYSTEM_BANK_COMMISSION -> systemHeadsByKey[SystemHeadKeys.SCH2_BANK_COMMISSION]?.id
            }

        fun resolveExplicitSign(
            ruleSign: Int,
            isBankDebitOther: Boolean,
            isBankCreditOther: Boolean,
            isBankReversal: Boolean,
            targetArea: PostingTargetArea,
            targetCol: ScheduleColumn?,
        ): Int {
            val isInflow = (targetArea to targetCol) in receiptInflowTargets
            return when {
                isBankReversal -> ruleSign // -1 reduces Charge head (or Share Capital Returned)
                isBankDebitOther -> if (isInflow) -1 else +1
                isBankCreditOther -> if (isInflow) +1 else -1
                else -> ruleSign
            }
        }

        fun computeSliceAmount(slice: AmountSlice, total: Money, splitNum: Int?, splitDen: Int?): Money? = when (slice) {
            AmountSlice.Full -> total
            is AmountSlice.Rational -> {
                val primary = total.timesFraction(slice.numerator, slice.denominator)
                if (slice.complement) total - primary else primary
            }
            is AmountSlice.CustomSplit -> {
                val num = splitNum ?: 0
                val den = splitDen ?: 1
                if (den <= 0 || num !in 0..den) null
                else {
                    val member = total.timesFraction(num, den)
                    if (slice.isMember) member else total - member
                }
            }
        }

        fun emitLegs(
            rule: PostingRule,
            sourceId: String,
            screen: SourceScreen,
            entryHeadId: String,
            amount: Money,
            sectionSign: Int = +1,
            unionSection: UnionSection? = null,
            splitNum: Int? = null,
            splitDen: Int? = null,
            customTargetSched: ScheduleId? = null,
            customTargetCol: ScheduleColumn? = null,
            customTargetHeadId: String? = null,
            customMemberHeadId: String? = null,
            customSocietyHeadId: String? = null,
            isBankDebitOther: Boolean = false,
            isBankCreditOther: Boolean = false,
            isBankReversal: Boolean = false,
            bankHeadId: String? = null,
        ) {
            if (amount.isZero || sectionSign == 0) return
            val srcHead = headsById[entryHeadId]
            val descEn = "${rule.sourceCategoryLabel}: ${srcHead?.nameEn ?: entryHeadId}"
            val descTa = "${rule.sourceCategoryLabel}: ${srcHead?.nameTa ?: entryHeadId}"

            for (leg in rule.legs) {
                if (leg.unionSectionFilter == UnionSectionFilter.CURRENT_YEAR_ONLY &&
                    unionSection != null &&
                    unionSection != UnionSection.CURRENT_YEAR
                ) {
                    continue
                }
                val (area, col) = if (leg.explicitOverride) {
                    val mappedArea = if (customTargetSched != null && customTargetCol != null) {
                        scheduleColumnAreaMap[customTargetSched to customTargetCol]
                    } else null
                    if (mappedArea == null) continue
                    mappedArea to customTargetCol
                } else {
                    (leg.targetArea ?: continue) to leg.targetColumn
                }

                val sliceAmount = computeSliceAmount(leg.slice, amount, splitNum, splitDen) ?: continue
                if (sliceAmount.isZero) continue

                val resolvedHeadId = resolveHeadId(
                    res = leg.headResolution,
                    entryHeadId = entryHeadId,
                    customTargetHeadId = customTargetHeadId,
                    customMemberId = customMemberHeadId,
                    customSocietyId = customSocietyHeadId,
                )

                val legSign = if (leg.explicitOverride) {
                    resolveExplicitSign(leg.sign, isBankDebitOther, isBankCreditOther, isBankReversal, area, col) * sectionSign
                } else {
                    leg.sign * sectionSign
                }

                lines.add(
                    PostingLine(
                        id = nextId(rule.ruleId),
                        ruleId = rule.ruleId,
                        sourceEntryId = sourceId,
                        sourceScreen = screen,
                        sourceDescriptionEn = descEn,
                        sourceDescriptionTa = descTa,
                        targetArea = area,
                        targetColumn = col,
                        headId = resolvedHeadId,
                        amount = sliceAmount,
                        sign = legSign,
                        bankHeadId = if (area == PostingTargetArea.BANK_DEBIT_TOTAL || area == PostingTargetArea.BANK_CREDIT_TOTAL) {
                            bankHeadId ?: defaultBankHeadId
                        } else null,
                    ),
                )
            }
        }

        // 1. Milk purchases
        input.milkPurchases.forEach { mp: MilkPurchase ->
            emitLegs(
                rule = milkPurchaseRule,
                sourceId = mp.id,
                screen = SourceScreen.MILK,
                entryHeadId = mp.headId,
                amount = mp.amount,
                customTargetHeadId = mp.targetCreditorHeadId,
            )
        }

        // 2. Milk sales
        input.milkSales.forEach { ms: MilkSale ->
            val rule = if (ms.saleType == MilkSaleType.OTHER) {
                val target = ms.customCounterTarget ?: input.year.assumptions.defaultExtraMilkSaleCounterTarget
                extraMilkSaleCounterRules.getValue(target)
            } else {
                milkSaleRules.getValue(ms.saleType)
            }
            emitLegs(
                rule = rule,
                sourceId = ms.id,
                screen = SourceScreen.MILK,
                entryHeadId = ms.headId,
                amount = ms.amount,
                customTargetHeadId = ms.customCounterHeadId,
                bankHeadId = ms.bankHeadId,
            )
        }

        // 3. Day Book manual entries
        input.dayBookEntries.forEach { db: DayBookEntry ->
            val rule = dayBookRules.getValue(db.category)
            val dbBankHeadId = if (db.category == DayBookCategory.R1E_BANK_WITHDRAWN || db.category == DayBookCategory.P2K_BANK_CASH_DEPOSIT) {
                db.headId.ifBlank { defaultBankHeadId }
            } else null
            emitLegs(
                rule = rule,
                sourceId = db.id,
                screen = SourceScreen.DAYBOOK,
                entryHeadId = db.headId,
                amount = db.amount,
                customTargetSched = db.customTargetSchedule,
                customTargetCol = db.customTargetColumn,
                bankHeadId = dbBankHeadId,
            )
        }

        // 4. Bank entries
        input.bankEntries.forEach { bk: BankEntry ->
            val rule = bankRules.getValue(bk.category)
            emitLegs(
                rule = rule,
                sourceId = bk.id,
                screen = SourceScreen.BANK,
                entryHeadId = bk.headId,
                amount = bk.amount,
                customTargetSched = bk.customTargetSchedule,
                customTargetCol = bk.customTargetColumn,
                isBankDebitOther = bk.category == BankCategory.D_OTHER,
                isBankCreditOther = bk.category == BankCategory.C_OTHER,
                isBankReversal = bk.category == BankCategory.C_PAYMENT_RETURNED_ERROR,
                bankHeadId = bk.bankHeadId,
            )
        }

        // 5. Union deductions & additions (D2 invariant: NET_SETTLED_MINUS_PENDING)
        input.unionLines.forEach { ul: UnionLine ->
            val sectionSign = when (ul.section) {
                UnionSection.LAST_YEAR, UnionSection.CURRENT_YEAR -> +1
                UnionSection.PENDING -> -1
            }
            val rule = unionRules.getValue(ul.category)
            emitLegs(
                rule = rule,
                sourceId = ul.id,
                screen = SourceScreen.UNION,
                entryHeadId = ul.headId,
                amount = ul.amount,
                sectionSign = sectionSign,
                unionSection = ul.section,
                splitNum = ul.splitNumerator,
                splitDen = ul.splitDenominator,
                customTargetSched = ul.customTargetSchedule,
                customTargetCol = ul.customTargetColumn,
                customTargetHeadId = ul.customTargetHeadId,
                customMemberHeadId = ul.memberHeadId,
                customSocietyHeadId = ul.societyHeadId,
            )
        }

        // 6. Schedule 8 Fixed Deposits (placed & matured auto-mirror Day Book 2h & 1f)
        input.fixedDeposits.forEach { fd: FixedDeposit ->
            if (fd.placed.isPositive) {
                emitLegs(
                    rule = fdPlacedRule,
                    sourceId = fd.id,
                    screen = SourceScreen.SCHEDULES,
                    entryHeadId = fd.headId,
                    amount = fd.placed,
                )
            }
            if (fd.matured.isPositive) {
                emitLegs(
                    rule = fdMaturedRule,
                    sourceId = fd.id,
                    screen = SourceScreen.SCHEDULES,
                    entryHeadId = fd.headId,
                    amount = fd.matured,
                )
            }
        }

        // 5b. Auto-post negligible Union rounding difference (<= Rs 5) into Schedule 1 Trade Expenses
        val unionHeadId = systemHeadsByKey[SystemHeadKeys.SCH5_UNION_MILK_SALES]?.id
        val postedSch5UnionSales = if (unionHeadId == null) {
            Money.ZERO
        } else {
            lines
                .filter { it.targetArea == PostingTargetArea.SCH_5 && it.targetColumn == ScheduleColumn.COL_5B_PAID && it.headId == unionHeadId }
                .fold(Money.ZERO) { acc, l -> acc + l.signedAmount }
        }
        val unionRecon = computeUnionReconciliation(input, postedSch5UnionSales)
        val unionDiff = unionRecon.receiptDifference
        if (!unionDiff.isZero && unionDiff.abs() <= UNION_NEGLIGIBLE_DIFF_LIMIT) {
            val unionDiffHeadId = (
                systemHeadsByKey[SystemHeadKeys.SCH1_UNION_PAYMENT_DIFF]
                    ?: systemHeadsByKey[SystemHeadKeys.SCH1_OTHER_EXPENSES]
                )?.id ?: input.heads.firstOrNull { it.schedule == ScheduleId.SCH_1_TRADING_EXPENSES }?.id
            if (unionDiffHeadId != null) {
                lines.add(
                    PostingLine(
                        id = nextId("UNION_PAYMENT_DIFF"),
                        ruleId = "UNION_PAYMENT_DIFF",
                        sourceEntryId = "union_diff",
                        sourceScreen = SourceScreen.UNION,
                        sourceDescriptionEn = "Union payment difference",
                        sourceDescriptionTa = "ஒன்றிய பில் வேறுபாடு",
                        targetArea = PostingTargetArea.SCH_1,
                        targetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                        headId = unionDiffHeadId,
                        amount = unionDiff.abs(),
                        sign = if (unionDiff.paise > 0) +1 else -1,
                    ),
                )
            }
        }

        return lines
    }

    val UNION_NEGLIGIBLE_DIFF_LIMIT: Money = Money.ofRupees(5)

    fun computeUnionReconciliation(
        input: AuditInput,
        unionSalesTotal: Money,
    ): UnionReconciliationResult {
        val unionHeadId = input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES }?.id
        val unionOb = if (unionHeadId == null) {
            Money.ZERO
        } else {
            input.openingBalances
                .filter { it.kind == com.mpcs.audit.core.model.domain.OpeningKind.SCH5_DEBTOR_OB && it.headId == unionHeadId }
                .fold(Money.ZERO) { acc, item -> acc + item.amount }
        }

        fun sumUnionLines(section: UnionSection, dir: UnionDirection): Money =
            input.unionLines
                .filter { it.section == section && it.direction == dir }
                .fold(Money.ZERO) { acc, ul -> acc + ul.amount }

        val dLy = sumUnionLines(UnionSection.LAST_YEAR, UnionDirection.DEDUCTION)
        val aLy = sumUnionLines(UnionSection.LAST_YEAR, UnionDirection.ADDITION)
        val dCy = sumUnionLines(UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION)
        val aCy = sumUnionLines(UnionSection.CURRENT_YEAR, UnionDirection.ADDITION)
        val dPd = sumUnionLines(UnionSection.PENDING, UnionDirection.DEDUCTION)
        val aPd = sumUnionLines(UnionSection.PENDING, UnionDirection.ADDITION)

        val netLastYearA = unionOb - dLy + aLy
        val netCurrentYearB = unionSalesTotal - dCy + aCy
        val netPendingC = input.unionPendingDue - dPd + aPd
        val calculatedUnionReceipt = netLastYearA + netCurrentYearB - netPendingC

        val bankEnteredUnionReceipt = input.bankEntries
            .filter { it.category == BankCategory.C_UNION_BILL_PAYMENT }
            .fold(Money.ZERO) { acc, bk -> acc + bk.amount }

        val netSettledDed = dLy + dCy - dPd
        val netSettledAdd = aLy + aCy - aPd
        val grossUnionDueCleared = calculatedUnionReceipt + netSettledDed - netSettledAdd
        return UnionReconciliationResult(
            lastYearOb = unionOb,
            lastYearDeductions = dLy,
            lastYearAdditions = aLy,
            netLastYearReceivableA = netLastYearA,
            currentYearUnionSales = unionSalesTotal,
            currentYearDeductions = dCy,
            currentYearAdditions = aCy,
            netCurrentYearReceivableB = netCurrentYearB,
            pendingDueGross = input.unionPendingDue,
            pendingDeductions = dPd,
            pendingAdditions = aPd,
            netPendingDueC = netPendingC,
            calculatedUnionReceipt = calculatedUnionReceipt,
            bankEnteredUnionReceipt = bankEnteredUnionReceipt,
            receiptDifference = calculatedUnionReceipt - bankEnteredUnionReceipt,
            netSettledDeductions = netSettledDed,
            netSettledAdditions = netSettledAdd,
            grossUnionDueCleared = grossUnionDueCleared,
        )
    }

    /**
     * Resolves Schedule 4 Sundry Creditors amounts grouped by resolved head ID for a given
     * [UnionSection] across all deduction categories linked to Sch 4 & Sch 5 (Purchases, Member
     * Dues, and Member Splits). Shares the exact slice & head resolution logic used in [expand].
     */
    fun resolveUnionSectionSch4AmountsByHead(
        input: AuditInput,
        section: UnionSection,
    ): Map<String, Money> {
        val systemHeadsByKey = input.heads.filter { it.systemKey != null }.associateBy { it.systemKey!! }
        val result = linkedMapOf<String, Money>()
        input.unionLines.asSequence()
            .filter { it.section == section && it.direction == com.mpcs.audit.core.model.domain.UnionDirection.DEDUCTION && !it.amount.isZero }
            .forEach { ul ->
                val rule = unionRules[ul.category] ?: return@forEach
                val sch4Leg = rule.legs.firstOrNull {
                    it.targetArea == PostingTargetArea.SCH_4 && it.targetColumn == ScheduleColumn.COL_4C_PAID
                } ?: return@forEach
                val sliceAmt = when (val slice = sch4Leg.slice) {
                    AmountSlice.Full -> ul.amount
                    is AmountSlice.Rational -> {
                        val primary = ul.amount.timesFraction(slice.numerator, slice.denominator)
                        if (slice.complement) ul.amount - primary else primary
                    }
                    is AmountSlice.CustomSplit -> {
                        val num = ul.splitNumerator ?: 0
                        val den = ul.splitDenominator ?: 1
                        if (den <= 0 || num !in 0..den) return@forEach
                        val member = ul.amount.timesFraction(num, den)
                        if (slice.isMember) member else ul.amount - member
                    }
                }
                if (sliceAmt.isZero) return@forEach
                val headId = when (sch4Leg.headResolution) {
                    HeadResolution.ENTRY_HEAD -> ul.headId
                    HeadResolution.CUSTOM_TARGET_HEAD -> ul.customTargetHeadId ?: ul.headId
                    HeadResolution.CUSTOM_MEMBER_HEAD -> ul.memberHeadId
                    HeadResolution.SYSTEM_ANNA_FUND_MEMBER -> systemHeadsByKey[SystemHeadKeys.SCH5_ANNA_FUND_MEMBER]?.id
                    HeadResolution.SYSTEM_EX_GRATIA_MEMBER -> systemHeadsByKey[SystemHeadKeys.SCH5_EX_GRATIA_MEMBER]?.id
                    else -> null
                } ?: return@forEach
                result[headId] = (result[headId] ?: Money.ZERO) + sliceAmt
            }
        return result
    }

    /**
     * Generates `posting_rules.md` directly from [allRules] so docs never drift from engine logic.
     */
    fun generatePostingRulesMarkdown(): String {
        val sb = StringBuilder()
        sb.appendLine("# Posting Rules Reference (Auto-Generated from `PostingRuleTable`)")
        sb.appendLine()
        sb.appendLine("All posting rules in Section 7 are declared as structured data in `PostingRuleTable.kt`.")
        sb.appendLine()
        sb.appendLine("Union Calculation Section Policy (`D2`): `NET_SETTLED_MINUS_PENDING` is fixed (`LAST_YEAR (+1)`, `CURRENT_YEAR (+1)`, `PENDING (-1)`) so R&C always balances.")
        sb.appendLine()
        sb.appendLine("| Rule ID | Section | Source Category | Target Area | Column | Sign | Head Resolution | Slice |")
        sb.appendLine("|---|---|---|---|---|---|---|---|")
        for (rule in allRules()) {
            for (leg in rule.legs) {
                val area = if (leg.explicitOverride) "EXPLICIT_MAPPING" else leg.targetArea?.name.orEmpty()
                val col = if (leg.explicitOverride) "EXPLICIT_COLUMN" else (leg.targetColumn?.name ?: "-")
                val signStr = if (leg.sign >= 0) "+1" else "-1"
                val sliceStr = when (val s = leg.slice) {
                    AmountSlice.Full -> "100%"
                    is AmountSlice.Rational -> if (s.complement) "Remainder (1 - ${s.numerator}/${s.denominator})" else "${s.numerator}/${s.denominator}"
                    is AmountSlice.CustomSplit -> if (s.isMember) "Custom x/y" else "Remainder (1 - x/y)"
                }
                sb.appendLine("| `${rule.ruleId}` | ${rule.sectionRef} | ${rule.sourceCategoryLabel} | `$area` | `$col` | $signStr | `${leg.headResolution.name}` | $sliceStr |")
            }
        }
        return sb.toString()
    }
}

