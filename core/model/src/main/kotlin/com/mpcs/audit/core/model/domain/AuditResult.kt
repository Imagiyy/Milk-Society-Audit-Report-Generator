package com.mpcs.audit.core.model.domain

import com.mpcs.audit.core.model.types.Money
import kotlinx.serialization.Serializable

@Serializable
enum class PostingTargetArea {
    SCH_1,
    SCH_2,
    SCH_3,
    SCH_4,
    SCH_5,
    SCH_6,
    SCH_7,
    SCH_8,
    SCH_9,
    RC_RECEIPTS_SALES,
    RC_CHARGES_PURCHASES,
    TRADING_SALES,
    TRADING_PURCHASES,
    DAYBOOK_RECEIPT,
    DAYBOOK_PAYMENT,
    BANK_DEBIT_TOTAL,
    BANK_CREDIT_TOTAL,
    BANK_UNION_CROSS_CHECK,
    BS_SHARE_CAPITAL,
    BS_FIXED_ASSETS,
    BS_FURNITURES,
    BS_SHARE_INVESTMENTS,
}

@Serializable
data class BankAccountSummary(
    val bankHeadId: String,
    val openingBalance: Money,
    val debitsTotal: Money,
    val creditsTotal: Money,
    val closingBalance: Money,
    val debitEntryIds: List<String> = emptyList(),
    val creditEntryIds: List<String> = emptyList(),
)

@Serializable
enum class SourceScreen {
    OPENING,
    MILK,
    DAYBOOK,
    BANK,
    UNION,
    SCHEDULES,
    STOCK_AND_MANUAL,
    STATEMENTS,
}

@Serializable
data class PostingLine(
    val id: String,
    val ruleId: String,
    val sourceEntryId: String,
    val sourceScreen: SourceScreen,
    val sourceDescriptionEn: String,
    val sourceDescriptionTa: String,
    val targetArea: PostingTargetArea,
    val targetColumn: ScheduleColumn? = null,
    val headId: String? = null,
    val amount: Money,
    val sign: Int, // +1 or -1
    val bankHeadId: String? = null,
) {
    val signedAmount: Money get() = if (sign >= 0) amount else -amount
}

@Serializable
enum class CheckStatus {
    PASS,
    FAIL,
    WARNING,
}

@Serializable
data class ValidationCheckItem(
    val checkId: String,
    val titleKey: String,
    val status: CheckStatus,
    val isBlocking: Boolean,
    val difference: Money = Money.ZERO,
    val targetScreen: SourceScreen,
    val targetHeadId: String? = null,
    val targetHeadNameEn: String? = null,
    val targetHeadNameTa: String? = null,
    val messageEn: String,
    val messageTa: String,
    val requiresConfirmation: Boolean = false,
)

@Serializable
data class CheckReport(
    val items: List<ValidationCheckItem>,
) {
    val hasBlockingFailures: Boolean
        get() = items.any { it.isBlocking && it.status == CheckStatus.FAIL }

    val hasWarnings: Boolean
        get() = items.any { it.status == CheckStatus.WARNING }

    val canExportFinalReport: Boolean
        get() = !hasBlockingFailures
}

@Serializable
data class StatementLineResult(
    val lineKey: String,
    val labelEn: String,
    val labelTa: String,
    val currentAmount: Money,
    val priorAmount: Money,
    val headId: String? = null,
    val tracePostingLineIds: List<String> = emptyList(),
)

@Serializable
data class ScheduleRowResult(
    val slNo: Int,
    val lfNumber: String,
    val headId: String,
    val labelEn: String,
    val labelTa: String,
    val colA: Money = Money.ZERO,
    val colB: Money = Money.ZERO,
    val colAPlusB: Money = Money.ZERO,
    val colC: Money = Money.ZERO,
    val closingOrTotal: Money = Money.ZERO,
    val sch6HeadType: Sch6HeadType? = null,
    val tracePostingLineIds: List<String> = emptyList(),
)

@Serializable
data class ScheduleResult(
    val scheduleId: ScheduleId,
    val rows: List<ScheduleRowResult>,
    val totalA: Money,
    val totalB: Money,
    val totalAPlusB: Money,
    val totalC: Money,
    val totalClosingOrTotal: Money,
)

@Serializable
data class UnionReconciliationResult(
    val lastYearOb: Money,
    val lastYearDeductions: Money,
    val lastYearAdditions: Money,
    val netLastYearReceivableA: Money,
    val currentYearUnionSales: Money,
    val currentYearDeductions: Money,
    val currentYearAdditions: Money,
    val netCurrentYearReceivableB: Money,
    val pendingDueGross: Money,
    val pendingDeductions: Money,
    val pendingAdditions: Money,
    val netPendingDueC: Money,
    val calculatedUnionReceipt: Money,
    val bankEnteredUnionReceipt: Money,
    val receiptDifference: Money,
    val netSettledDeductions: Money,
    val netSettledAdditions: Money,
    val grossUnionDueCleared: Money,
)

@Serializable
data class AuditResult(
    val postingLines: List<PostingLine>,
    val schedules: Map<ScheduleId, ScheduleResult>,
    val rcReceipts: List<StatementLineResult>,
    val rcCharges: List<StatementLineResult>,
    val rcReceiptsTotal: Money,
    val rcChargesTotal: Money,
    val tradingExpenditure: List<StatementLineResult>,
    val tradingIncome: List<StatementLineResult>,
    val tradingTotal: Money,
    val grossProfit: Money,
    val grossLoss: Money,
    val plExpenditure: List<StatementLineResult>,
    val plIncome: List<StatementLineResult>,
    val plTotal: Money,
    val netProfit: Money,
    val netLoss: Money,
    val bsLiabilities: List<StatementLineResult>,
    val bsAssets: List<StatementLineResult>,
    val bsLiabilitiesTotal: Money,
    val bsAssetsTotal: Money,
    val dayBookCashOb: Money,
    val dayBookReceiptsTotal: Money,
    val dayBookPaymentsTotal: Money,
    val dayBookCashCb: Money,
    val bankOb: Money,
    val bankDebitsTotal: Money,
    val bankCreditsTotal: Money,
    val bankCb: Money,
    val bankAccounts: List<BankAccountSummary> = emptyList(),
    val unionReconciliation: UnionReconciliationResult,
    val unionPaymentDifferencePosted: Money = Money.ZERO,
    val checkReport: CheckReport,
)

