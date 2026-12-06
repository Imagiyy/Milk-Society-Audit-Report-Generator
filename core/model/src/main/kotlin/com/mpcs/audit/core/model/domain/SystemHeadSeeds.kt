package com.mpcs.audit.core.model.domain

import com.mpcs.audit.core.model.bilingual.HeadSearchMatcher
import com.mpcs.audit.core.model.glossary.GeneratedGlossary
import java.util.UUID

object SystemHeadKeys {
    // Schedule 1
    const val SCH1_CAN_WELDING = "sys_sch1_can_welding"
    const val SCH1_CLEANING_MATERIALS = "sys_sch1_cleaning_materials"
    const val SCH1_FLAG_DAY = "sys_sch1_flag_day"
    const val SCH1_LN2 = "sys_sch1_ln2"
    const val SCH1_MPCS_INCENTIVE = "sys_sch1_mpcs_incentive"
    const val SCH1_OTHER_EXPENSES = "sys_sch1_other_expenses"
    const val SCH1_UNION_PAYMENT_DIFF = "sys_sch1_union_payment_diff"

    // Schedule 2
    const val SCH2_FREE_MILK_EMPLOYEES = "sys_sch2_free_milk_employees"
    const val SCH2_SALARY = "sys_sch2_salary"
    const val SCH2_BICYCLE_ALLOWANCE = "sys_sch2_bicycle_allowance"
    const val SCH2_LEAVE_SALARY = "sys_sch2_leave_salary"
    const val SCH2_TRAVELLING_ALLOWANCE = "sys_sch2_travelling_allowance"
    const val SCH2_DAILY_WAGE = "sys_sch2_daily_wage"
    const val SCH2_SOCIETY_RENT = "sys_sch2_society_rent"
    const val SCH2_TYPING_PRINT = "sys_sch2_typing_print"
    const val SCH2_STATIONERY = "sys_sch2_stationery"
    const val SCH2_BOOKS_FORMS = "sys_sch2_books_forms"
    const val SCH2_EB_BILL = "sys_sch2_eb_bill"
    const val SCH2_POOJA = "sys_sch2_pooja"
    const val SCH2_STAFF_UNIFORM = "sys_sch2_staff_uniform"
    const val SCH2_EPF_CHARGES = "sys_sch2_epf_charges"
    const val SCH2_PONGAL_PARISU = "sys_sch2_pongal_parisu"
    const val SCH2_DEEPAVALI_KARUNAI = "sys_sch2_deepavali_karunai"
    const val SCH2_AUDIT_FEES = "sys_sch2_audit_fees"
    const val SCH2_XEROX = "sys_sch2_xerox"
    const val SCH2_BANK_COMMISSION = "sys_sch2_bank_commission"
    const val SCH2_ANNA_FUND_SOCIETY = "sys_sch2_anna_fund_society"
    const val SCH2_EX_GRATIA_SOCIETY = "sys_sch2_ex_gratia_society"
    const val SCH2_OTHER_EXPENSES = "sys_sch2_other_expenses"

    // Schedule 3
    const val SCH3_PAISA_VARAVU = "sys_sch3_paisa_varavu"
    const val SCH3_ADMISSION_FEES = "sys_sch3_admission_fees"
    const val SCH3_BANK_INTEREST = "sys_sch3_bank_interest"
    const val SCH3_FD_INTEREST = "sys_sch3_fd_interest"
    const val SCH3_OTHER_INCOMES = "sys_sch3_other_incomes"

    // Schedule 4
    const val SCH4_MILK_PURCHASE_PAYABLE = "sys_sch4_milk_purchase_payable"
    const val SCH4_BMC_HONORARIUM = "sys_sch4_bmc_honorarium"
    const val SCH4_SECRETARY_ADVANCE = "sys_sch4_secretary_advance"
    const val SCH4_EXCESS = "sys_sch4_excess"
    const val SCH4_EPF_MEMBER_DED = "sys_sch4_epf_member_ded"
    const val SCH4_FBF_MEMBER_DED = "sys_sch4_fbf_member_ded"
    const val SCH4_VCCB_LOAN = "sys_sch4_vccb_loan"
    const val SCH4_OMISSION = "sys_sch4_omission"
    const val SCH4_FBF = "sys_sch4_fbf"
    const val SCH4_EPF = "sys_sch4_epf"

