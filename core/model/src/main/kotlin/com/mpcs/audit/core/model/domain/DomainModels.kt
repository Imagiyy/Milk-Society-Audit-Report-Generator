package com.mpcs.audit.core.model.domain

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import kotlinx.serialization.Serializable

@Serializable
data class Society(
    val id: String,
    val code: String,
    val nameEn: String,
    val nameTa: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
enum class AuditYearStatus {
    DRAFT,
    CLOSED,
}

@Serializable
data class AuditYear(
    val id: String,
    val societyId: String,
    val label: String,         // e.g. "2024-25"
    val startDateIso: String,  // e.g. "2024-04-01"
    val endDateIso: String,    // e.g. "2025-03-31"
    val status: AuditYearStatus = AuditYearStatus.DRAFT,
    val carriedForwardFromYearId: String? = null,
    val sch6BaseOverride: Money? = null,
    val assumptions: AccountingAssumptions = AccountingAssumptions(),
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    val isLocked: Boolean get() = status == AuditYearStatus.CLOSED
}

@Serializable
data class AppSettings(
    val appLanguage: AppLanguage = AppLanguage.EN,
    val reportLanguage: AppLanguage = AppLanguage.BILINGUAL,
    val showTamilNumerals: Boolean = false,
    val currencyStyle: CurrencyStyle = CurrencyStyle.SYMBOL,
    val negativeStyle: NegativeStyle = NegativeStyle.BRACKETS,
    val hasCompletedLanguageOnboarding: Boolean = false,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 30,
    val hideInRecents: Boolean = false,
    val hideInRecentsUserSet: Boolean = false,
    val defaultAssumptions: AccountingAssumptions = AccountingAssumptions(),
)

@Serializable
enum class ScheduleId {
    SCH_1_TRADING_EXPENSES,
    SCH_2_EC_EXPENSES,
    SCH_3_MISC_INCOME,
    SCH_4_SUNDRY_CREDITORS,
    SCH_5_SUNDRY_DEBTORS,
    SCH_6_NET_PROFIT_SHARE,
    SCH_7_RESERVES_FUNDS,
    SCH_8_FIXED_DEPOSITS,
    SCH_9_NON_STATUTORY_RESERVES,
    // Non-schedule balance sheet / trading heads
    SHARE_CAPITAL,
    FIXED_ASSETS,
    FURNITURES,
    SHARE_INVESTMENTS,
    BANK_ACCOUNT,
    MILK_PURCHASE,
    MILK_SALE,
    STOCK_ITEM,
}

@Serializable
enum class ScheduleColumn {
    // Sch 1-3
    COL_A_PAID_OR_RECEIVED,
    COL_B_YEAR_END_DUE,
    COL_C_LAST_YEAR_DUE,
    // Sch 4
    COL_4A_LAST_YEAR_DUE,
    COL_4B_RECEIVED,
    COL_4C_PAID,
    // Sch 5
    COL_5A_LAST_YEAR_DUE,
    COL_5B_PAID,
    COL_5C_RECEIVED,
    // Sch 6
    COL_6A_PAYABLE_OB,
    COL_6B_DIVIDED_PROFIT,
    COL_6C_PAID,
    // Sch 7
    COL_7A_OB,
    COL_7B_TRANSFER_FROM_PROFIT,
    COL_7C_UTILISED,
    // Sch 8
    COL_8_OB,
    COL_8_PLACED,
    COL_8_MATURED,
    // Sch 9
    COL_9B_RESERVATION_MADE,
    COL_9C_RESERVATION_RELEASED,
    // Direct Balance Sheet / Trading targets
    DIRECT_RECEIPT,
    DIRECT_PAYMENT,
}

@Serializable
enum class Sch6HeadType {
    RETAINED,
    PAYABLE,
}

@Serializable
enum class HeadKind {
    EXPENSE,
    INCOME,
    CREDITOR,
    DEBTOR,
    PROFIT_SHARE,
    RESERVE_FUND,
    FIXED_DEPOSIT,
    NON_STATUTORY_RESERVE,
    MILK_PURCHASE,
    MILK_SALE,
    CAPITAL_OR_ASSET,
    BANK_ACCOUNT,
    STOCK,
}

@Serializable
data class Head(
    val id: String,
    val societyId: String,
    val systemKey: String? = null,
    val conceptGroupId: String? = null,
    val nameEn: String,
    val nameTa: String,
    val schedule: ScheduleId,
    val kind: HeadKind,
    val isSystem: Boolean,
    val sortOrder: Int,
    val retainedOrPayable: Sch6HeadType? = null,
    val matchKey: String,
    val aliases: List<String> = emptyList(),
    val translationMissing: Boolean = false,
)

@Serializable
data class ScheduleRowConfig(
    val yearId: String,
    val schedule: ScheduleId,
    val headId: String,
    val lfNumber: String,
    val displayOrder: Int,
)

@Serializable
enum class OpeningKind {
    CASH_OB,
    BANK_OB,
    SHARE_CAPITAL_OB,
    FIXED_ASSETS_OB,
    UNDIVIDED_PROFIT_OB,
    PROVISIONS_OB,
    OTHER_LIABILITIES_OB,
    ACCUMULATED_LOSS_OB,
    SCH1_LAST_YEAR_DUE_C,
    SCH2_LAST_YEAR_DUE_C,
    SCH3_LAST_YEAR_DUE_C,
    SCH4_CREDITOR_OB,
    SCH5_DEBTOR_OB,
    SCH6_PAYABLE_OB,
    SCH7_RESERVE_OB,
    SCH9_NON_STATUTORY_RESERVE_OB,
    FURNITURES_OB,
    SHARE_INVESTMENT_OB,
}

@Serializable
data class OpeningBalance(
    val id: String,
    val yearId: String,
    val kind: OpeningKind,
    val headId: String? = null,
    val amount: Money,
    val note: String = "",
)

@Serializable
enum class PriorStatementType {
    RC_RECEIPTS,
    RC_CHARGES,
    TRADING_EXPENDITURE,
    TRADING_INCOME,
    PL_EXPENDITURE,
    PL_INCOME,
    BS_LIABILITIES,
    BS_ASSETS,
}

@Serializable
data class PriorYearStatementLine(
    val id: String,
    val yearId: String,
    val statementType: PriorStatementType,
    val headId: String? = null,
    val lineKey: String,
    val labelEn: String,
    val labelTa: String,
    val sortOrder: Int,
    val amount: Money,
)

@Serializable
data class MilkPurchase(
    val id: String,
    val yearId: String,
    val headId: String,
    val targetCreditorHeadId: String,
    val litres: Litres,
    val amount: Money,
)

@Serializable
enum class MilkSaleType {
    LOCAL,
    UNION_COW,
    UNION_BUFFALO,
    STAFF_FREE,
    OTHER,
}

@Serializable
data class MilkSale(
    val id: String,
    val yearId: String,
    val saleType: MilkSaleType,
    val headId: String,
    val customCounterTarget: MilkSaleCounterTarget? = null,
    val customCounterHeadId: String? = null,
    val litres: Litres,
    val amount: Money,
    val bankHeadId: String? = null,
)

@Serializable
enum class DayBookPart {
    RECEIPT,
    PAYMENT,
}

@Serializable
enum class DayBookCategory {
    // Part 1: Receipts
    R1A_SHARE_CAPITAL_RECEIVED,
    R1B_DIRECT_INCOME_MISC,        // Paisa varavu, Admission fees, Others -> Sch 3(A)
    R1C_SUNDRY_DEBTOR_RECEIVED,    // -> Sch 5(C)
    R1D_SUNDRY_CREDITOR_RECEIVED,  // -> Sch 4(B)
    R1E_BANK_WITHDRAWN,            // -> Bank D_CASH_WITHDRAWN
    R1_OTHER,                      // Explicit targetSchedule + targetColumn
    // Part 2: Payments
    P2A_TRADE_EXPENSE,             // -> Sch 1(A)
    P2B_EC_EXPENSE,                // -> Sch 2(A)
    P2C_SUNDRY_DEBTOR_PAID,        // -> Sch 5(B)
    P2D_SUNDRY_CREDITOR_PAID,      // -> Sch 4(C)
    P2F_NET_PROFIT_SHARE_PAID,     // -> Sch 6(C)
    P2G_SHARE_CAPITAL_RETURNED,
    P2I_FUNDS_UTILISED,            // -> Sch 7(C)
    P2J_FIXED_ASSET_PURCHASED,
    P2K_BANK_CASH_DEPOSIT,         // -> Bank C_CASH_DEPOSIT
    P2L_FURNITURE_PURCHASED,       // -> BS Furnitures
    P2M_SHARE_INVESTMENT_PAID,     // -> BS Share Invested in Institutions
    P2_OTHER,                      // Explicit targetSchedule + targetColumn
}

@Serializable
data class DayBookEntry(
    val id: String,
    val yearId: String,
    val part: DayBookPart,
    val category: DayBookCategory,
    val headId: String,
    val customTargetSchedule: ScheduleId? = null,
    val customTargetColumn: ScheduleColumn? = null,
    val amount: Money,
    val note: String = "",
)

@Serializable
enum class BankSide {
    DEBIT,  // Taken out of bank
    CREDIT, // Put into bank
}

@Serializable
enum class BankCategory {
    // Debit
    D_CASH_WITHDRAWN,
    D_BANK_COMMISSION,
    D_OTHER,                    // Explicit targetSchedule + targetColumn
    // Credit
    C_UNION_BILL_PAYMENT,
    C_MISC_INCOME,
    C_PAYMENT_RETURNED_ERROR,   // Explicit targetSchedule + targetColumn of original payment (negative posting)
    C_CASH_DEPOSIT,
    C_OTHER,                    // Explicit targetSchedule + targetColumn
}

@Serializable
data class BankEntry(
    val id: String,
    val yearId: String,
    val side: BankSide,
    val category: BankCategory,
    val headId: String,
    val customTargetSchedule: ScheduleId? = null,
    val customTargetColumn: ScheduleColumn? = null,
    val amount: Money,
    val note: String = "",
    val bankHeadId: String? = null,
)

@Serializable
enum class UnionSection {
    LAST_YEAR,
    CURRENT_YEAR,
    PENDING,
}

@Serializable
enum class UnionDirection {
    DEDUCTION,
    ADDITION,
}

@Serializable
enum class UnionLineCategory {
    // Section 1: Deductions
    DED_PURCHASE_CATTLE_FEED,
    DED_PURCHASE_BY_PRODUCTS,
    DED_PURCHASE_MINERAL_MIXTURE,
    DED_PURCHASE_SEMEN,
    DED_PURCHASE_OTHER,
    DED_TRADE_FLAG_DAY,
    DED_TRADE_LN2,
    DED_TRADE_MPCS_INCENTIVE,
    DED_TRADE_OTHER,
    DED_DUES_TDS_Q,
    DED_DUES_NLM_INSURANCE,
    DED_DUES_KALAIGNAR_FUND,
    DED_DUES_OTHER,
    DED_SPLIT_ANNA_FUND,
    DED_SPLIT_EX_GRATIA,
    DED_SPLIT_OTHER,
    // Section 2: Additions
    ADD_BMC_HONORARIUM,
    ADD_OTHER,
}

@Serializable
data class UnionLine(
    val id: String,
    val yearId: String,
    val section: UnionSection,
    val direction: UnionDirection,
    val category: UnionLineCategory,
    val headId: String,
    val amount: Money,
    val splitNumerator: Int? = null,
    val splitDenominator: Int? = null,
    val memberHeadId: String? = null,
    val societyHeadId: String? = null,
    val customTargetSchedule: ScheduleId? = null,
    val customTargetHeadId: String? = null,
    val customTargetColumn: ScheduleColumn? = null,
)

@Serializable
data class ScheduleInput(
    val id: String,
    val yearId: String,
    val schedule: ScheduleId,
    val headId: String,
    val column: ScheduleColumn,
    val amount: Money,
)

@Serializable
enum class Sch6EntryMode {
    AMOUNT,
    PERCENT,
}

/**
 * Schedule 6 profit appropriation input row.
 *
 * When [mode] == [Sch6EntryMode.AMOUNT], [valueScaled] is paise ([Money]).
 * When [mode] == [Sch6EntryMode.PERCENT], [valueScaled] is basis points ([BasisPoints]:
 * `100 bps = 1.00%`, `10_000 bps = 100.00%`).
 * Zero rates are hard-coded in production code; every rate is user-entered.
 */
@Serializable
data class Schedule6Row(
    val id: String,
    val yearId: String,
    val headId: String,
    val mode: Sch6EntryMode,
    val valueScaled: Long,
    val headType: Sch6HeadType,
) {
    fun amountOrZero(): Money = if (mode == Sch6EntryMode.AMOUNT) Money(valueScaled) else Money.ZERO
    fun percentBpsOrZero(): BasisPoints = if (mode == Sch6EntryMode.PERCENT) BasisPoints(valueScaled) else BasisPoints.ZERO
}

@Serializable
data class StockItem(
    val id: String,
    val yearId: String,
    val headId: String,
    val nameEn: String,
    val nameTa: String,
    val quantityScaled: Long, // scale 2 (e.g. 10.50 units = 1050)
    val rate: Money,
    val value: Money,
    val isOverrideValue: Boolean = false,
    val isOpening: Boolean,
)

@Serializable
data class FixedDeposit(
    val id: String,
    val yearId: String,
    val headId: String,
    val bankName: String,
    val fdNumber: String,
    val ob: Money,
    val placed: Money,
    val matured: Money,
)

@Serializable
data class ManualAdjustments(
    val yearId: String,
    val depreciation: Money = Money.ZERO,
    val otherProvisions: Money = Money.ZERO,
    val otherLiabilities: Money = Money.ZERO,
)

@Serializable
data class ValidationConfirmation(
    val id: String,
    val yearId: String,
    val checkId: String,
    val targetKey: String,
    val snapshotSignature: String,
    val confirmedAtEpochMs: Long,
)

