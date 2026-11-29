package com.mpcs.audit.core.model.domain

import com.mpcs.audit.core.model.types.Money
import kotlinx.serialization.Serializable

/**
 * Immutable snapshot of all user entries for one society-year passed into the pure-Kotlin engine.
 */
@Serializable
data class AuditInput(
    val society: Society,
    val year: AuditYear,
    val heads: List<Head>,
    val scheduleRowConfigs: List<ScheduleRowConfig>,
    val openingBalances: List<OpeningBalance>,
    val priorYearStatements: List<PriorYearStatementLine>,
    val milkPurchases: List<MilkPurchase>,
    val milkSales: List<MilkSale>,
    val dayBookEntries: List<DayBookEntry>,
    val bankEntries: List<BankEntry>,
    val unionPendingDue: Money,
    val unionLines: List<UnionLine>,
    val scheduleInputs: List<ScheduleInput>,
    val schedule6Rows: List<Schedule6Row>,
    val stockItems: List<StockItem>,
    val fixedDeposits: List<FixedDeposit>,
    val manualAdjustments: ManualAdjustments,
    val confirmations: List<ValidationConfirmation>,
)

/**
 * Portable `.msar` zipped-JSON interchange bundle (Section 3A.9 & Section 5).
 * Stores all bilingual fields, ISO dates, integer paise, and assumptions so import/export is
 * completely independent of device locale.
 */
@Serializable
data class PortableAuditBundle(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtIso: String,
    val appLanguageTag: String,
    val reportLanguageTag: String,
    val input: AuditInput,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val ARCHIVE_JSON_ENTRY = "audit_bundle.json"
        const val ARCHIVE_MANIFEST_ENTRY = "manifest.json"
    }
}

