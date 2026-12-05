package com.mpcs.audit.core.export

import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.ScheduleId
import java.io.File

enum class ExportFormat {
    PDF,
    XLSX,
}

enum class ExportMode {
    DRAFT,
    FINAL,
}

sealed interface ExportScope {
    val fileSlug: String

    data object FullBundle : ExportScope {
        override val fileSlug: String = "full"
    }

    data object ReceiptsAndCharges : ExportScope {
        override val fileSlug: String = "rc"
    }

    data object TradingAccount : ExportScope {
        override val fileSlug: String = "trading"
    }

    data object ProfitAndLoss : ExportScope {
        override val fileSlug: String = "pl"
    }

    data object BalanceSheet : ExportScope {
        override val fileSlug: String = "bs"
    }

    data object UnionSheet : ExportScope {
        override val fileSlug: String = "union"
    }

    data class Schedule(val scheduleId: ScheduleId) : ExportScope {
        override val fileSlug: String = "sch_${scheduleId.scheduleNumber()}"
    }
}

val AUDIT_SCHEDULE_IDS: List<ScheduleId> = listOf(
    ScheduleId.SCH_1_TRADING_EXPENSES,
    ScheduleId.SCH_2_EC_EXPENSES,
    ScheduleId.SCH_3_MISC_INCOME,
    ScheduleId.SCH_4_SUNDRY_CREDITORS,
    ScheduleId.SCH_5_SUNDRY_DEBTORS,
    ScheduleId.SCH_6_NET_PROFIT_SHARE,
    ScheduleId.SCH_7_RESERVES_FUNDS,
    ScheduleId.SCH_8_FIXED_DEPOSITS,
    ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
)

fun ScheduleId.scheduleNumber(): Int = when (this) {
    ScheduleId.SCH_1_TRADING_EXPENSES -> 1
    ScheduleId.SCH_2_EC_EXPENSES -> 2
    ScheduleId.SCH_3_MISC_INCOME -> 3
    ScheduleId.SCH_4_SUNDRY_CREDITORS -> 4
    ScheduleId.SCH_5_SUNDRY_DEBTORS -> 5
    ScheduleId.SCH_6_NET_PROFIT_SHARE -> 6
    ScheduleId.SCH_7_RESERVES_FUNDS -> 7
    ScheduleId.SCH_8_FIXED_DEPOSITS -> 8
    ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> 9
    else -> 0
}

data class ReportExportRequest(
    val input: AuditInput,
    val result: AuditResult,
    val reportLanguage: AppLanguage = AppLanguage.BILINGUAL,
    val settings: AppSettings = AppSettings(),
    val allowDraftWhenFailingChecks: Boolean = false,
    val scope: ExportScope = ExportScope.FullBundle,
) {
    fun resolveModeOrThrow(): ExportMode {
        return if (result.checkReport.canExportFinalReport) {
            ExportMode.FINAL
        } else {
            if (!allowDraftWhenFailingChecks) {
                throw ExportBlockedException(
                    "Final audit report export is blocked while ${result.checkReport.items.count { it.isBlocking && it.status.name == "FAIL" }} blocking check(s) fail.",
                )
            }
            ExportMode.DRAFT
        }
    }
}

class ExportBlockedException(message: String) : IllegalStateException(message)

data class RenderedPdfPageSnapshot(
    val pageNumber: Int,
    val repeatedHeaderCount: Int,
    val hasWatermark: Boolean,
    val lines: List<String>,
)

data class ExportedReportFile(
    val file: File,
    val format: ExportFormat,
    val mode: ExportMode,
    val language: AppLanguage,
    val pageCount: Int,
    val sizeBytes: Long,
    val pdfPages: List<RenderedPdfPageSnapshot> = emptyList(),
)