    // Schedule 5
    const val SCH5_UNION_MILK_SALES = "sys_sch5_union_milk_sales"
    const val SCH5_CATTLE_FEED = "sys_sch5_cattle_feed"
    const val SCH5_BY_PRODUCTS = "sys_sch5_by_products"
    const val SCH5_MINERAL_MIXTURE = "sys_sch5_mineral_mixture"
    const val SCH5_SEMEN = "sys_sch5_semen"
    const val SCH5_ANNA_INSURANCE = "sys_sch5_anna_insurance"
    const val SCH5_MILK_DEFICIT = "sys_sch5_milk_deficit"
    const val SCH5_MEMBER_ADVANCE = "sys_sch5_member_advance"
    const val SCH5_STAFF_FESTIVAL_ADVANCE = "sys_sch5_staff_festival_advance"
    const val SCH5_SECRETARY_ADVANCE = "sys_sch5_secretary_advance"
    const val SCH5_TDS_Q = "sys_sch5_tds_q"
    const val SCH5_NLM_INSURANCE = "sys_sch5_nlm_insurance"
    const val SCH5_KALAIGNAR_FUND = "sys_sch5_kalaignar_fund"
    const val SCH5_ANNA_FUND_MEMBER = "sys_sch5_anna_fund_member"
    const val SCH5_EX_GRATIA_MEMBER = "sys_sch5_ex_gratia_member"

    // Schedule 6 (NO default rates!)
    const val SCH6_RESERVE_FUND = "sys_sch6_reserve_fund"
    const val SCH6_COOP_RD_FUND = "sys_sch6_coop_rd_fund"
    const val SCH6_COOP_EDUCATION_FUND = "sys_sch6_coop_education_fund"
    const val SCH6_BUILDING_FUND = "sys_sch6_building_fund"
    const val SCH6_CATTLE_DEV_FUND = "sys_sch6_cattle_dev_fund"
    const val SCH6_GENERAL_WELFARE_FUND = "sys_sch6_general_welfare_fund"
    const val SCH6_EMPLOYEES_BONUS = "sys_sch6_employees_bonus"
    const val SCH6_MEMBERS_DIVIDEND = "sys_sch6_members_dividend"
    const val SCH6_MEMBERS_BONUS = "sys_sch6_members_bonus"

    // Schedule 7
    const val SCH7_RESERVE_FUND = "sys_sch7_reserve_fund"
    const val SCH7_BUILDING_FUND = "sys_sch7_building_fund"
    const val SCH7_CATTLE_DEV_FUND = "sys_sch7_cattle_dev_fund"
    const val SCH7_GENERAL_WELFARE_FUND = "sys_sch7_general_welfare_fund"

    // Schedule 8
    const val SCH8_FIXED_DEPOSIT = "sys_sch8_fixed_deposit"

    // Schedule 9 – Non-Statutory Reserves
    const val SCH9_EQUIP_DEPRECIATION = "sys_sch9_equip_dep"
    const val SCH9_DAMAGED_EQUIP_DEPRECIATION = "sys_sch9_damaged_equip_dep"
    const val SCH9_SHORTAGE_EQUIP = "sys_sch9_shortage_equip"
    const val SCH9_OVERDUE_RECEIVABLES = "sys_sch9_overdue_receivables"
    const val SCH9_UNION_SHARE_INVESTMENT = "sys_sch9_union_share_investment"
    const val SCH9_LOW_QUALITY_MILK = "sys_sch9_low_quality_milk"
    const val SCH9_MILK_SHORTAGE_ALLOWANCE = "sys_sch9_milk_shortage_allowance"

    // Milk & Direct Heads
    const val MILK_PURCHASE_COW = "sys_milk_purchase_cow"
    const val MILK_PURCHASE_BUFFALO = "sys_milk_purchase_buffalo"
    const val MILK_SALE_LOCAL = "sys_milk_sale_local"
    const val MILK_SALE_UNION_COW = "sys_milk_sale_union_cow"
    const val MILK_SALE_UNION_BUFFALO = "sys_milk_sale_union_buffalo"
    const val MILK_SALE_STAFF_FREE = "sys_milk_sale_staff_free"
    const val SHARE_CAPITAL = "sys_share_capital"
    const val FIXED_ASSETS = "sys_fixed_assets"
    const val FURNITURES = "sys_furnitures"
    const val SHARE_INVESTMENTS = "sys_share_investments"
    const val SHARE_INVESTMENT_UNION = "sys_share_investment_union"
    const val SHARE_INVESTMENT_BANK = "sys_share_investment_bank"
    const val BANK_PRIMARY = "sys_bank_primary"
}

