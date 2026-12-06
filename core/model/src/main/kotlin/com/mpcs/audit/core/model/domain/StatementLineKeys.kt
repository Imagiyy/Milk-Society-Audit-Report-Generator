package com.mpcs.audit.core.model.domain

/**
 * Canonical line keys emitted by the accounting engine for statements and matched by
 * Check #7 (Opening vs Prior Balance Sheet) and Year-End Carry-Forward.
 */
object StatementLineKeys {
    // Receipts & Charges Summarised Group Lines
    const val RC_REC_MISC_INCOME = "rc_rec_sch3_total"
    const val RC_CHG_TRADE_EXPENSES = "rc_chg_sch1_total"
    const val RC_CHG_EC_EXPENSES = "rc_chg_sch2_total"

    // Balance Sheet Liabilities
    const val BS_LIAB_SHARE_CAPITAL = "bs_liab_share_capital"
    const val BS_LIAB_RESERVE_PREFIX = "bs_liab_sch7_"
    const val BS_LIAB_NET_PROFIT_SHARE_PREFIX = "bs_liab_sch6_"
    const val BS_LIAB_CREDITOR_PREFIX = "bs_liab_sch4_"
    const val BS_LIAB_SUNDRY_CREDITORS = "bs_liab_sch4_total"
    const val BS_LIAB_OUTSTANDING_EXPENSES = "bs_liab_outstanding_expenses"
    const val BS_LIAB_PROVISIONS = "bs_liab_provisions"
    const val BS_LIAB_NON_STATUTORY_RESERVES = "bs_liab_sch9_non_statutory_reserves"
    const val BS_LIAB_UNDIVIDED_PROFIT_EARLIER = "bs_liab_undivided_profit_earlier"
    const val BS_LIAB_NET_PROFIT_YEAR = "bs_liab_net_profit_year"
    const val BS_LIAB_OTHER_LIABILITIES = "bs_liab_other_liabilities"

    // Balance Sheet Assets
    const val BS_ASSET_CASH_IN_HAND = "bs_asset_cash_in_hand"
    const val BS_ASSET_CASH_AT_BANK = "bs_asset_cash_at_bank"
    const val BS_ASSET_BANK_PREFIX = "bs_asset_bank_"
    const val BS_ASSET_FIXED_DEPOSITS = "bs_asset_fixed_deposits"
    const val BS_ASSET_DEBTOR_PREFIX = "bs_asset_sch5_"
    const val BS_ASSET_SUNDRY_DEBTORS = "bs_asset_sch5_total"
    const val BS_ASSET_INCOME_RECEIVABLE = "bs_asset_income_receivable"
    const val BS_ASSET_CLOSING_STOCK = "bs_asset_closing_stock"
    const val BS_ASSET_FIXED_ASSETS_NET = "bs_asset_fixed_assets_net"
    const val BS_ASSET_FURNITURES_NET = "bs_asset_furnitures_net"
    const val BS_ASSET_SHARE_INVESTMENTS = "bs_asset_share_investments"
    const val BS_ASSET_ACCUMULATED_LOSS = "bs_asset_accumulated_loss"
    const val BS_ASSET_NET_LOSS_YEAR = "bs_asset_net_loss_year"
}

