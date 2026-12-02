package com.mpcs.audit.core.usecases

import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.usecases.port.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Pure in-memory implementation of [AuditStoragePort] for [AuditRulesContractTest].
 */
class FakeAuditStorage : AuditStoragePort {

    private val societiesFlow = MutableStateFlow<Map<String, Society>>(emptyMap())
    private val headsMap = mutableMapOf<String, Head>()
    private val yearsMap = mutableMapOf<String, AuditYear>()
    private val yearsFlow = MutableStateFlow<Map<String, AuditYear>>(emptyMap())
    private val openingBalances = mutableListOf<OpeningBalance>()
    private val priorLines = mutableListOf<PriorYearStatementLine>()
    private val milkPurchases = mutableListOf<MilkPurchase>()
    private val milkSales = mutableListOf<MilkSale>()
    private val dayBookEntries = mutableListOf<DayBookEntry>()
    private val bankEntries = mutableListOf<BankEntry>()
    private val unionLines = mutableListOf<UnionLine>()
    private val scheduleInputs = mutableListOf<ScheduleInput>()
    private val schedule6Rows = mutableListOf<Schedule6Row>()
    private val stockItems = mutableListOf<StockItem>()
    private val fixedDeposits = mutableListOf<FixedDeposit>()
    private val manualAdjustments = mutableMapOf<String, ManualAdjustments>()
    private val confirmations = mutableListOf<ValidationConfirmation>()
    private var settings: AppSettings? = null
    private var pinHash: String? = null

    override fun observeSocieties(): Flow<List<Society>> =
        societiesFlow.map { it.values.toList() }

    override suspend fun getSociety(id: String): Society? = societiesFlow.value[id]

    override suspend fun saveSociety(society: Society) {
        societiesFlow.update { it + (society.id to society) }
    }

    override suspend fun insertSociety(society: Society) {
        val normalised = society.code.uppercase().trim()
        if (societiesFlow.value.values.any { it.code.uppercase().trim() == normalised && it.id != society.id })
            throw DuplicateSocietyCodeException(society.code)
        saveSociety(society)
    }

    override suspend fun deleteSociety(id: String) {
        societiesFlow.update { it - id }
        headsMap.entries.removeIf { it.value.societyId == id }
        yearsMap.entries.removeIf { it.value.societyId == id }
        yearsFlow.update { m -> m.filterValues { it.societyId != id } }
    }

    override fun observeHeads(societyId: String): Flow<List<Head>> =
        societiesFlow.map { _ -> headsMap.values.filter { it.societyId == societyId } }

    override suspend fun getHeads(societyId: String): List<Head> =
        headsMap.values.filter { it.societyId == societyId }

    override suspend fun saveHead(head: Head) { headsMap[head.id] = head }
    override suspend fun deleteHead(headId: String) { headsMap.remove(headId) }
    override suspend fun deleteAllHeads(societyId: String) {
        headsMap.entries.removeIf { it.value.societyId == societyId }
    }
    override suspend fun ensureSystemHeads(societyId: String) {}

    override fun observeYears(societyId: String): Flow<List<AuditYear>> =
        yearsFlow.map { it.values.filter { y -> y.societyId == societyId } }

    override suspend fun getYear(yearId: String): AuditYear? = yearsMap[yearId]

    override suspend fun getYears(societyId: String): List<AuditYear> =
        yearsMap.values.filter { it.societyId == societyId }

    override suspend fun insertYear(year: AuditYear) {
        val clash = yearsMap.values.any { it.societyId == year.societyId && it.label == year.label && it.id != year.id }
        if (clash) throw DuplicateAuditYearException(year.label)
        yearsMap[year.id] = year
        yearsFlow.update { it + (year.id to year) }
    }

    override suspend fun updateYear(year: AuditYear) {
        yearsMap[year.id] = year
        yearsFlow.update { it + (year.id to year) }
    }

    override suspend fun deleteYear(yearId: String) {
        yearsMap.remove(yearId)
        yearsFlow.update { it - yearId }
    }

    override suspend fun getAuditInput(yearId: String): AuditInput? {
        val year = yearsMap[yearId] ?: return null
        val society = societiesFlow.value[year.societyId] ?: return null
        return buildInput(year, society)
    }

    override fun observeAuditInput(yearId: String): Flow<AuditInput?> =
        yearsFlow.map { _ ->
            val year = yearsMap[yearId] ?: return@map null
            val society = societiesFlow.value[year.societyId] ?: return@map null
            buildInput(year, society)
        }

    private fun buildInput(year: AuditYear, society: Society) = AuditInput(
        society = society,
        year = year,
        heads = headsMap.values.filter { it.societyId == society.id },
        scheduleRowConfigs = emptyList(),
        openingBalances = openingBalances.filter { it.yearId == year.id },
        priorYearStatements = priorLines.filter { it.yearId == year.id },
        milkPurchases = milkPurchases.filter { it.yearId == year.id },
        milkSales = milkSales.filter { it.yearId == year.id },
        dayBookEntries = dayBookEntries.filter { it.yearId == year.id },
        bankEntries = bankEntries.filter { it.yearId == year.id },
        unionPendingDue = Money.ZERO,
        unionLines = unionLines.filter { it.yearId == year.id },
        scheduleInputs = scheduleInputs.filter { it.yearId == year.id },
        schedule6Rows = schedule6Rows.filter { it.yearId == year.id },
        stockItems = stockItems.filter { it.yearId == year.id },
        fixedDeposits = fixedDeposits.filter { it.yearId == year.id },
        manualAdjustments = manualAdjustments[year.id] ?: ManualAdjustments(yearId = year.id),
        confirmations = confirmations.filter { it.yearId == year.id },
    )

