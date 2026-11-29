package com.mpcs.audit.core.model.assumptions

import kotlinx.serialization.Serializable

/**
 * How Section 3 (Pending due at year end) deductions and additions of Union Calculation (Sec 7.5)
 * are treated in schedule postings and R&C Sundry Debtors Receipts.
 */
@Serializable
enum class UnionPendingPostingMode {
    /**
     * Default: `LastYear (+1) + CurrentYear (+1) - Pending (-1)` is posted to target heads
     * so net posted deductions/additions equal net settled deductions/additions, guaranteeing
     * R&C balances to the paisa and matching Year N -> Year N+1 carry-forward.
     */
    NET_SETTLED_MINUS_PENDING,

    /**
     * Alternative: Only LastYear + CurrentYear lines are posted; Pending section affects only
     * Union net pending (C). Note: if Pending deductions/additions are non-zero, R&C will show
     * the exact reconciliation variance.
     */
    MEMO_ONLY_NO_POSTING,
}

/**
 * Rounding policy for Schedule 6 percentage-based divisions (Sec 8 & Sec 16 D4).
 */
@Serializable
enum class Sch6PercentRoundingMode {
    /**
     * Default: Round each percentage head independently to paise using HALF_UP.
     * Unallocated difference stays in Undivided Profit.
     */
    EACH_HALF_UP_EXACT,

    /**
     * When entered percentages sum to exactly 100.00% (10,000 bps), push any 1-2 paise
     * rounding residual onto the last percentage head so divided total equals base profit.
     */
    PUSH_RESIDUAL_WHEN_100_PCT,
}

/**
 * Whether Schedule 6 base profit for percentage calculation can be overridden per year (Sec 8 & D5).
 */
@Serializable
enum class Sch6BaseProfitMode {
    /**
     * Default: Defaults to Undivided Profit O/B, editable per year (Check #8 still blocks ΣB > Undivided Profit O/B).
     */
    EDITABLE_DEFAULT_OB,

    /**
     * Locked strictly to Undivided Profit O/B.
     */
    LOCKED_TO_UNDIVIDED_PROFIT_OB,
}

/**
 * Default settlement counter-posting leg for extra (`OTHER`) Milk Sale heads (Sec 7.3 / G3).
 */
@Serializable
enum class MilkSaleCounterTarget {
    CASH_DAYBOOK,
    DEBTOR_SCH5,
    EXPENSE_SCH2,
    BANK_CREDIT,
}

/**
 * Reduced Accounting Assumptions configuration containing ONLY flags that change computed numbers.
 * Snapshotted onto each [com.mpcs.audit.core.model.domain.AuditYear] on creation and locked when CLOSED.
 */
@Serializable
data class AccountingAssumptions(
    val unionPendingSectionPostingMode: UnionPendingPostingMode = UnionPendingPostingMode.NET_SETTLED_MINUS_PENDING,
    val sch6PercentRoundingMode: Sch6PercentRoundingMode = Sch6PercentRoundingMode.EACH_HALF_UP_EXACT,
    val sch6BaseProfitMode: Sch6BaseProfitMode = Sch6BaseProfitMode.EDITABLE_DEFAULT_OB,
    val defaultExtraMilkSaleCounterTarget: MilkSaleCounterTarget = MilkSaleCounterTarget.CASH_DAYBOOK,
    val carryForwardExtendedBsItems: Boolean = true,
    val netPriorProfitAndLossOnCarryForward: Boolean = true,
)

/**
 * Presentation-only accounting conventions fixed as constants per specification.
 */
object PresentationConstants {
    const val SCH5_COL_B_GLOSSARY_KEY = "col_sch5_b" // Paid (B)
    const val SCH5_COL_C_GLOSSARY_KEY = "col_sch5_c" // Received (C)
    const val LF_NUMBERING_RESTARTS_PER_SCHEDULE = true
    const val SCH6_RETAINED_ZERO_PAYABLE = true
    const val FD_SINGLE_SOURCE_IN_SCH8 = true
    const val UNION_CUSTOM_SPLIT_X_IS_MEMBER_SHARE = true
}