object SystemHeadSeeds {
    private data class SeedSpec(
        val systemKey: String,
        val glossaryKey: String,
        val schedule: ScheduleId,
        val kind: HeadKind,
        val sortOrder: Int,
        val retainedOrPayable: Sch6HeadType? = null,
        val aliases: List<String> = emptyList(),
    )

    private val specs: List<SeedSpec> = listOf(
        // Schedule 1
        SeedSpec(SystemHeadKeys.SCH1_CAN_WELDING, "head_can_welding", ScheduleId.SCH_1_TRADING_EXPENSES, HeadKind.EXPENSE, 1),
        SeedSpec(SystemHeadKeys.SCH1_CLEANING_MATERIALS, "head_cleaning_materials", ScheduleId.SCH_1_TRADING_EXPENSES, HeadKind.EXPENSE, 2),
        SeedSpec(SystemHeadKeys.SCH1_FLAG_DAY, "head_flag_day", ScheduleId.SCH_1_TRADING_EXPENSES, HeadKind.EXPENSE, 3),
        SeedSpec(SystemHeadKeys.SCH1_LN2, "head_ln2", ScheduleId.SCH_1_TRADING_EXPENSES, HeadKind.EXPENSE, 4),
        SeedSpec(SystemHeadKeys.SCH1_MPCS_INCENTIVE, "head_mpcs_incentive", ScheduleId.SCH_1_TRADING_EXPENSES, HeadKind.EXPENSE, 5),
        SeedSpec(SystemHeadKeys.SCH1_UNION_PAYMENT_DIFF, "head_union_payment_diff", ScheduleId.SCH_1_TRADING_EXPENSES, HeadKind.EXPENSE, 6),
        SeedSpec(SystemHeadKeys.SCH1_OTHER_EXPENSES, "head_sch1_other_expenses", ScheduleId.SCH_1_TRADING_EXPENSES, HeadKind.EXPENSE, 90, aliases = listOf("Sch_1_Other Expesnes", "other expenses")),

        // Schedule 2
        SeedSpec(SystemHeadKeys.SCH2_SALARY, "head_salary", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 1, aliases = listOf("sambalam")),
        SeedSpec(SystemHeadKeys.SCH2_BICYCLE_ALLOWANCE, "head_bicycle_allowance", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 2),
        SeedSpec(SystemHeadKeys.SCH2_LEAVE_SALARY, "head_leave_salary", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 3),
        SeedSpec(SystemHeadKeys.SCH2_TRAVELLING_ALLOWANCE, "head_travelling_allowance", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 4),
        SeedSpec(SystemHeadKeys.SCH2_DAILY_WAGE, "head_daily_wage_worker", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 5),
        SeedSpec(SystemHeadKeys.SCH2_SOCIETY_RENT, "head_society_rent", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 6),
        SeedSpec(SystemHeadKeys.SCH2_TYPING_PRINT, "head_typing_print", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 7),
        SeedSpec(SystemHeadKeys.SCH2_STATIONERY, "head_stationery", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 8),
        SeedSpec(SystemHeadKeys.SCH2_BOOKS_FORMS, "head_books_and_forms", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 9),
        SeedSpec(SystemHeadKeys.SCH2_EB_BILL, "head_eb_bill", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 10),
        SeedSpec(SystemHeadKeys.SCH2_POOJA, "head_pooja_expenses", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 11),
        SeedSpec(SystemHeadKeys.SCH2_STAFF_UNIFORM, "head_staff_uniform", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 12),
        SeedSpec(SystemHeadKeys.SCH2_EPF_CHARGES, "head_epf_charges", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 13),
        SeedSpec(SystemHeadKeys.SCH2_PONGAL_PARISU, "head_pongal_parisu", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 14),
        SeedSpec(SystemHeadKeys.SCH2_DEEPAVALI_KARUNAI, "head_deepavali_karunai", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 15),
        SeedSpec(SystemHeadKeys.SCH2_AUDIT_FEES, "head_audit_fees", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 16),
        SeedSpec(SystemHeadKeys.SCH2_XEROX, "head_xerox", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 17),
        SeedSpec(SystemHeadKeys.SCH2_BANK_COMMISSION, "head_bank_commission", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 18),
        SeedSpec(SystemHeadKeys.SCH2_FREE_MILK_EMPLOYEES, "head_free_milk_employees", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 19),
        SeedSpec(SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY, "head_anna_fund_society", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 20),
        SeedSpec(SystemHeadKeys.SCH2_EX_GRATIA_SOCIETY, "head_ex_gratia_society", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 21),
        SeedSpec(SystemHeadKeys.SCH2_OTHER_EXPENSES, "head_sch2_other_expenses", ScheduleId.SCH_2_EC_EXPENSES, HeadKind.EXPENSE, 90, aliases = listOf("Sch_2_Other Expesnes", "other expenses")),

        // Schedule 3
        SeedSpec(SystemHeadKeys.SCH3_PAISA_VARAVU, "head_paisa_varavu", ScheduleId.SCH_3_MISC_INCOME, HeadKind.INCOME, 1),
        SeedSpec(SystemHeadKeys.SCH3_ADMISSION_FEES, "head_admission_fees", ScheduleId.SCH_3_MISC_INCOME, HeadKind.INCOME, 2),
        SeedSpec(SystemHeadKeys.SCH3_BANK_INTEREST, "head_bank_interest", ScheduleId.SCH_3_MISC_INCOME, HeadKind.INCOME, 3),
        SeedSpec(SystemHeadKeys.SCH3_FD_INTEREST, "head_fd_interest", ScheduleId.SCH_3_MISC_INCOME, HeadKind.INCOME, 4),
        SeedSpec(SystemHeadKeys.SCH3_OTHER_INCOMES, "head_sch3_other_incomes", ScheduleId.SCH_3_MISC_INCOME, HeadKind.INCOME, 90, aliases = listOf("other incomes")),

        // Schedule 4 (Milk purchase payable MUST be first)
        SeedSpec(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE, "head_milk_purchase_payable", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 1),
        SeedSpec(SystemHeadKeys.SCH4_BMC_HONORARIUM, "head_bmc_honorarium", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 2),
        SeedSpec(SystemHeadKeys.SCH4_SECRETARY_ADVANCE, "head_cred_secretary_advance", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 3),
        SeedSpec(SystemHeadKeys.SCH4_EXCESS, "head_excess", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 4),
        SeedSpec(SystemHeadKeys.SCH4_EPF_MEMBER_DED, "head_epf_member_deduction", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 5),
        SeedSpec(SystemHeadKeys.SCH4_FBF_MEMBER_DED, "head_fbf_member_deduction", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 6),
        SeedSpec(SystemHeadKeys.SCH4_VCCB_LOAN, "head_vccb_loan", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 7),
        SeedSpec(SystemHeadKeys.SCH4_OMISSION, "head_omission", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 8),
        SeedSpec(SystemHeadKeys.SCH4_FBF, "head_fbf_payable", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 9),
        SeedSpec(SystemHeadKeys.SCH4_EPF, "head_epf_payable", ScheduleId.SCH_4_SUNDRY_CREDITORS, HeadKind.CREDITOR, 10),

        // Schedule 5 (Union milk sales MUST be first)
        SeedSpec(SystemHeadKeys.SCH5_UNION_MILK_SALES, "head_union_milk_sales", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 1),
        SeedSpec(SystemHeadKeys.SCH5_CATTLE_FEED, "head_cattle_feed", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 2),
        SeedSpec(SystemHeadKeys.SCH5_BY_PRODUCTS, "head_by_products", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 3),
        SeedSpec(SystemHeadKeys.SCH5_MINERAL_MIXTURE, "head_mineral_mixture", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 4),
        SeedSpec(SystemHeadKeys.SCH5_SEMEN, "head_semen", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 5),
        SeedSpec(SystemHeadKeys.SCH5_ANNA_INSURANCE, "head_anna_insurance", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 6),
        SeedSpec(SystemHeadKeys.SCH5_MILK_DEFICIT, "head_milk_deficit", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 7),
        SeedSpec(SystemHeadKeys.SCH5_MEMBER_ADVANCE, "head_member_advance", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 8),
        SeedSpec(SystemHeadKeys.SCH5_STAFF_FESTIVAL_ADVANCE, "head_staff_festival_advance", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 9),
        SeedSpec(SystemHeadKeys.SCH5_SECRETARY_ADVANCE, "head_debt_secretary_advance", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 10),
        SeedSpec(SystemHeadKeys.SCH5_TDS_Q, "head_tds_q", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 11),
        SeedSpec(SystemHeadKeys.SCH5_NLM_INSURANCE, "head_nlm_insurance", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 12),
        SeedSpec(SystemHeadKeys.SCH5_KALAIGNAR_FUND, "head_kalaignar_fund", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 13),
        SeedSpec(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER, "head_anna_fund_member", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 14),
        SeedSpec(SystemHeadKeys.SCH5_EX_GRATIA_MEMBER, "head_ex_gratia_member", ScheduleId.SCH_5_SUNDRY_DEBTORS, HeadKind.DEBTOR, 15),

        // Schedule 6 (System heads only; rates are NEVER hard-coded)
        SeedSpec(SystemHeadKeys.SCH6_RESERVE_FUND, "head_reserve_fund", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 1, Sch6HeadType.RETAINED, aliases = listOf("kaapunidhi")),
        SeedSpec(SystemHeadKeys.SCH6_COOP_RD_FUND, "head_coop_rd_fund", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 2, Sch6HeadType.PAYABLE),
        SeedSpec(SystemHeadKeys.SCH6_COOP_EDUCATION_FUND, "head_coop_education_fund", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 3, Sch6HeadType.PAYABLE),
        SeedSpec(SystemHeadKeys.SCH6_BUILDING_FUND, "head_building_fund", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 4, Sch6HeadType.RETAINED),
        SeedSpec(SystemHeadKeys.SCH6_CATTLE_DEV_FUND, "head_cattle_dev_fund", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 5, Sch6HeadType.RETAINED),
        SeedSpec(SystemHeadKeys.SCH6_GENERAL_WELFARE_FUND, "head_general_welfare_fund", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 6, Sch6HeadType.RETAINED),
        SeedSpec(SystemHeadKeys.SCH6_EMPLOYEES_BONUS, "head_employees_bonus", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 7, Sch6HeadType.PAYABLE),
        SeedSpec(SystemHeadKeys.SCH6_MEMBERS_DIVIDEND, "head_members_dividend", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 8, Sch6HeadType.PAYABLE),
        SeedSpec(SystemHeadKeys.SCH6_MEMBERS_BONUS, "head_members_bonus", ScheduleId.SCH_6_NET_PROFIT_SHARE, HeadKind.PROFIT_SHARE, 9, Sch6HeadType.PAYABLE),

        // Schedule 7
        SeedSpec(SystemHeadKeys.SCH7_RESERVE_FUND, "head_reserve_fund", ScheduleId.SCH_7_RESERVES_FUNDS, HeadKind.RESERVE_FUND, 1, aliases = listOf("kaapunidhi")),
        SeedSpec(SystemHeadKeys.SCH7_BUILDING_FUND, "head_building_fund", ScheduleId.SCH_7_RESERVES_FUNDS, HeadKind.RESERVE_FUND, 2),
        SeedSpec(SystemHeadKeys.SCH7_CATTLE_DEV_FUND, "head_cattle_dev_fund", ScheduleId.SCH_7_RESERVES_FUNDS, HeadKind.RESERVE_FUND, 3),
        SeedSpec(SystemHeadKeys.SCH7_GENERAL_WELFARE_FUND, "head_general_welfare_fund", ScheduleId.SCH_7_RESERVES_FUNDS, HeadKind.RESERVE_FUND, 4),

        // Schedule 8
        SeedSpec(SystemHeadKeys.SCH8_FIXED_DEPOSIT, "head_fixed_deposit", ScheduleId.SCH_8_FIXED_DEPOSITS, HeadKind.FIXED_DEPOSIT, 1),

        // Schedule 9 – Non-Statutory Reserves
        SeedSpec(SystemHeadKeys.SCH9_EQUIP_DEPRECIATION, "head_nsr_equip_dep", ScheduleId.SCH_9_NON_STATUTORY_RESERVES, HeadKind.NON_STATUTORY_RESERVE, 1),
        SeedSpec(SystemHeadKeys.SCH9_DAMAGED_EQUIP_DEPRECIATION, "head_nsr_damaged_equip_dep", ScheduleId.SCH_9_NON_STATUTORY_RESERVES, HeadKind.NON_STATUTORY_RESERVE, 2),
        SeedSpec(SystemHeadKeys.SCH9_SHORTAGE_EQUIP, "head_nsr_shortage_equip", ScheduleId.SCH_9_NON_STATUTORY_RESERVES, HeadKind.NON_STATUTORY_RESERVE, 3),
        SeedSpec(SystemHeadKeys.SCH9_OVERDUE_RECEIVABLES, "head_nsr_debtors_reserve", ScheduleId.SCH_9_NON_STATUTORY_RESERVES, HeadKind.NON_STATUTORY_RESERVE, 4),
        SeedSpec(SystemHeadKeys.SCH9_UNION_SHARE_INVESTMENT, "head_nsr_union_share_inv", ScheduleId.SCH_9_NON_STATUTORY_RESERVES, HeadKind.NON_STATUTORY_RESERVE, 5),
        SeedSpec(SystemHeadKeys.SCH9_LOW_QUALITY_MILK, "head_nsr_low_quality_milk", ScheduleId.SCH_9_NON_STATUTORY_RESERVES, HeadKind.NON_STATUTORY_RESERVE, 6),
        SeedSpec(SystemHeadKeys.SCH9_MILK_SHORTAGE_ALLOWANCE, "head_nsr_milk_shortage", ScheduleId.SCH_9_NON_STATUTORY_RESERVES, HeadKind.NON_STATUTORY_RESERVE, 7),

        // Milk & Direct Heads
        SeedSpec(SystemHeadKeys.MILK_PURCHASE_COW, "head_cow_milk_purchase", ScheduleId.MILK_PURCHASE, HeadKind.MILK_PURCHASE, 1),
        SeedSpec(SystemHeadKeys.MILK_PURCHASE_BUFFALO, "head_buffalo_milk_purchase", ScheduleId.MILK_PURCHASE, HeadKind.MILK_PURCHASE, 2),
        SeedSpec(SystemHeadKeys.MILK_SALE_LOCAL, "head_local_milk_sale", ScheduleId.MILK_SALE, HeadKind.MILK_SALE, 1),
        SeedSpec(SystemHeadKeys.MILK_SALE_UNION_COW, "head_union_cow_milk_sale", ScheduleId.MILK_SALE, HeadKind.MILK_SALE, 2),
        SeedSpec(SystemHeadKeys.MILK_SALE_UNION_BUFFALO, "head_union_buffalo_milk_sale", ScheduleId.MILK_SALE, HeadKind.MILK_SALE, 3),
        SeedSpec(SystemHeadKeys.MILK_SALE_STAFF_FREE, "head_free_milk_employees", ScheduleId.MILK_SALE, HeadKind.MILK_SALE, 4),
        SeedSpec(SystemHeadKeys.SHARE_CAPITAL, "head_share_capital", ScheduleId.SHARE_CAPITAL, HeadKind.CAPITAL_OR_ASSET, 1),
        SeedSpec(SystemHeadKeys.FIXED_ASSETS, "line_fixed_assets_net", ScheduleId.FIXED_ASSETS, HeadKind.CAPITAL_OR_ASSET, 1),
        SeedSpec(SystemHeadKeys.FURNITURES, "head_furnitures", ScheduleId.FURNITURES, HeadKind.CAPITAL_OR_ASSET, 1),
        SeedSpec(SystemHeadKeys.SHARE_INVESTMENTS, "head_share_investments", ScheduleId.SHARE_INVESTMENTS, HeadKind.CAPITAL_OR_ASSET, 1),
        SeedSpec(SystemHeadKeys.SHARE_INVESTMENT_UNION, "head_share_investment_union", ScheduleId.SHARE_INVESTMENTS, HeadKind.CAPITAL_OR_ASSET, 2),
        SeedSpec(SystemHeadKeys.SHARE_INVESTMENT_BANK, "head_share_investment_bank", ScheduleId.SHARE_INVESTMENTS, HeadKind.CAPITAL_OR_ASSET, 3),
        SeedSpec(SystemHeadKeys.BANK_PRIMARY, "head_bank_primary", ScheduleId.BANK_ACCOUNT, HeadKind.BANK_ACCOUNT, 1),
    )

    fun createForSociety(societyId: String): List<Head> = specs.map { spec ->
        val term = requireNotNull(GeneratedGlossary.byKey[spec.glossaryKey]) {
            "Missing glossary key ${spec.glossaryKey}"
        }
        Head(
            id = deterministicHeadId(societyId, spec.systemKey),
            societyId = societyId,
            systemKey = spec.systemKey,
            nameEn = term.textEn,
            nameTa = term.textTa,
            schedule = spec.schedule,
            kind = spec.kind,
            isSystem = true,
            sortOrder = spec.sortOrder,
            retainedOrPayable = spec.retainedOrPayable,
            matchKey = HeadSearchMatcher.buildCombinedMatchKey(term.textEn, term.textTa),
            aliases = spec.aliases,
            translationMissing = false,
        )
    }

    fun deterministicHeadId(societyId: String, systemKey: String): String =
        UUID.nameUUIDFromBytes("$societyId:$systemKey".toByteArray(Charsets.UTF_8)).toString()
}

