package com.mpcs.audit.core.usecases.port

import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.flow.Flow

/**
 * Platform-agnostic storage contract.
 *
 * Room (Android) and SQLite-JDBC (Desktop) each provide one implementation.
 * The same [AuditRulesContractTest] runs against both via
 * `AuditRulesEngine` which only depends on this interface.
 *
 * All suspend functions execute on the caller's dispatcher.
 * Flow emissions happen on whatever dispatcher the implementation prefers.
 */
interface AuditStoragePort {

    // ── Societies ────────────────────────────────────────────────────────────

    fun observeSocieties(): Flow<List<Society>>
    suspend fun getSociety(id: String): Society?
    suspend fun saveSociety(society: Society)
    /** Throws [DuplicateSocietyCodeException] if normalised code clashes. */
    suspend fun insertSociety(society: Society)
    suspend fun deleteSociety(id: String)

    // ── Heads ────────────────────────────────────────────────────────────────

    fun observeHeads(societyId: String): Flow<List<Head>>
    suspend fun getHeads(societyId: String): List<Head>
    suspend fun saveHead(head: Head)
    suspend fun deleteHead(headId: String)
    suspend fun deleteAllHeads(societyId: String)
    suspend fun ensureSystemHeads(societyId: String)

    // ── Audit Years ──────────────────────────────────────────────────────────

    fun observeYears(societyId: String): Flow<List<AuditYear>>
    suspend fun getYear(yearId: String): AuditYear?
    suspend fun getYears(societyId: String): List<AuditYear>
    /** Throws [DuplicateAuditYearException] on label clash. */
    suspend fun insertYear(year: AuditYear)
    suspend fun updateYear(year: AuditYear)
    suspend fun deleteYear(yearId: String)

    // ── AuditInput (all data for one year) ──────────────────────────────────

    suspend fun getAuditInput(yearId: String): AuditInput?
    fun observeAuditInput(yearId: String): Flow<AuditInput?>

    // ── Milk ─────────────────────────────────────────────────────────────────

    suspend fun saveMilkPurchase(yearId: String, purchase: MilkPurchase)
    suspend fun deleteMilkPurchase(purchaseId: String)
    suspend fun saveMilkSale(yearId: String, sale: MilkSale)
    suspend fun deleteMilkSale(saleId: String)

    // ── Day Book ─────────────────────────────────────────────────────────────

    suspend fun saveDayBookEntry(yearId: String, entry: DayBookEntry)
    suspend fun deleteDayBookEntry(entryId: String)

    // ── Bank ─────────────────────────────────────────────────────────────────

    suspend fun saveBankEntry(yearId: String, entry: BankEntry)
    suspend fun deleteBankEntry(entryId: String)

    // ── Union ────────────────────────────────────────────────────────────────

    suspend fun saveUnionLine(yearId: String, line: UnionLine)
    suspend fun deleteUnionLine(lineId: String)
    suspend fun saveUnionConfig(yearId: String, config: Map<String, String>)

    // ── Schedules ────────────────────────────────────────────────────────────

    suspend fun saveScheduleInput(yearId: String, input: ScheduleInput)
    suspend fun saveSchedule6Row(yearId: String, row: Schedule6Row)
    suspend fun deleteSchedule6Row(rowId: String)

    // ── Stock & Manual ───────────────────────────────────────────────────────

    suspend fun saveStockItem(yearId: String, item: StockItem)
    suspend fun deleteStockItem(itemId: String)
    suspend fun saveFixedDeposit(yearId: String, fd: FixedDeposit)
    suspend fun deleteFixedDeposit(fdId: String)
    suspend fun saveManualAdjustments(yearId: String, adj: ManualAdjustments)

    // ── Opening Balances ─────────────────────────────────────────────────────

    suspend fun saveOpeningBalance(yearId: String, ob: OpeningBalance)
    suspend fun savePriorYearLine(yearId: String, line: PriorYearStatementLine)
    suspend fun deleteOpeningBalance(headId: String, yearId: String)
    suspend fun deleteOpeningBalanceById(obId: String)

    // ── Validation Confirmations ─────────────────────────────────────────────

    suspend fun saveConfirmation(yearId: String, conf: ValidationConfirmation)

    // ── Settings ─────────────────────────────────────────────────────────────

    fun observeSettings(defaultLanguage: AppLanguage): Flow<AppSettings>
    suspend fun getOrCreateSettings(defaultLanguage: AppLanguage): AppSettings
    suspend fun saveSettings(settings: AppSettings)

    // ── App Lock ─────────────────────────────────────────────────────────────

    suspend fun hasPinConfigured(): Boolean
    fun observeHasPinConfigured(): Flow<Boolean>
    suspend fun setAppPin(pin: String)
    suspend fun verifyAppPin(pin: String): Boolean
    suspend fun clearAppPin()

    // ── Backup ───────────────────────────────────────────────────────────────

    suspend fun exportMsar(destPath: String, password: String?): Result<Unit>
    suspend fun importMsar(srcPath: String, password: String?): Result<Unit>

    // ── Integrity ────────────────────────────────────────────────────────────

    suspend fun checkIntegrity(): Boolean
}

// ── Domain exceptions (platform-agnostic) ────────────────────────────────────

class DuplicateSocietyCodeException(val code: String) :
    IllegalArgumentException("Duplicate society code: $code")

class DuplicateAuditYearException(val label: String) :
    IllegalArgumentException("Duplicate audit year: $label")

class YearLockedException(val label: String) :
    IllegalStateException("Audit year $label is closed and locked")

class ReopenBlockedByClosedSuccessorException(val yearLabel: String, val successorLabel: String) :
    IllegalStateException("Cannot reopen $yearLabel because successor $successorLabel is closed.")

class HeadInUseException(val headNameEn: String, val dependants: List<String>) :
    IllegalStateException("Head '$headNameEn' is referenced by: ${dependants.joinToString()}")

