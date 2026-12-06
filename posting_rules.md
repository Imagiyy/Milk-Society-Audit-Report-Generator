# Posting Rules Reference (Auto-Generated from `PostingRuleTable`)

All posting rules in Section 7 are declared as structured data in `PostingRuleTable.kt`.

Union Calculation Section Policy (`D2`): `NET_SETTLED_MINUS_PENDING` is fixed (`LAST_YEAR (+1)`, `CURRENT_YEAR (+1)`, `PENDING (-1)`) so R&C always balances.

| Rule ID | Section | Source Category | Target Area | Column | Sign | Head Resolution | Slice |
|---|---|---|---|---|---|---|---|
| `MILK_PURCHASE` | 7.2 | Milk Purchase (Cow / Buffalo / More heads) | `SCH_4` | `COL_4B_RECEIVED` | +1 | `MILK_PURCHASE_CREDITOR` | 100% |
| `MILK_PURCHASE` | 7.2 | Milk Purchase (Cow / Buffalo / More heads) | `RC_CHARGES_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_PURCHASE` | 7.2 | Milk Purchase (Cow / Buffalo / More heads) | `TRADING_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_LOCAL` | 7.3 | Milk Sale – Local | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_LOCAL` | 7.3 | Milk Sale – Local | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_LOCAL` | 7.3 | Milk Sale – Local | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_UNION_COW` | 7.3 | Milk Sale – Union Cow | `SCH_5` | `COL_5B_PAID` | +1 | `SYSTEM_UNION_MILK_SALES` | 100% |
| `MILK_SALE_UNION_COW` | 7.3 | Milk Sale – Union Cow | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_UNION_COW` | 7.3 | Milk Sale – Union Cow | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_UNION_BUFFALO` | 7.3 | Milk Sale – Union Buffalo | `SCH_5` | `COL_5B_PAID` | +1 | `SYSTEM_UNION_MILK_SALES` | 100% |
| `MILK_SALE_UNION_BUFFALO` | 7.3 | Milk Sale – Union Buffalo | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_UNION_BUFFALO` | 7.3 | Milk Sale – Union Buffalo | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_STAFF_FREE` | 7.3 | Milk Sale – Free milk to employees | `SCH_2` | `COL_A_PAID_OR_RECEIVED` | +1 | `SYSTEM_FREE_MILK_EMPLOYEES` | 100% |
| `MILK_SALE_STAFF_FREE` | 7.3 | Milk Sale – Free milk to employees | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_STAFF_FREE` | 7.3 | Milk Sale – Free milk to employees | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_CASH` | 7.3 / G3 | Milk Sale – Other (Cash counter-leg) | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_CASH` | 7.3 / G3 | Milk Sale – Other (Cash counter-leg) | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_CASH` | 7.3 / G3 | Milk Sale – Other (Cash counter-leg) | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_DEBTOR` | 7.3 / G3 | Milk Sale – Other (Sch 5 Debtor counter-leg) | `SCH_5` | `COL_5B_PAID` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `MILK_SALE_OTHER_DEBTOR` | 7.3 / G3 | Milk Sale – Other (Sch 5 Debtor counter-leg) | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_DEBTOR` | 7.3 / G3 | Milk Sale – Other (Sch 5 Debtor counter-leg) | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_EXPENSE` | 7.3 / G3 | Milk Sale – Other (Sch 2 Expense counter-leg) | `SCH_2` | `COL_A_PAID_OR_RECEIVED` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `MILK_SALE_OTHER_EXPENSE` | 7.3 / G3 | Milk Sale – Other (Sch 2 Expense counter-leg) | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_EXPENSE` | 7.3 / G3 | Milk Sale – Other (Sch 2 Expense counter-leg) | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_BANK` | 7.3 / G3 | Milk Sale – Other (Bank Credit counter-leg) | `BANK_CREDIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_BANK` | 7.3 / G3 | Milk Sale – Other (Bank Credit counter-leg) | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `MILK_SALE_OTHER_BANK` | 7.3 / G3 | Milk Sale – Other (Bank Credit counter-leg) | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1A_SHARE_CAPITAL_REC` | 7.4.1a | Day Book Part 1 a – Share Capital received | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1A_SHARE_CAPITAL_REC` | 7.4.1a | Day Book Part 1 a – Share Capital received | `BS_SHARE_CAPITAL` | `DIRECT_RECEIPT` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1B_DIRECT_INCOME` | 7.4.1b | Day Book Part 1 b – Direct incomes (Paisa varavu / Admission fees / Others) | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1B_DIRECT_INCOME` | 7.4.1b | Day Book Part 1 b – Direct incomes (Paisa varavu / Admission fees / Others) | `SCH_3` | `COL_A_PAID_OR_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1C_DEBTOR_RECEIVED` | 7.4.1c | Day Book Part 1 c – Sundry Debtors received | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1C_DEBTOR_RECEIVED` | 7.4.1c | Day Book Part 1 c – Sundry Debtors received | `SCH_5` | `COL_5C_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1D_CREDITOR_RECEIVED` | 7.4.1d | Day Book Part 1 d – Sundry Creditors received | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1D_CREDITOR_RECEIVED` | 7.4.1d | Day Book Part 1 d – Sundry Creditors received | `SCH_4` | `COL_4B_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1E_BANK_WITHDRAWN` | 7.4.1e / 7.6 | Day Book Part 1 e – Bank withdrawn | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1E_BANK_WITHDRAWN` | 7.4.1e / 7.6 | Day Book Part 1 e – Bank withdrawn | `BANK_DEBIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1_OTHER` | 7.4.1 | Day Book Part 1 – Others (explicit mapping) | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_1_OTHER` | 7.4.1 | Day Book Part 1 – Others (explicit mapping) | `EXPLICIT_MAPPING` | `EXPLICIT_COLUMN` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2A_TRADE_EXP` | 7.4.2a | Day Book Part 2 a – Trade expenses | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2A_TRADE_EXP` | 7.4.2a | Day Book Part 2 a – Trade expenses | `SCH_1` | `COL_A_PAID_OR_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2B_EC_EXP` | 7.4.2b | Day Book Part 2 b – E&C expenses | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2B_EC_EXP` | 7.4.2b | Day Book Part 2 b – E&C expenses | `SCH_2` | `COL_A_PAID_OR_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2C_DEBTOR_PAID` | 7.4.2c | Day Book Part 2 c – Sundry Debtors paid | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2C_DEBTOR_PAID` | 7.4.2c | Day Book Part 2 c – Sundry Debtors paid | `SCH_5` | `COL_5B_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2D_CREDITOR_PAID` | 7.4.2d | Day Book Part 2 d – Sundry Creditors paid | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2D_CREDITOR_PAID` | 7.4.2d | Day Book Part 2 d – Sundry Creditors paid | `SCH_4` | `COL_4C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2F_NPS_PAID` | 7.4.2f | Day Book Part 2 f – Net Profit Share paid | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2F_NPS_PAID` | 7.4.2f | Day Book Part 2 f – Net Profit Share paid | `SCH_6` | `COL_6C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2G_SHARE_CAPITAL_RET` | 7.4.2g | Day Book Part 2 g – Share Capital returned | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2G_SHARE_CAPITAL_RET` | 7.4.2g | Day Book Part 2 g – Share Capital returned | `BS_SHARE_CAPITAL` | `DIRECT_PAYMENT` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2I_FUNDS_UTILISED` | 7.4.2i | Day Book Part 2 i – Funds utilised | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2I_FUNDS_UTILISED` | 7.4.2i | Day Book Part 2 i – Funds utilised | `SCH_7` | `COL_7C_UTILISED` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2J_FIXED_ASSET_PURCH` | 7.4.2j | Day Book Part 2 j – Fixed asset purchased | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2J_FIXED_ASSET_PURCH` | 7.4.2j | Day Book Part 2 j – Fixed asset purchased | `BS_FIXED_ASSETS` | `DIRECT_PAYMENT` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2K_BANK_CASH_DEPOSIT` | 7.4.2e / 7.6 | Day Book Part 2 k – Bank cash deposit | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2K_BANK_CASH_DEPOSIT` | 7.4.2e / 7.6 | Day Book Part 2 k – Bank cash deposit | `BANK_CREDIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2L_FURNITURE_PURCH` | 7.4.2l | Day Book Part 2 l – Furniture purchased | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2L_FURNITURE_PURCH` | 7.4.2l | Day Book Part 2 l – Furniture purchased | `BS_FURNITURES` | `DIRECT_PAYMENT` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2M_SHARE_INV_PAID` | 7.4.2m | Day Book Part 2 m – Share invested in institutions | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2M_SHARE_INV_PAID` | 7.4.2m | Day Book Part 2 m – Share invested in institutions | `BS_SHARE_INVESTMENTS` | `DIRECT_PAYMENT` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2_OTHER` | 7.4.2 | Day Book Part 2 – Others (explicit mapping) | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `DB_2_OTHER` | 7.4.2 | Day Book Part 2 – Others (explicit mapping) | `EXPLICIT_MAPPING` | `EXPLICIT_COLUMN` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_D_CASH_WITHDRAWN` | 7.6 / 7.4.1e | Bank Debit a – Cash withdrawn | `BANK_DEBIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_D_CASH_WITHDRAWN` | 7.6 / 7.4.1e | Bank Debit a – Cash withdrawn | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_D_COMMISSION` | 7.6 | Bank Debit b – Bank commission | `BANK_DEBIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_D_COMMISSION` | 7.6 | Bank Debit b – Bank commission | `SCH_2` | `COL_A_PAID_OR_RECEIVED` | +1 | `SYSTEM_BANK_COMMISSION` | 100% |
| `BANK_D_OTHER` | 7.6 | Bank Debit c – Others (explicit mapping) | `BANK_DEBIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_D_OTHER` | 7.6 | Bank Debit c – Others (explicit mapping) | `EXPLICIT_MAPPING` | `EXPLICIT_COLUMN` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_C_UNION_RECEIPT` | 7.6 / 7.5 | Bank Credit a – Union bill payment received | `BANK_CREDIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_C_UNION_RECEIPT` | 7.6 / 7.5 | Bank Credit a – Union bill payment received | `BANK_UNION_CROSS_CHECK` | `-` | +1 | `SYSTEM_UNION_MILK_SALES` | 100% |
| `BANK_C_MISC_INCOME` | 7.6 | Bank Credit b – Misc income (e.g. interest) | `BANK_CREDIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_C_MISC_INCOME` | 7.6 | Bank Credit b – Misc income (e.g. interest) | `SCH_3` | `COL_A_PAID_OR_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_C_RETURNED_REVERSAL` | 7.6 | Bank Credit c – Payment returned due to error | `BANK_CREDIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_C_RETURNED_REVERSAL` | 7.6 | Bank Credit c – Payment returned due to error | `EXPLICIT_MAPPING` | `EXPLICIT_COLUMN` | -1 | `ENTRY_HEAD` | 100% |
| `BANK_C_CASH_DEPOSIT` | 7.6 / 7.4.2e | Bank Credit d – Cash deposit | `BANK_CREDIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_C_CASH_DEPOSIT` | 7.6 / 7.4.2e | Bank Credit d – Cash deposit | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_C_OTHER` | 7.6 | Bank Credit e – Others (explicit mapping) | `BANK_CREDIT_TOTAL` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `BANK_C_OTHER` | 7.6 | Bank Credit e – Others (explicit mapping) | `EXPLICIT_MAPPING` | `EXPLICIT_COLUMN` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_CF` | 7.5.1a | Union Deduction 1a – Cattle feed | `RC_CHARGES_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_CF` | 7.5.1a | Union Deduction 1a – Cattle feed | `TRADING_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_CF` | 7.5.1a | Union Deduction 1a – Cattle feed | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_CF` | 7.5.1a | Union Deduction 1a – Cattle feed | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_CF` | 7.5.1a | Union Deduction 1a – Cattle feed | `SCH_5` | `COL_5B_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_CF` | 7.5.1a | Union Deduction 1a – Cattle feed | `SCH_4` | `COL_4B_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_CF` | 7.5.1a | Union Deduction 1a – Cattle feed | `SCH_4` | `COL_4C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_BP` | 7.5.1a | Union Deduction 1a – By-products | `RC_CHARGES_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_BP` | 7.5.1a | Union Deduction 1a – By-products | `TRADING_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_BP` | 7.5.1a | Union Deduction 1a – By-products | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_BP` | 7.5.1a | Union Deduction 1a – By-products | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_BP` | 7.5.1a | Union Deduction 1a – By-products | `SCH_5` | `COL_5B_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_BP` | 7.5.1a | Union Deduction 1a – By-products | `SCH_4` | `COL_4B_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_BP` | 7.5.1a | Union Deduction 1a – By-products | `SCH_4` | `COL_4C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_MM` | 7.5.1a | Union Deduction 1a – Mineral mixture | `RC_CHARGES_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_MM` | 7.5.1a | Union Deduction 1a – Mineral mixture | `TRADING_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_MM` | 7.5.1a | Union Deduction 1a – Mineral mixture | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_MM` | 7.5.1a | Union Deduction 1a – Mineral mixture | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_MM` | 7.5.1a | Union Deduction 1a – Mineral mixture | `SCH_5` | `COL_5B_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_MM` | 7.5.1a | Union Deduction 1a – Mineral mixture | `SCH_4` | `COL_4B_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_MM` | 7.5.1a | Union Deduction 1a – Mineral mixture | `SCH_4` | `COL_4C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_SEM` | 7.5.1a | Union Deduction 1a – Frozen semen straw | `RC_CHARGES_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_SEM` | 7.5.1a | Union Deduction 1a – Frozen semen straw | `TRADING_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_SEM` | 7.5.1a | Union Deduction 1a – Frozen semen straw | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_SEM` | 7.5.1a | Union Deduction 1a – Frozen semen straw | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_SEM` | 7.5.1a | Union Deduction 1a – Frozen semen straw | `SCH_5` | `COL_5B_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_SEM` | 7.5.1a | Union Deduction 1a – Frozen semen straw | `SCH_4` | `COL_4B_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_SEM` | 7.5.1a | Union Deduction 1a – Frozen semen straw | `SCH_4` | `COL_4C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_OTHER` | 7.5.1a | Union Deduction 1a – Other purchase | `RC_CHARGES_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_OTHER` | 7.5.1a | Union Deduction 1a – Other purchase | `TRADING_PURCHASES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_OTHER` | 7.5.1a | Union Deduction 1a – Other purchase | `RC_RECEIPTS_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_OTHER` | 7.5.1a | Union Deduction 1a – Other purchase | `TRADING_SALES` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_PURCH_OTHER` | 7.5.1a | Union Deduction 1a – Other purchase | `SCH_5` | `COL_5B_PAID` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `UNION_DED_PURCH_OTHER` | 7.5.1a | Union Deduction 1a – Other purchase | `SCH_4` | `COL_4B_RECEIVED` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `UNION_DED_PURCH_OTHER` | 7.5.1a | Union Deduction 1a – Other purchase | `SCH_4` | `COL_4C_PAID` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `UNION_DED_TRADE_FLAG` | 7.5.1b | Union Deduction 1b – Flag day | `SCH_1` | `COL_A_PAID_OR_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_TRADE_LN2` | 7.5.1b | Union Deduction 1b – LN2 | `SCH_1` | `COL_A_PAID_OR_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_TRADE_INC` | 7.5.1b | Union Deduction 1b – MPCS incentive | `SCH_1` | `COL_A_PAID_OR_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_TRADE_OTHER` | 7.5.1b | Union Deduction 1b – Other trade expense | `SCH_1` | `COL_A_PAID_OR_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_TDS` | 7.5.1c | Union Deduction 1c – TDS Q | `SCH_5` | `COL_5B_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_TDS` | 7.5.1c | Union Deduction 1c – TDS Q | `SCH_4` | `COL_4B_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_TDS` | 7.5.1c | Union Deduction 1c – TDS Q | `SCH_4` | `COL_4C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_NLM` | 7.5.1c | Union Deduction 1c – NLM insurance | `SCH_5` | `COL_5B_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_NLM` | 7.5.1c | Union Deduction 1c – NLM insurance | `SCH_4` | `COL_4B_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_NLM` | 7.5.1c | Union Deduction 1c – NLM insurance | `SCH_4` | `COL_4C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_KALAIGNAR` | 7.5.1c | Union Deduction 1c – Kalaignar fund | `SCH_5` | `COL_5B_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_KALAIGNAR` | 7.5.1c | Union Deduction 1c – Kalaignar fund | `SCH_4` | `COL_4B_RECEIVED` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_KALAIGNAR` | 7.5.1c | Union Deduction 1c – Kalaignar fund | `SCH_4` | `COL_4C_PAID` | +1 | `ENTRY_HEAD` | 100% |
| `UNION_DED_DUES_OTHER` | 7.5.1c | Union Deduction 1c – Other dues | `SCH_5` | `COL_5B_PAID` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `UNION_DED_DUES_OTHER` | 7.5.1c | Union Deduction 1c – Other dues | `SCH_4` | `COL_4B_RECEIVED` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `UNION_DED_DUES_OTHER` | 7.5.1c | Union Deduction 1c – Other dues | `SCH_4` | `COL_4C_PAID` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `UNION_DED_SPLIT_ANNA` | 7.5.1d | Union Deduction 1d – Anna Fund (10/11 member, 1/11 society) | `SCH_5` | `COL_5B_PAID` | +1 | `SYSTEM_ANNA_FUND_MEMBER` | 10/11 |
| `UNION_DED_SPLIT_ANNA` | 7.5.1d | Union Deduction 1d – Anna Fund (10/11 member, 1/11 society) | `SCH_4` | `COL_4B_RECEIVED` | +1 | `SYSTEM_ANNA_FUND_MEMBER` | 10/11 |
| `UNION_DED_SPLIT_ANNA` | 7.5.1d | Union Deduction 1d – Anna Fund (10/11 member, 1/11 society) | `SCH_4` | `COL_4C_PAID` | +1 | `SYSTEM_ANNA_FUND_MEMBER` | 10/11 |
| `UNION_DED_SPLIT_ANNA` | 7.5.1d | Union Deduction 1d – Anna Fund (10/11 member, 1/11 society) | `SCH_2` | `COL_A_PAID_OR_RECEIVED` | +1 | `SYSTEM_ANNA_FUND_SOCIETY` | Remainder (1 - 10/11) |
| `UNION_DED_SPLIT_EXGRATIA` | 7.5.1d | Union Deduction 1d – Ex gratia (1/2 member, 1/2 society) | `SCH_5` | `COL_5B_PAID` | +1 | `SYSTEM_EX_GRATIA_MEMBER` | 1/2 |
| `UNION_DED_SPLIT_EXGRATIA` | 7.5.1d | Union Deduction 1d – Ex gratia (1/2 member, 1/2 society) | `SCH_4` | `COL_4B_RECEIVED` | +1 | `SYSTEM_EX_GRATIA_MEMBER` | 1/2 |
| `UNION_DED_SPLIT_EXGRATIA` | 7.5.1d | Union Deduction 1d – Ex gratia (1/2 member, 1/2 society) | `SCH_4` | `COL_4C_PAID` | +1 | `SYSTEM_EX_GRATIA_MEMBER` | 1/2 |
| `UNION_DED_SPLIT_EXGRATIA` | 7.5.1d | Union Deduction 1d – Ex gratia (1/2 member, 1/2 society) | `SCH_2` | `COL_A_PAID_OR_RECEIVED` | +1 | `SYSTEM_EX_GRATIA_SOCIETY` | Remainder (1 - 1/2) |
| `UNION_DED_SPLIT_OTHER` | 7.5.1d | Union Deduction 1d – Others (x/y member, remainder society) | `SCH_5` | `COL_5B_PAID` | +1 | `CUSTOM_MEMBER_HEAD` | Custom x/y |
| `UNION_DED_SPLIT_OTHER` | 7.5.1d | Union Deduction 1d – Others (x/y member, remainder society) | `SCH_4` | `COL_4B_RECEIVED` | +1 | `CUSTOM_MEMBER_HEAD` | Custom x/y |
| `UNION_DED_SPLIT_OTHER` | 7.5.1d | Union Deduction 1d – Others (x/y member, remainder society) | `SCH_4` | `COL_4C_PAID` | +1 | `CUSTOM_MEMBER_HEAD` | Custom x/y |
| `UNION_DED_SPLIT_OTHER` | 7.5.1d | Union Deduction 1d – Others (x/y member, remainder society) | `SCH_2` | `COL_A_PAID_OR_RECEIVED` | +1 | `CUSTOM_SOCIETY_HEAD` | Remainder (1 - x/y) |
| `UNION_ADD_BMC` | 7.5.2a | Union Addition 2a – BMC honorarium | `SCH_4` | `COL_4B_RECEIVED` | +1 | `SYSTEM_BMC_HONORARIUM` | 100% |
| `UNION_ADD_OTHER` | 7.5.2b | Union Addition 2b – Others (explicit mapping) | `EXPLICIT_MAPPING` | `EXPLICIT_COLUMN` | +1 | `CUSTOM_TARGET_HEAD` | 100% |
| `SCH8_FD_PLACED` | 7.4.2h / 8 | Schedule 8 – Fixed Deposit placed | `SCH_8` | `COL_8_PLACED` | +1 | `ENTRY_HEAD` | 100% |
| `SCH8_FD_PLACED` | 7.4.2h / 8 | Schedule 8 – Fixed Deposit placed | `DAYBOOK_PAYMENT` | `-` | +1 | `ENTRY_HEAD` | 100% |
| `SCH8_FD_MATURED` | 7.4.1f / 8 | Schedule 8 – Fixed Deposit matured | `SCH_8` | `COL_8_MATURED` | +1 | `ENTRY_HEAD` | 100% |
| `SCH8_FD_MATURED` | 7.4.1f / 8 | Schedule 8 – Fixed Deposit matured | `DAYBOOK_RECEIPT` | `-` | +1 | `ENTRY_HEAD` | 100% |
