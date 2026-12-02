package com.mpcs.audit.core.data.repo

import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.db.UnionCalcConfigEntity
import com.mpcs.audit.core.data.mapper.toDomain
import com.mpcs.audit.core.data.mapper.toEntity
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.usecases.port.AuditStoragePort
import com.mpcs.audit.core.usecases.port.DuplicateAuditYearException as PortDuplicateAuditYearException
import com.mpcs.audit.core.usecases.port.DuplicateSocietyCodeException as PortDuplicateSocietyCodeException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Room-backed implementation of [AuditStoragePort] for Android.
 * Wraps [AuditDatabase] + [AuditRepository] without changing existing Android repository behaviour.
 */
class RoomAuditStorage(
    private val db: AuditDatabase,
    private val repository: AuditRepository,
) : AuditStoragePort {

    private val societyDao = db.societyDao()
    private val yearDao = db.auditYearDao()
    private val headDao = db.headDao()
    private val dataDao = db.auditYearDataDao()

    override fun observeSocieties(): Flow<List<Society>> = repository.observeSocieties()

    override suspend fun getSociety(id: String): Society? = repository.getSociety(id)

    override suspend fun saveSociety(society: Society) {
        val existing = societyDao.getById(society.id)
        if (existing == null) {
            societyDao.insert(society.toEntity())
        } else {
            societyDao.update(society.toEntity())
        }
    }

    override suspend fun insertSociety(society: Society) {
        val normalized = society.code.trim().uppercase()
        val clash = societyDao.getByNormalizedCode(normalized)
        if (clash != null && clash.id != society.id) {
            throw PortDuplicateSocietyCodeException(society.code)
        }
        saveSociety(society)
    }

    override suspend fun deleteSociety(id: String) {
        societyDao.deleteById(id)
    }

    override fun observeHeads(societyId: String): Flow<List<Head>> =
        headDao.observeForSociety(societyId).map { list -> list.map { it.toDomain() } }

    override suspend fun getHeads(societyId: String): List<Head> =
        headDao.getForSociety(societyId).map { it.toDomain() }

    override suspend fun saveHead(head: Head) {
        val existing = headDao.getById(head.id)
        if (existing == null) headDao.insert(head.toEntity()) else headDao.update(head.toEntity())
    }

    override suspend fun deleteHead(headId: String) {
        headDao.deleteById(headId)
    }

    override suspend fun deleteAllHeads(societyId: String) {
        headDao.getForSociety(societyId).forEach { headDao.deleteById(it.id) }
    }

    override suspend fun ensureSystemHeads(societyId: String) {
        val seeds = SystemHeadSeeds.createForSociety(societyId).map { it.toEntity() }
        headDao.insertAllIgnore(seeds)
    }

    override fun observeYears(societyId: String): Flow<List<AuditYear>> =
        repository.observeYearsForSociety(societyId)

    override suspend fun getYear(yearId: String): AuditYear? =
        yearDao.getById(yearId)?.toDomain()

    override suspend fun getYears(societyId: String): List<AuditYear> =
        yearDao.getForSociety(societyId).map { it.toDomain() }

    override suspend fun insertYear(year: AuditYear) {
        val clash = yearDao.getBySocietyAndLabel(year.societyId, year.label)
        if (clash != null && clash.id != year.id) {
            throw PortDuplicateAuditYearException(year.label)
        }
        yearDao.insert(year.toEntity())
    }

    override suspend fun updateYear(year: AuditYear) {
        yearDao.update(year.toEntity())
    }

    override suspend fun deleteYear(yearId: String) {
        yearDao.deleteById(yearId)
    }

    override suspend fun getAuditInput(yearId: String): AuditInput? =
        runCatching { repository.loadAuditInput(yearId) }.getOrNull()

    override fun observeAuditInput(yearId: String): Flow<AuditInput?> =
        yearDao.observeById(yearId).map { entity ->
            entity?.let { runCatching { repository.loadAuditInput(it.id) }.getOrNull() }
        }

    override suspend fun saveMilkPurchase(yearId: String, purchase: MilkPurchase) {
        dataDao.upsertMilkPurchases(listOf(purchase.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteMilkPurchase(purchaseId: String) {
        dataDao.deleteMilkPurchaseById(purchaseId)
    }

    override suspend fun saveMilkSale(yearId: String, sale: MilkSale) {
        dataDao.upsertMilkSales(listOf(sale.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteMilkSale(saleId: String) {
        dataDao.deleteMilkSaleById(saleId)
    }

    override suspend fun saveDayBookEntry(yearId: String, entry: DayBookEntry) {
        dataDao.upsertDayBookEntries(listOf(entry.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteDayBookEntry(entryId: String) {
        dataDao.deleteDayBookEntryById(entryId)
    }

    override suspend fun saveBankEntry(yearId: String, entry: BankEntry) {
        dataDao.upsertBankEntries(listOf(entry.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteBankEntry(entryId: String) {
        dataDao.deleteBankEntryById(entryId)
    }

    override suspend fun saveUnionLine(yearId: String, line: UnionLine) {
        dataDao.upsertUnionLines(listOf(line.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteUnionLine(lineId: String) {
        dataDao.deleteUnionLineById(lineId)
    }

    override suspend fun saveUnionConfig(yearId: String, config: Map<String, String>) {
        val due = config["unionPendingDuePaise"]?.toLongOrNull() ?: 0L
        dataDao.upsertUnionCalcConfig(UnionCalcConfigEntity(yearId = yearId, pendingDuePaise = due))
    }

    override suspend fun saveScheduleInput(yearId: String, input: ScheduleInput) {
        dataDao.upsertScheduleInputs(listOf(input.copy(yearId = yearId).toEntity()))
    }

    override suspend fun saveSchedule6Row(yearId: String, row: Schedule6Row) {
        dataDao.upsertSchedule6Rows(listOf(row.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteSchedule6Row(rowId: String) {
        dataDao.deleteSchedule6RowById(rowId)
    }

    override suspend fun saveStockItem(yearId: String, item: StockItem) {
        dataDao.upsertStockItems(listOf(item.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteStockItem(itemId: String) {
        dataDao.deleteStockItemById(itemId)
    }

    override suspend fun saveFixedDeposit(yearId: String, fd: FixedDeposit) {
        dataDao.upsertFixedDeposits(listOf(fd.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteFixedDeposit(fdId: String) {
        dataDao.deleteFixedDepositById(fdId)
    }

    override suspend fun saveManualAdjustments(yearId: String, adj: ManualAdjustments) {
        dataDao.upsertManualAdjustments(adj.copy(yearId = yearId).toEntity())
    }

    override suspend fun saveOpeningBalance(yearId: String, ob: OpeningBalance) {
        dataDao.upsertOpeningBalances(listOf(ob.copy(yearId = yearId).toEntity()))
    }

    override suspend fun savePriorYearLine(yearId: String, line: PriorYearStatementLine) {
        dataDao.upsertPriorYearStatements(listOf(line.copy(yearId = yearId).toEntity()))
    }

    override suspend fun deleteOpeningBalance(headId: String, yearId: String) {
        dataDao.getOpeningBalances(yearId)
            .filter { it.headId == headId }
            .forEach { dataDao.deleteOpeningBalanceById(it.id) }
    }

    override suspend fun deleteOpeningBalanceById(obId: String) {
        dataDao.deleteOpeningBalanceById(obId)
    }

    override suspend fun saveConfirmation(yearId: String, conf: ValidationConfirmation) {
        dataDao.upsertConfirmations(listOf(conf.copy(yearId = yearId).toEntity()))
    }

    override fun observeSettings(defaultLanguage: AppLanguage): Flow<AppSettings> =
        repository.observeSettings(defaultLanguage)

    override suspend fun getOrCreateSettings(defaultLanguage: AppLanguage): AppSettings =
        repository.getOrCreateSettings(defaultLanguage)

    override suspend fun saveSettings(settings: AppSettings) {
        repository.updateSettings { settings }
    }

    override suspend fun hasPinConfigured(): Boolean = repository.hasPinConfigured()
    override fun observeHasPinConfigured(): Flow<Boolean> = repository.observeHasPinConfigured()
    override suspend fun setAppPin(pin: String) = repository.setAppPin(pin)
    override suspend fun verifyAppPin(pin: String): Boolean = repository.verifyAppPin(pin)
    override suspend fun clearAppPin() = repository.clearAppPin()

    override suspend fun exportMsar(destPath: String, password: String?): Result<Unit> =
        Result.failure(UnsupportedOperationException("Use MsarBackupManager on Android"))

    override suspend fun importMsar(srcPath: String, password: String?): Result<Unit> =
        Result.failure(UnsupportedOperationException("Use MsarBackupManager on Android"))

    override suspend fun checkIntegrity(): Boolean =
        db.openHelper.readableDatabase.query("PRAGMA integrity_check").use { c ->
            c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
        }
}