    override suspend fun saveMilkPurchase(yearId: String, purchase: MilkPurchase) {
        milkPurchases.removeIf { it.yearId == yearId && it.id == purchase.id }
        milkPurchases += purchase.copy(yearId = yearId)
    }

    override suspend fun deleteMilkPurchase(purchaseId: String) {
        milkPurchases.removeIf { it.id == purchaseId }
    }

    override suspend fun saveMilkSale(yearId: String, sale: MilkSale) {
        milkSales.removeIf { it.yearId == yearId && it.id == sale.id }
        milkSales += sale.copy(yearId = yearId)
    }

    override suspend fun deleteMilkSale(saleId: String) {
        milkSales.removeIf { it.id == saleId }
    }

    override suspend fun saveDayBookEntry(yearId: String, entry: DayBookEntry) {
        dayBookEntries.removeIf { it.id == entry.id }
        dayBookEntries += entry.copy(yearId = yearId)
    }

    override suspend fun deleteDayBookEntry(entryId: String) {
        dayBookEntries.removeIf { it.id == entryId }
    }

    override suspend fun saveBankEntry(yearId: String, entry: BankEntry) {
        bankEntries.removeIf { it.id == entry.id }
        bankEntries += entry.copy(yearId = yearId)
    }

    override suspend fun deleteBankEntry(entryId: String) {
        bankEntries.removeIf { it.id == entryId }
    }

    override suspend fun saveUnionLine(yearId: String, line: UnionLine) {
        unionLines.removeIf { it.yearId == yearId && it.id == line.id }
        unionLines += line.copy(yearId = yearId)
    }

    override suspend fun deleteUnionLine(lineId: String) {
        unionLines.removeIf { it.id == lineId }
    }

    override suspend fun saveUnionConfig(yearId: String, config: Map<String, String>) {}

    override suspend fun saveScheduleInput(yearId: String, input: ScheduleInput) {
        scheduleInputs.removeIf { it.yearId == yearId && it.id == input.id }
        scheduleInputs += input.copy(yearId = yearId)
    }

    override suspend fun saveSchedule6Row(yearId: String, row: Schedule6Row) {
        schedule6Rows.removeIf { it.id == row.id }
        schedule6Rows += row.copy(yearId = yearId)
    }

    override suspend fun deleteSchedule6Row(rowId: String) {
        schedule6Rows.removeIf { it.id == rowId }
    }

    override suspend fun saveStockItem(yearId: String, item: StockItem) {
        stockItems.removeIf { it.id == item.id }
        stockItems += item.copy(yearId = yearId)
    }

    override suspend fun deleteStockItem(itemId: String) {
        stockItems.removeIf { it.id == itemId }
    }

    override suspend fun saveFixedDeposit(yearId: String, fd: FixedDeposit) {
        fixedDeposits.removeIf { it.id == fd.id }
        fixedDeposits += fd.copy(yearId = yearId)
    }

    override suspend fun deleteFixedDeposit(fdId: String) {
        fixedDeposits.removeIf { it.id == fdId }
    }

    override suspend fun saveManualAdjustments(yearId: String, adj: ManualAdjustments) {
        manualAdjustments[yearId] = adj.copy(yearId = yearId)
    }

    override suspend fun saveOpeningBalance(yearId: String, ob: OpeningBalance) {
        openingBalances.removeIf { it.yearId == yearId && it.id == ob.id }
        openingBalances += ob.copy(yearId = yearId)
    }

    override suspend fun savePriorYearLine(yearId: String, line: PriorYearStatementLine) {
        priorLines.removeIf { it.yearId == yearId && it.id == line.id }
        priorLines += line.copy(yearId = yearId)
    }

    override suspend fun deleteOpeningBalance(headId: String, yearId: String) {
        openingBalances.removeIf { it.headId == headId && it.yearId == yearId }
    }

    override suspend fun deleteOpeningBalanceById(obId: String) {
        openingBalances.removeIf { it.id == obId }
    }

    override suspend fun saveConfirmation(yearId: String, conf: ValidationConfirmation) {
        confirmations.removeIf { it.yearId == yearId && it.id == conf.id }
        confirmations += conf.copy(yearId = yearId)
    }

    override fun observeSettings(defaultLanguage: AppLanguage): Flow<AppSettings> =
        societiesFlow.map { _ -> settings ?: AppSettings(appLanguage = defaultLanguage) }

    override suspend fun getOrCreateSettings(defaultLanguage: AppLanguage): AppSettings {
        return settings ?: AppSettings(appLanguage = defaultLanguage).also { settings = it }
    }

    override suspend fun saveSettings(s: AppSettings) { settings = s }

    override suspend fun hasPinConfigured(): Boolean = !pinHash.isNullOrBlank()
    override fun observeHasPinConfigured(): Flow<Boolean> = societiesFlow.map { hasPinConfigured() }
    override suspend fun setAppPin(pin: String) { pinHash = pin.reversed() }
    override suspend fun verifyAppPin(pin: String): Boolean = pinHash == pin.reversed()
    override suspend fun clearAppPin() { pinHash = null }

    override suspend fun exportMsar(destPath: String, password: String?): Result<Unit> = Result.success(Unit)
    override suspend fun importMsar(srcPath: String, password: String?): Result<Unit> = Result.success(Unit)
    override suspend fun checkIntegrity(): Boolean = true
}

class FakeStorageContractTest : AuditRulesContractTest() {
    override fun makeStorage(): AuditStoragePort = FakeAuditStorage()
}
