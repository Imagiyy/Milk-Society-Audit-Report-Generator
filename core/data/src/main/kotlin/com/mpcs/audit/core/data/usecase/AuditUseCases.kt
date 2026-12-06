package com.mpcs.audit.core.data.usecase

import android.os.Trace
import androidx.room.withTransaction
import com.mpcs.audit.core.data.backup.MsarBackupManager
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.db.HeadMappingAliasEntity
import com.mpcs.audit.core.data.db.UnionCalcConfigEntity
import com.mpcs.audit.core.data.mapper.toDomain
import com.mpcs.audit.core.data.mapper.toEntity
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.repo.YearLockedException
import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.engine.CheckIds
import com.mpcs.audit.core.engine.PostingRuleTable
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.assumptions.Sch6BaseProfitMode
import com.mpcs.audit.core.model.bilingual.BilingualText
import com.mpcs.audit.core.model.bilingual.HeadSearchMatcher
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.CheckReport
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleInput
import com.mpcs.audit.core.model.domain.ScheduleRowConfig
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.ValidationConfirmation
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class LiveAuditState(
    val input: AuditInput,
    val result: AuditResult,
    val isRecalculating: Boolean,
)

data class UnmatchedOldHead(
    val sourceMatchKey: String,
    val labelEn: String,
    val labelTa: String,
    val targetSchedule: ScheduleId,
    val openingKind: OpeningKind,
    val amount: Money,
)

data class NegativePartyStatus(
    val headId: String,
    val schedule: ScheduleId,
    val labelEn: String,
    val labelTa: String,
    val closingBalance: Money,
    val isConfirmedForCurrentAmount: Boolean,
    val wasInvalidatedByAmountChange: Boolean,
)

class Sch6CapExceededException(
    val excess: Money,
    val cap: Money,
) : IllegalArgumentException("Schedule 6 sum B exceeds Undivided Profit O/B (${cap.paise}) by ${excess.paise}")

data class PriorYearImportSummary(
    val matchedCount: Int,
    val unmatchedOldHeads: List<UnmatchedOldHead>,
)

data class CarryForwardDiffItem(
    val key: String,
    val labelEn: String,
    val labelTa: String,
    val previousAmount: Money,
    val newAmount: Money,
)

data class CloseYearPreview(
    val sourceYear: AuditYear,
    val checkReport: CheckReport,
    val existingTargetYear: AuditYear?,
    val targetLabel: String,
    val targetStartIso: String,
    val targetEndIso: String,
    val isTargetLocked: Boolean,
    val diffs: List<CarryForwardDiffItem>,
) {
    val canClose: Boolean get() = checkReport.canExportFinalReport && !isTargetLocked
    val requiresDiffConfirm: Boolean get() = existingTargetYear != null
}

data class CloseYearResult(
    val closedYear: AuditYear,
    val targetYear: AuditYear,
    val importSummary: PriorYearImportSummary,
    val rollingBackupCreated: Boolean,
)

class CloseYearBlockedException(val checkReport: CheckReport) :
    IllegalStateException("Cannot close audit year while blocking checks fail.")

data class AutoDayBookRow(
    val id: String,
    val sourceScreenLabelEn: String,
    val sourceScreenLabelTa: String,
    val headNameEn: String,
    val headNameTa: String,
    val amount: Money,
    val tracePostingLineIds: List<String>,
    val bankHeadId: String? = null,
)

/**
 * Use-case layer mediating all UI interactions with [AuditEngine] and [AuditDatabase].
 * Feature modules depend strictly on these use-cases and never invoke [AuditEngine] directly.
 */
@Singleton
class AuditWorkspaceUseCases @Inject constructor(
    private val db: AuditDatabase,
    private val repository: AuditRepository,
    private val backupManager: MsarBackupManager?,
) {
    constructor(db: AuditDatabase, repository: AuditRepository) : this(db, repository, null)
    private val yearDao = db.auditYearDao()
    private val societyDao = db.societyDao()
    private val headDao = db.headDao()
    private val dataDao = db.auditYearDataDao()

    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
    private val cacheScope = CoroutineScope(SupervisorJob() + computeDispatcher)
    private val liveAuditCache = ConcurrentHashMap<String, SharedFlow<LiveAuditState>>()

    private val _lastRecomputeElapsedMs = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val lastRecomputeElapsedMs: kotlinx.coroutines.flow.StateFlow<Long> = _lastRecomputeElapsedMs

    fun observeHeads(societyId: String): Flow<List<Head>> =
        headDao.observeForSociety(societyId).map { list -> list.map { it.toDomain() } }

    /**
     * Observes all database tables for [yearId], debounces updates ([debounceMs]), and recomputes
     * [AuditEngine.compute] strictly off the main thread on [computeDispatcher] with system [Trace].
     * Default UI subscriptions share a hot replay-1 pipeline per year so switching between sections
     * is instant without repeating 17 SQLite queries or engine passes.
     */
    fun observeLiveAudit(yearId: String, debounceMs: Long = DEFAULT_DEBOUNCE_MS): Flow<LiveAuditState> {
        if (debounceMs != DEFAULT_DEBOUNCE_MS) {
            return buildLiveAuditFlow(yearId, debounceMs)
        }
        return liveAuditCache.computeIfAbsent(yearId) {
            buildLiveAuditFlow(yearId, debounceMs)
                .shareIn(
                    scope = cacheScope,
                    started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
                    replay = 1,
                )
        }
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun buildLiveAuditFlow(yearId: String, debounceMs: Long): Flow<LiveAuditState> {
        val rawInputFlow = observeRawAuditInput(yearId)
        var lastResult: AuditResult? = null
        return rawInputFlow
            .debounce(debounceMs)
            .distinctUntilChanged()
            .flatMapLatest { input ->
                flow {
                    lastResult?.let { prev ->
                        emit(LiveAuditState(input = input, result = prev, isRecalculating = true))
                    }
                    val computed = withContext(computeDispatcher) {
                        val t0 = System.nanoTime()
                        Trace.beginSection("mpcs:AuditEngine.compute")
                        try {
                            AuditEngine.compute(input)
                        } finally {
                            _lastRecomputeElapsedMs.value = (System.nanoTime() - t0) / 1_000_000L
                            Trace.endSection()
                        }
                    }
                    lastResult = computed
                    emit(LiveAuditState(input = input, result = computed, isRecalculating = false))
                }
            }
            .flowOn(computeDispatcher)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeRawAuditInput(yearId: String): Flow<AuditInput> =
        yearDao.observeById(yearId).flatMapLatest { yearEntity ->
            val year = requireNotNull(yearEntity?.toDomain()) { "AuditYear $yearId not found" }
            val societyFlow = societyDao.observeAll().map { list ->
                requireNotNull(list.firstOrNull { it.id == year.societyId }?.toDomain()) {
                    "Society ${year.societyId} not found"
                }
            }
            val headsFlow = headDao.observeForSociety(year.societyId).map { l -> l.map { it.toDomain() } }

            val partA = combine(
                societyFlow,
                headsFlow,
                dataDao.observeScheduleRowConfigs(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeOpeningBalances(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observePriorYearStatements(yearId).map { l -> l.map { it.toDomain() } },
            ) { soc, heads, configs, openings, priors ->
                PartA(soc, heads, configs, openings, priors)
            }

            val partB = combine(
                dataDao.observeMilkPurchases(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeMilkSales(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeDayBookEntries(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeBankEntries(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeUnionCalcConfig(yearId).map { Money(it?.pendingDuePaise ?: 0L) },
            ) { mps, mss, dbs, bks, pend ->
                PartB(mps, mss, dbs, bks, pend)
            }

            val partC = combine(
                dataDao.observeUnionLines(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeScheduleInputs(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeSchedule6Rows(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeStockItems(yearId).map { l -> l.map { it.toDomain() } },
                dataDao.observeFixedDeposits(yearId).map { l -> l.map { it.toDomain() } },
            ) { uls, sis, s6, stocks, fds ->
                PartC(uls, sis, s6, stocks, fds)
            }

            combine(
                partA,
                partB,
                partC,
                dataDao.observeManualAdjustments(yearId).map { it?.toDomain() ?: ManualAdjustments(yearId) },
                dataDao.observeConfirmations(yearId).map { l -> l.map { it.toDomain() } },
            ) { a, b, c, adj, confs ->
                AuditInput(
                    society = a.society,
                    year = year,
                    heads = a.heads,
                    scheduleRowConfigs = a.configs,
                    openingBalances = a.openings,
                    priorYearStatements = a.priors,
                    milkPurchases = b.mps,
                    milkSales = b.mss,
                    dayBookEntries = b.dbs,
                    bankEntries = b.bks,
                    unionPendingDue = b.unionPending,
                    unionLines = c.uls,
                    scheduleInputs = c.sis,
                    schedule6Rows = c.s6,
                    stockItems = c.stocks,
                    fixedDeposits = c.fds,
                    manualAdjustments = adj,
                    confirmations = confs,
                )
            }
        }

    fun extractAutoDayBookRows(input: AuditInput, result: AuditResult, isReceipt: Boolean): List<AutoDayBookRow> =
        com.mpcs.audit.core.engine.AutoEntryExtractor.extractAutoDayBookRows(input, result, isReceipt).map { r ->
            AutoDayBookRow(
                id = r.id,
                sourceScreenLabelEn = r.sourceScreenLabelEn,
                sourceScreenLabelTa = r.sourceScreenLabelTa,
                headNameEn = r.headNameEn,
                headNameTa = r.headNameTa,
                amount = r.amount,
                tracePostingLineIds = r.tracePostingLineIds,
                bankHeadId = r.bankHeadId,
            )
        }

    fun extractAutoBankRows(
        input: AuditInput,
        result: AuditResult,
        isDebit: Boolean,
        bankHeadId: String? = null,
    ): List<AutoDayBookRow> =
        com.mpcs.audit.core.engine.AutoEntryExtractor.extractAutoBankRows(input, result, isDebit, bankHeadId).map { r ->
            AutoDayBookRow(
                id = r.id,
                sourceScreenLabelEn = r.sourceScreenLabelEn,
                sourceScreenLabelTa = r.sourceScreenLabelTa,
                headNameEn = r.headNameEn,
                headNameTa = r.headNameTa,
                amount = r.amount,
                tracePostingLineIds = r.tracePostingLineIds,
                bankHeadId = r.bankHeadId,
            )
        }

    fun resolveTraces(traceIds: List<String>, result: AuditResult): List<PostingLine> {
        if (traceIds.isEmpty()) return emptyList()
        val idSet = traceIds.toSet()
        return result.postingLines.filter { it.id in idSet }
    }

    private suspend fun requireUnlockedYear(yearId: String) {
        val year = requireNotNull(yearDao.getById(yearId)?.toDomain()) { "Year $yearId not found" }
        if (year.isLocked) throw YearLockedException(year.label)
    }

    // ---- Manual Head Creation ("Others – add manually", Section 3 & 3A.3) ----

    suspend fun createManualHead(
        societyId: String,
        nameEn: String,
        nameTa: String,
        primarySchedule: ScheduleId,
        extraSchedules: List<ScheduleId> = emptyList(),
        retainedOrPayable: Sch6HeadType? = null,
        aliases: List<String> = emptyList(),
    ): Head {
        val cleanEn = BilingualText.normalizeNfc(nameEn).trim()
        val cleanTa = BilingualText.normalizeNfc(nameTa).trim()
        require(cleanEn.isNotEmpty() || cleanTa.isNotEmpty()) { "At least one language name is required" }

        val autoSch7 = if (primarySchedule == ScheduleId.SCH_6_NET_PROFIT_SHARE &&
            retainedOrPayable == Sch6HeadType.RETAINED
        ) {
            listOf(ScheduleId.SCH_7_RESERVES_FUNDS)
        } else {
            emptyList()
        }
        val targetSchedules = (listOf(primarySchedule) + extraSchedules + autoSch7).distinct()
        val conceptGroupId = if (targetSchedules.size > 1) UUID.randomUUID().toString() else null
        val existingHeads = headDao.getForSociety(societyId)

        val createdHeads = targetSchedules.map { schedule ->
            val maxOrder = existingHeads.filter { it.schedule == schedule.name }.maxOfOrNull { it.sortOrder } ?: 0
            Head(
                id = UUID.randomUUID().toString(),
                societyId = societyId,
                systemKey = null,
                conceptGroupId = conceptGroupId,
                nameEn = cleanEn,
                nameTa = cleanTa,
                schedule = schedule,
                kind = defaultKindForSchedule(schedule),
                isSystem = false,
                sortOrder = maxOrder + 1,
                retainedOrPayable = if (schedule == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
                    retainedOrPayable ?: Sch6HeadType.PAYABLE
                } else null,
                matchKey = HeadSearchMatcher.buildCombinedMatchKey(cleanEn, cleanTa),
                aliases = aliases,
                translationMissing = cleanEn.isBlank() || cleanTa.isBlank(),
            )
        }
        db.withTransaction {
            createdHeads.forEach { headDao.insert(it.toEntity()) }
        }
        return createdHeads.first()
    }

    suspend fun resolveOrCreateOtherHead(societyId: String, schedule: ScheduleId, note: String): Head {
        val cleanNote = BilingualText.normalizeNfc(note).trim()
        val targetEn = cleanNote.ifBlank { "Other" }
        val targetTa = cleanNote.ifBlank { "பிற" }
        val existing = headDao.getForSociety(societyId).map { it.toDomain() }
        val matched = existing.firstOrNull { h ->
            h.schedule == schedule && (
                h.nameEn.equals(targetEn, ignoreCase = true) ||
                    h.nameTa.equals(targetTa, ignoreCase = true)
                )
        }
        if (matched != null) return matched
        return createManualHead(
            societyId = societyId,
            nameEn = targetEn,
            nameTa = targetTa,
            primarySchedule = schedule,
        )
    }

    suspend fun deleteHeadSafely(headId: String) = repository.deleteHeadSafely(headId)

    suspend fun createBankAccount(
        societyId: String,
        nameEn: String,
        nameTa: String = nameEn,
    ): Head = createManualHead(
        societyId = societyId,
        nameEn = nameEn,
        nameTa = nameTa.ifBlank { nameEn },
        primarySchedule = ScheduleId.BANK_ACCOUNT,
    )

    // ---- Opening Wizard Use-Cases ----

    suspend fun saveScalarOpeningBalance(
        yearId: String,
        kind: OpeningKind,
        amount: Money,
        note: String = "",
        headId: String? = null,
    ) {
        requireUnlockedYear(yearId)
        require(kind !in scheduleOpeningKinds) { "$kind requires a headId" }
        val cleanNote = note.trim()
        db.withTransaction {
            dataDao.deleteOpeningBalanceByKey(yearId, kind.name, headId)
            if (!amount.isZero || cleanNote.isNotBlank()) {
                dataDao.upsertOpeningBalances(
                    listOf(OpeningBalance(UUID.randomUUID().toString(), yearId, kind, headId, amount, cleanNote).toEntity()),
                )
            }
        }
    }

    suspend fun upsertHeadOpeningBalance(
        id: String?,
        yearId: String,
        kind: OpeningKind,
        headId: String,
        amount: Money,
        note: String = "",
    ) {
        requireUnlockedYear(yearId)
        require(headId.isNotBlank()) { "Mapping headId is required" }
        require(kind in scheduleOpeningKinds || kind in headOptionalOpeningKinds) { "$kind does not take a headId" }
        val row = OpeningBalance(id ?: UUID.randomUUID().toString(), yearId, kind, headId, amount, note.trim())
        db.withTransaction {
            if (id != null) {
                dataDao.upsertOpeningBalances(listOf(row.toEntity()))
            } else {
                dataDao.deleteOpeningBalanceByKey(yearId, kind.name, headId)
                dataDao.upsertOpeningBalances(listOf(row.toEntity()))
            }
        }
    }

    suspend fun deleteOpeningBalance(yearId: String, id: String): OpeningBalance? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getOpeningBalances(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteOpeningBalanceById(id)
        return existing
    }

    suspend fun restoreOpeningBalance(item: OpeningBalance) {
        requireUnlockedYear(item.yearId)
        dataDao.upsertOpeningBalances(listOf(item.toEntity()))
    }

    suspend fun savePriorStatementLine(line: PriorYearStatementLine) {
        requireUnlockedYear(line.yearId)
        dataDao.upsertPriorYearStatements(listOf(line.toEntity()))
    }

    suspend fun deletePriorStatementLine(yearId: String, id: String) {
        requireUnlockedYear(yearId)
        dataDao.deletePriorStatementById(id)
    }

    /**
     * Imports closing Balance Sheet & comparative statements from a prior [AuditYear] into [targetYearId].
     * Matches heads via normalized bilingual keys + saved aliases; returns unmatched heads for manual mapping.
     */
    suspend fun importFromPreviousYear(targetYearId: String, sourceYearId: String): PriorYearImportSummary {
        requireUnlockedYear(targetYearId)
        val sourceInput = repository.loadAuditInput(sourceYearId)
        val sourceResult = withContext(computeDispatcher) { AuditEngine.compute(sourceInput) }
        val targetYear = requireNotNull(yearDao.getById(targetYearId)?.toDomain())
        val targetHeads = headDao.getForSociety(targetYear.societyId).map { it.toDomain() }
        val aliases = dataDao.getHeadMappingAliases(targetYearId).associateBy { it.sourceMatchKey }

        fun findMatchingHead(schedule: ScheduleId, labelEn: String, labelTa: String): Head? {
            val combinedKey = HeadSearchMatcher.buildCombinedMatchKey(labelEn, labelTa)
            val enKey = HeadSearchMatcher.normalizeMatchKey(labelEn)
            val taKey = HeadSearchMatcher.normalizeMatchKey(labelTa)
            aliases[combinedKey]?.let { alias ->
                targetHeads.firstOrNull { it.id == alias.mappedHeadId }?.let { return it }
            }
            return targetHeads.filter { it.schedule == schedule }.firstOrNull { h ->
                h.matchKey == combinedKey ||
                    (enKey.isNotEmpty() && HeadSearchMatcher.normalizeMatchKey(h.nameEn) == enKey) ||
                    (taKey.isNotEmpty() && HeadSearchMatcher.normalizeMatchKey(h.nameTa) == taKey) ||
                    h.aliases.any {
                        val ak = HeadSearchMatcher.normalizeMatchKey(it)
                        ak == enKey || ak == taKey
                    }
            }
        }

        val openingsToSave = mutableListOf<OpeningBalance>()
        val unmatched = mutableListOf<UnmatchedOldHead>()
        var matched = 0

        fun mapAndAddOpening(schedule: ScheduleId, kind: OpeningKind, labelEn: String, labelTa: String, amount: Money) {
            if (amount.isZero) return
            val head = findMatchingHead(schedule, labelEn, labelTa)
            if (head != null) {
                matched++
                openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, kind, head.id, amount))
            } else {
                unmatched.add(
                    UnmatchedOldHead(
                        sourceMatchKey = HeadSearchMatcher.buildCombinedMatchKey(labelEn, labelTa),
                        labelEn = labelEn,
                        labelTa = labelTa,
                        targetSchedule = schedule,
                        openingKind = kind,
                        amount = amount,
                    ),
                )
            }
        }

        // Scalars & multi-bank O/B
        openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.CASH_OB, null, sourceResult.dayBookCashCb))
        if (sourceResult.bankAccounts.size > 1) {
            sourceResult.bankAccounts.forEach { acct ->
                val matchedBankId = targetHeads.firstOrNull { it.id == acct.bankHeadId }?.id
                    ?: targetHeads.firstOrNull { it.systemKey == SystemHeadKeys.BANK_PRIMARY }?.id
                openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.BANK_OB, matchedBankId, acct.closingBalance))
            }
        } else {
            val single = sourceResult.bankAccounts.firstOrNull()
            val singleBankHeadId = if (single != null && !single.bankHeadId.startsWith("__")) {
                targetHeads.firstOrNull { it.id == single.bankHeadId }?.id
            } else null
            openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.BANK_OB, singleBankHeadId, sourceResult.bankCb))
        }
        val scCb = sourceResult.bsLiabilities.firstOrNull { it.lineKey == StatementLineKeys.BS_LIAB_SHARE_CAPITAL }?.currentAmount ?: Money.ZERO
        val faCb = sourceResult.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET }?.currentAmount ?: Money.ZERO
        val furnCb = sourceResult.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_FURNITURES_NET }?.currentAmount ?: Money.ZERO
        val shareInvCb = sourceResult.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_SHARE_INVESTMENTS }?.currentAmount ?: Money.ZERO
        openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.SHARE_CAPITAL_OB, null, scCb))
        openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.FIXED_ASSETS_OB, null, faCb))
        if (!furnCb.isZero) {
            openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.FURNITURES_OB, targetHeads.firstOrNull { it.systemKey == SystemHeadKeys.FURNITURES }?.id, furnCb))
        }
        if (!shareInvCb.isZero) {
            openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.SHARE_INVESTMENT_OB, targetHeads.firstOrNull { it.systemKey == SystemHeadKeys.SHARE_INVESTMENTS }?.id, shareInvCb))
        }

        // Equity with netPriorProfitAndLossOnCarryForward option
        val upEarlier = sourceResult.bsLiabilities.firstOrNull { it.lineKey == StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER }?.currentAmount ?: Money.ZERO
        val netProf = sourceResult.netProfit
        val accLoss = sourceResult.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_ACCUMULATED_LOSS }?.currentAmount ?: Money.ZERO
        val netLoss = sourceResult.netLoss
        if (targetYear.assumptions.netPriorProfitAndLossOnCarryForward) {
            val netEq = (upEarlier + netProf) - (accLoss + netLoss)
            if (netEq >= Money.ZERO) {
                openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.UNDIVIDED_PROFIT_OB, null, netEq))
            } else {
                openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.ACCUMULATED_LOSS_OB, null, -netEq))
            }
        } else {
            if (!(upEarlier + netProf).isZero) {
                openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.UNDIVIDED_PROFIT_OB, null, upEarlier + netProf))
            }
            if (!(accLoss + netLoss).isZero) {
                openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.ACCUMULATED_LOSS_OB, null, accLoss + netLoss))
            }
        }

        if (targetYear.assumptions.carryForwardExtendedBsItems) {
            val provCb = sourceResult.bsLiabilities.firstOrNull { it.lineKey == StatementLineKeys.BS_LIAB_PROVISIONS }?.currentAmount ?: Money.ZERO
            val othLiabCb = sourceResult.bsLiabilities.firstOrNull { it.lineKey == StatementLineKeys.BS_LIAB_OTHER_LIABILITIES }?.currentAmount ?: Money.ZERO
            if (!provCb.isZero) openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.PROVISIONS_OB, null, provCb))
            if (!othLiabCb.isZero) openingsToSave.add(OpeningBalance(UUID.randomUUID().toString(), targetYearId, OpeningKind.OTHER_LIABILITIES_OB, null, othLiabCb))
        }

        // Schedule head-wise opening dues
        sourceResult.schedules.getValue(ScheduleId.SCH_1_TRADING_EXPENSES).rows.forEach {
            mapAndAddOpening(ScheduleId.SCH_1_TRADING_EXPENSES, OpeningKind.SCH1_LAST_YEAR_DUE_C, it.labelEn, it.labelTa, it.colB)
        }
        sourceResult.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).rows.forEach {
            mapAndAddOpening(ScheduleId.SCH_2_EC_EXPENSES, OpeningKind.SCH2_LAST_YEAR_DUE_C, it.labelEn, it.labelTa, it.colB)
        }
        sourceResult.schedules.getValue(ScheduleId.SCH_3_MISC_INCOME).rows.forEach {
            mapAndAddOpening(ScheduleId.SCH_3_MISC_INCOME, OpeningKind.SCH3_LAST_YEAR_DUE_C, it.labelEn, it.labelTa, it.colB)
        }
        val pendingUnionSch4ByHead = com.mpcs.audit.core.engine.PostingRuleTable.resolveUnionSectionSch4AmountsByHead(
            sourceInput,
            com.mpcs.audit.core.model.domain.UnionSection.PENDING,
        )
        sourceResult.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows.forEach {
            val nonUnionClosing = it.closingOrTotal - (pendingUnionSch4ByHead[it.headId] ?: Money.ZERO)
            if (!nonUnionClosing.isZero) {
                mapAndAddOpening(ScheduleId.SCH_4_SUNDRY_CREDITORS, OpeningKind.SCH4_CREDITOR_OB, it.labelEn, it.labelTa, nonUnionClosing)
            }
        }
        sourceResult.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows.forEach {
            mapAndAddOpening(ScheduleId.SCH_5_SUNDRY_DEBTORS, OpeningKind.SCH5_DEBTOR_OB, it.labelEn, it.labelTa, it.closingOrTotal)
        }
        sourceResult.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE).rows
            .filter { it.sch6HeadType == Sch6HeadType.PAYABLE }
            .forEach {
                mapAndAddOpening(ScheduleId.SCH_6_NET_PROFIT_SHARE, OpeningKind.SCH6_PAYABLE_OB, it.labelEn, it.labelTa, it.closingOrTotal)
            }
        sourceResult.schedules.getValue(ScheduleId.SCH_7_RESERVES_FUNDS).rows.forEach {
            mapAndAddOpening(ScheduleId.SCH_7_RESERVES_FUNDS, OpeningKind.SCH7_RESERVE_OB, it.labelEn, it.labelTa, it.closingOrTotal)
        }
        sourceResult.schedules.getValue(ScheduleId.SCH_9_NON_STATUTORY_RESERVES).rows.forEach {
            mapAndAddOpening(ScheduleId.SCH_9_NON_STATUTORY_RESERVES, OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB, it.labelEn, it.labelTa, it.closingOrTotal)
        }

        val sourceHeadsById = sourceInput.heads.associateBy { it.id }
        val targetHeadsById = targetHeads.associateBy { it.id }
        fun mapUnionHeadId(oldId: String?): String? {
            if (oldId == null) return null
            targetHeadsById[oldId]?.let { return it.id }
            val oldHead = sourceHeadsById[oldId] ?: return null
            return findMatchingHead(oldHead.schedule, oldHead.nameEn, oldHead.nameTa)?.id
        }
        val carriedUnionLastYear = sourceInput.unionLines
            .filter { it.section == com.mpcs.audit.core.model.domain.UnionSection.PENDING && !it.amount.isZero }
            .mapNotNull { ul ->
                val newHeadId = mapUnionHeadId(ul.headId) ?: return@mapNotNull null
                ul.copy(
                    id = UUID.randomUUID().toString(),
                    yearId = targetYearId,
                    section = com.mpcs.audit.core.model.domain.UnionSection.LAST_YEAR,
                    headId = newHeadId,
                    memberHeadId = mapUnionHeadId(ul.memberHeadId),
                    societyHeadId = mapUnionHeadId(ul.societyHeadId),
                    customTargetHeadId = mapUnionHeadId(ul.customTargetHeadId),
                ).toEntity()
            }

        // Comparative prior statement lines across R&C, Trading, P&L, and Balance Sheet
        val priorLines = buildList {
            fun addStatements(type: PriorStatementType, lines: List<com.mpcs.audit.core.model.domain.StatementLineResult>) {
                lines.forEachIndexed { i, l ->
                    add(PriorYearStatementLine(UUID.randomUUID().toString(), targetYearId, type, l.headId, l.lineKey, l.labelEn, l.labelTa, i + 1, l.currentAmount).toEntity())
                }
            }
            addStatements(PriorStatementType.RC_RECEIPTS, sourceResult.rcReceipts)
            addStatements(PriorStatementType.RC_CHARGES, sourceResult.rcCharges)
            addStatements(PriorStatementType.TRADING_EXPENDITURE, sourceResult.tradingExpenditure)
            addStatements(PriorStatementType.TRADING_INCOME, sourceResult.tradingIncome)
            addStatements(PriorStatementType.PL_EXPENDITURE, sourceResult.plExpenditure)
            addStatements(PriorStatementType.PL_INCOME, sourceResult.plIncome)
            addStatements(PriorStatementType.BS_LIABILITIES, sourceResult.bsLiabilities)
            addStatements(PriorStatementType.BS_ASSETS, sourceResult.bsAssets)
        }

        // Carry forward Closing Stock -> Opening Stock, and active Fixed Deposits C/B -> O/B (preserving target FD activity)
        val importedOpeningStocks = sourceInput.stockItems
            .filter { !it.isOpening && !it.value.isZero }
            .map { st ->
                val matchedHead = targetHeads.firstOrNull { it.id == st.headId && it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS }
                    ?: findMatchingHead(ScheduleId.SCH_5_SUNDRY_DEBTORS, st.nameEn, st.nameTa)
                    ?: targetHeads.first { it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS }
                st.copy(
                    id = UUID.randomUUID().toString(),
                    yearId = targetYearId,
                    headId = matchedHead.id,
                    isOpening = true,
                ).toEntity()
            }
        val fdDefaultHead = targetHeads.firstOrNull { it.systemKey == SystemHeadKeys.SCH8_FIXED_DEPOSIT }
            ?: targetHeads.first { it.schedule == ScheduleId.SCH_8_FIXED_DEPOSITS }
        val existingTargetFds = dataDao.getFixedDeposits(targetYearId)
        val existingFdByKey = existingTargetFds.associateBy { it.bankName to it.fdNumber }
        val carriedKeys = mutableSetOf<Pair<String, String>>()
        val mergedFds = buildList {
            sourceInput.fixedDeposits.forEach { fd ->
                val cb = fd.ob + fd.placed - fd.matured
                val key = fd.bankName to fd.fdNumber
                val existing = existingFdByKey[key]
                if (!cb.isZero || (existing != null && (existing.placedPaise != 0L || existing.maturedPaise != 0L))) {
                    carriedKeys.add(key)
                    if (existing != null) {
                        add(existing.copy(obPaise = cb.paise))
                    } else {
                        add(
                            fd.copy(
                                id = UUID.randomUUID().toString(),
                                yearId = targetYearId,
                                headId = fdDefaultHead.id,
                                ob = cb,
                                placed = Money.ZERO,
                                matured = Money.ZERO,
                            ).toEntity(),
                        )
                    }
                }
            }
            // Keep FDs newly created inside target year that already have placed/matured transactions
            existingTargetFds.forEach { existing ->
                val key = existing.bankName to existing.fdNumber
                if (key !in carriedKeys && (existing.placedPaise != 0L || existing.maturedPaise != 0L)) {
                    add(existing)
                }
            }
        }

        db.withTransaction {
            dataDao.getOpeningBalances(targetYearId).forEach { dataDao.deleteOpeningBalanceById(it.id) }
            dataDao.upsertOpeningBalances(openingsToSave.filter { !it.amount.isZero }.map { it.toEntity() })
            dataDao.getUnionLines(targetYearId)
                .filter { it.section == com.mpcs.audit.core.model.domain.UnionSection.LAST_YEAR.name }
                .forEach { dataDao.deleteUnionLineById(it.id) }
            dataDao.upsertUnionLines(carriedUnionLastYear)
            dataDao.getPriorYearStatements(targetYearId).forEach { dataDao.deletePriorStatementById(it.id) }
            dataDao.upsertPriorYearStatements(priorLines)
            dataDao.getStockItems(targetYearId).filter { it.isOpening }.forEach { dataDao.deleteStockItemById(it.id) }
            dataDao.upsertStockItems(importedOpeningStocks)
            dataDao.getFixedDeposits(targetYearId).forEach { dataDao.deleteFixedDepositById(it.id) }
            dataDao.upsertFixedDeposits(mergedFds)
        }

        return PriorYearImportSummary(matchedCount = matched, unmatchedOldHeads = unmatched)
    }

    /**
     * Previews Year-End Close & Carry-Forward (Section 13): runs checks on [sourceYearId], determines
     * the target `N+1` year (or re-run target), and computes any opening-balance differences if `N+1`
     * already exists (e.g., when a closed year was reopened, edited, and is being re-closed).
     */
    suspend fun previewCloseAndCarryForward(sourceYearId: String): CloseYearPreview {
        val sourceInput = repository.loadAuditInput(sourceYearId)
        val sourceResult = withContext(computeDispatcher) { AuditEngine.compute(sourceInput) }
        val sourceYear = sourceInput.year
        val (nextLabel, nextStartIso, nextEndIso) = nextYearLabelAndDates(sourceYear)

        val existingTarget = (
            yearDao.getCarriedForwardTarget(sourceYearId)
                ?: yearDao.getBySocietyAndLabel(sourceYear.societyId, nextLabel)
            )?.toDomain()

        val diffs = if (existingTarget != null) {
            val targetInput = repository.loadAuditInput(existingTarget.id)
            computeCarryForwardDiffs(sourceInput, sourceResult, existingTarget, targetInput)
        } else {
            emptyList()
        }

        return CloseYearPreview(
            sourceYear = sourceYear,
            checkReport = sourceResult.checkReport,
            existingTargetYear = existingTarget,
            targetLabel = existingTarget?.label ?: nextLabel,
            targetStartIso = existingTarget?.startDateIso ?: nextStartIso,
            targetEndIso = existingTarget?.endDateIso ?: nextEndIso,
            isTargetLocked = existingTarget?.isLocked == true,
            diffs = diffs,
        )
    }

    /**
     * Executes full Section 13 Year-End Close:
     * 1. Runs all validation checks and aborts with [CloseYearBlockedException] if any blocking check fails.
     * 2. Locks [sourceYearId] (`AuditYearStatus.CLOSED`) and writes a rolling local backup snapshot.
     * 3. Creates year `N+1` (or updates existing unlocked `N+1` idempotently) and carries forward all
     *    opening balances, schedules, stock, fixed deposits, and comparative financial statements.
     */
    suspend fun closeYearAndCarryForward(sourceYearId: String): CloseYearResult {
        val sourceInput = repository.loadAuditInput(sourceYearId)
        val sourceResult = withContext(computeDispatcher) { AuditEngine.compute(sourceInput) }
        if (sourceResult.checkReport.hasBlockingFailures) {
            throw CloseYearBlockedException(sourceResult.checkReport)
        }

        val sourceYear = sourceInput.year
        val (nextLabel, nextStartIso, nextEndIso) = nextYearLabelAndDates(sourceYear)
        val existingTarget = (
            yearDao.getCarriedForwardTarget(sourceYearId)
                ?: yearDao.getBySocietyAndLabel(sourceYear.societyId, nextLabel)
            )?.toDomain()

        if (existingTarget != null && existingTarget.isLocked) {
            throw YearLockedException(existingTarget.label)
        }

        val closedYear = if (sourceYear.isLocked) {
            sourceYear
        } else {
            repository.setYearStatus(sourceYearId, AuditYearStatus.CLOSED)
        }

        val mgr = backupManager
        val backupCreated = if (mgr != null) {
            runCatching { mgr.createRollingSnapshotForYear(sourceYearId) }.isSuccess
        } else {
            false
        }

        val targetYear = existingTarget ?: repository.createAuditYear(
            societyId = sourceYear.societyId,
            label = nextLabel,
            startDateIso = nextStartIso,
            endDateIso = nextEndIso,
            carriedForwardFromYearId = sourceYearId,
            assumptionsOverride = sourceYear.assumptions,
        )

        val summary = importFromPreviousYear(targetYearId = targetYear.id, sourceYearId = sourceYearId)
        return CloseYearResult(
            closedYear = closedYear,
            targetYear = targetYear,
            importSummary = summary,
            rollingBackupCreated = backupCreated,
        )
    }

    private fun computeCarryForwardDiffs(
        sourceInput: AuditInput,
        sourceResult: AuditResult,
        targetYear: AuditYear,
        targetInput: AuditInput,
    ): List<CarryForwardDiffItem> {
        fun oldOb(kind: OpeningKind): Money =
            targetInput.openingBalances.filter { it.kind == kind }.fold(Money.ZERO) { a, ob -> a + ob.amount }

        val upEarlier = sourceResult.bsLiabilities.firstOrNull { it.lineKey == StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER }?.currentAmount ?: Money.ZERO
        val accLoss = sourceResult.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_ACCUMULATED_LOSS }?.currentAmount ?: Money.ZERO
        val (newUpOb, newLossOb) = if (targetYear.assumptions.netPriorProfitAndLossOnCarryForward) {
            val netEq = (upEarlier + sourceResult.netProfit) - (accLoss + sourceResult.netLoss)
            if (netEq >= Money.ZERO) netEq to Money.ZERO else Money.ZERO to -netEq
        } else {
            (upEarlier + sourceResult.netProfit) to (accLoss + sourceResult.netLoss)
        }

        val newScOb = sourceResult.bsLiabilities.firstOrNull { it.lineKey == StatementLineKeys.BS_LIAB_SHARE_CAPITAL }?.currentAmount ?: Money.ZERO
        val newFaOb = sourceResult.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET }?.currentAmount ?: Money.ZERO
        val newFurnOb = sourceResult.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_FURNITURES_NET }?.currentAmount ?: Money.ZERO
        val newShareInvOb = sourceResult.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_SHARE_INVESTMENTS }?.currentAmount ?: Money.ZERO
        val newProvOb = if (targetYear.assumptions.carryForwardExtendedBsItems) {
            sourceResult.bsLiabilities.firstOrNull { it.lineKey == StatementLineKeys.BS_LIAB_PROVISIONS }?.currentAmount ?: Money.ZERO
        } else {
            Money.ZERO
        }
        val newOtherLiabOb = if (targetYear.assumptions.carryForwardExtendedBsItems) {
            sourceResult.bsLiabilities.firstOrNull { it.lineKey == StatementLineKeys.BS_LIAB_OTHER_LIABILITIES }?.currentAmount ?: Money.ZERO
        } else {
            Money.ZERO
        }
        val oldStock = targetInput.stockItems.filter { it.isOpening }.fold(Money.ZERO) { a, s -> a + s.value }
        val newStock = sourceInput.stockItems.filter { !it.isOpening }.fold(Money.ZERO) { a, s -> a + s.value }
        val oldFd = targetInput.fixedDeposits.fold(Money.ZERO) { a, fd -> a + fd.ob }
        val newFd = sourceInput.fixedDeposits.fold(Money.ZERO) { a, fd -> a + (fd.ob + fd.placed - fd.matured) }

        val sch1B = sourceResult.schedules.getValue(ScheduleId.SCH_1_TRADING_EXPENSES).totalB
        val sch2B = sourceResult.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).totalB
        val sch3B = sourceResult.schedules.getValue(ScheduleId.SCH_3_MISC_INCOME).totalB
        val sch4Close = sourceResult.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).totalClosingOrTotal
        val sch5Close = sourceResult.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).totalClosingOrTotal
        val sch6PayClose = sourceResult.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE).rows
            .filter { it.sch6HeadType == Sch6HeadType.PAYABLE }
            .fold(Money.ZERO) { a, r -> a + r.closingOrTotal }
        val sch7Close = sourceResult.schedules.getValue(ScheduleId.SCH_7_RESERVES_FUNDS).totalClosingOrTotal
        val sch9Close = sourceResult.schedules.getValue(ScheduleId.SCH_9_NON_STATUTORY_RESERVES).totalClosingOrTotal
        val targetUnionLySch4 = com.mpcs.audit.core.engine.PostingRuleTable.resolveUnionSectionSch4AmountsByHead(
            targetInput,
            com.mpcs.audit.core.model.domain.UnionSection.LAST_YEAR,
        ).values.fold(Money.ZERO) { a, m -> a + m }

        val candidates = listOf(
            CarryForwardDiffItem("cash", "Cash in hand O/B", "கையில் உள்ள ரொக்கம்", oldOb(OpeningKind.CASH_OB), sourceResult.dayBookCashCb),
            CarryForwardDiffItem("bank", "Cash at bank O/B", "வங்கி இருப்பு", oldOb(OpeningKind.BANK_OB), sourceResult.bankCb),
            CarryForwardDiffItem("sc", "Share Capital O/B", "பங்கு மூலதனம்", oldOb(OpeningKind.SHARE_CAPITAL_OB), newScOb),
            CarryForwardDiffItem("fa", "Fixed Assets O/B", "நிலையான சொத்துக்கள்", oldOb(OpeningKind.FIXED_ASSETS_OB), newFaOb),
            CarryForwardDiffItem("furn", "Furnitures O/B", "தளவாடங்கள்", oldOb(OpeningKind.FURNITURES_OB), newFurnOb),
            CarryForwardDiffItem("share_inv", "Share Invested in Institutions O/B", "நிறுவனங்களில் பங்கு முதலீடு", oldOb(OpeningKind.SHARE_INVESTMENT_OB), newShareInvOb),
            CarryForwardDiffItem("up", "Undivided Profit O/B", "பிரிக்கப்படாத இலாபம்", oldOb(OpeningKind.UNDIVIDED_PROFIT_OB), newUpOb),
            CarryForwardDiffItem("loss", "Accumulated Loss O/B", "திரண்ட நட்டம்", oldOb(OpeningKind.ACCUMULATED_LOSS_OB), newLossOb),
            CarryForwardDiffItem("prov", "Provisions O/B", "ஒதுக்கீடுகள்", oldOb(OpeningKind.PROVISIONS_OB), newProvOb),
            CarryForwardDiffItem("oth_liab", "Other Liabilities O/B", "பிற பொறுப்புகள்", oldOb(OpeningKind.OTHER_LIABILITIES_OB), newOtherLiabOb),
            CarryForwardDiffItem("stock", "Opening Stock", "தொடக்கச் சரக்கு", oldStock, newStock),
            CarryForwardDiffItem("fd", "Fixed Deposits O/B", "நிரந்தர வைப்புத் தொகை", oldFd, newFd),
            CarryForwardDiffItem("sch1", "Schedule 1 Last-Year Due", "அட்டவணை 1 நிலுவை", oldOb(OpeningKind.SCH1_LAST_YEAR_DUE_C), sch1B),
            CarryForwardDiffItem("sch2", "Schedule 2 Last-Year Due", "அட்டவணை 2 நிலுவை", oldOb(OpeningKind.SCH2_LAST_YEAR_DUE_C), sch2B),
            CarryForwardDiffItem("sch3", "Schedule 3 Last-Year Due", "அட்டவணை 3 நிலுவை", oldOb(OpeningKind.SCH3_LAST_YEAR_DUE_C), sch3B),
            CarryForwardDiffItem("sch4", "Schedule 4 Sundry Creditors O/B", "அட்டவணை 4 கடனாளி", oldOb(OpeningKind.SCH4_CREDITOR_OB) + targetUnionLySch4, sch4Close),
            CarryForwardDiffItem("sch5", "Schedule 5 Sundry Debtors O/B", "அட்டவணை 5 கடன்தாரர்", oldOb(OpeningKind.SCH5_DEBTOR_OB), sch5Close),
            CarryForwardDiffItem("sch6", "Schedule 6 Payable O/B", "அட்டவணை 6 கொடுக்க வேண்டியது", oldOb(OpeningKind.SCH6_PAYABLE_OB), sch6PayClose),
            CarryForwardDiffItem("sch7", "Schedule 7 Reserves O/B", "அட்டவணை 7 காப்பு நிதி", oldOb(OpeningKind.SCH7_RESERVE_OB), sch7Close),
            CarryForwardDiffItem("sch9", "Schedule 9 Non-Statutory Reserves O/B", "அட்டவணை 9 சட்டப்பூர்வமற்ற காப்பு நிதிகள்", oldOb(OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB), sch9Close),
        )
        return candidates.filter { it.previousAmount != it.newAmount }
    }

    private fun nextYearLabelAndDates(source: AuditYear): Triple<String, String, String> {
        val startNext = java.time.LocalDate.parse(source.startDateIso).plusYears(1)
        val endNext = java.time.LocalDate.parse(source.endDateIso).plusYears(1)
        val shortRegex = Regex("""^(\d{4})-(\d{2})$""")
        val fullRegex = Regex("""^(\d{4})-(\d{4})$""")
        val nextLabel = when {
            shortRegex.matches(source.label.trim()) -> {
                val m = shortRegex.find(source.label.trim())!!
                val y1 = m.groupValues[1].toInt() + 1
                val y2 = (m.groupValues[2].toInt() + 1) % 100
                "$y1-${y2.toString().padStart(2, '0')}"
            }
            fullRegex.matches(source.label.trim()) -> {
                val m = fullRegex.find(source.label.trim())!!
                val y1 = m.groupValues[1].toInt() + 1
                val y2 = m.groupValues[2].toInt() + 1
                "$y1-$y2"
            }
            else -> "${startNext.year}-${(endNext.year % 100).toString().padStart(2, '0')}"
        }
        return Triple(nextLabel, startNext.toString(), endNext.toString())
    }

    suspend fun resolveUnmatchedOldHead(
        yearId: String,
        unmatched: UnmatchedOldHead,
        mappedHeadId: String,
    ) {
        requireUnlockedYear(yearId)
        db.withTransaction {
            dataDao.upsertHeadMappingAliases(
                listOf(
                    HeadMappingAliasEntity(
                        id = UUID.randomUUID().toString(),
                        yearId = yearId,
                        sourceMatchKey = unmatched.sourceMatchKey,
                        mappedHeadId = mappedHeadId,
                    ),
                ),
            )
            dataDao.upsertOpeningBalances(
                listOf(
                    OpeningBalance(
                        id = UUID.randomUUID().toString(),
                        yearId = yearId,
                        kind = unmatched.openingKind,
                        headId = mappedHeadId,
                        amount = unmatched.amount,
                    ).toEntity(),
                ),
            )
        }
    }

    // ---- Milk Purchase & Sale Use-Cases ----

    suspend fun saveMilkPurchase(purchase: MilkPurchase) {
        requireUnlockedYear(purchase.yearId)
        require(purchase.headId.isNotBlank() && purchase.targetCreditorHeadId.isNotBlank()) {
            "Unmapped milk purchase cannot be saved"
        }
        dataDao.upsertMilkPurchases(listOf(purchase.toEntity()))
    }

    suspend fun deleteMilkPurchase(yearId: String, id: String): MilkPurchase? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getMilkPurchases(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteMilkPurchaseById(id)
        return existing
    }

    suspend fun saveMilkSale(sale: MilkSale) {
        requireUnlockedYear(sale.yearId)
        require(sale.headId.isNotBlank()) { "Unmapped milk sale cannot be saved" }
        if (sale.saleType == MilkSaleType.OTHER) {
            val target = requireNotNull(sale.customCounterTarget) { "Counter-posting target is required" }
            if (target == MilkSaleCounterTarget.DEBTOR_SCH5 || target == MilkSaleCounterTarget.EXPENSE_SCH2) {
                require(!sale.customCounterHeadId.isNullOrBlank()) { "Counter-posting head is required" }
            }
        }
        dataDao.upsertMilkSales(listOf(sale.toEntity()))
    }

    suspend fun deleteMilkSale(yearId: String, id: String): MilkSale? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getMilkSales(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteMilkSaleById(id)
        return existing
    }

    // ---- Day Book Use-Cases ----

    suspend fun saveDayBookEntry(entry: DayBookEntry) {
        requireUnlockedYear(entry.yearId)
        require(entry.headId.isNotBlank()) { "Unmapped Day Book entry cannot be saved" }
        val isOther = entry.category == DayBookCategory.R1_OTHER || entry.category == DayBookCategory.P2_OTHER
        if (isOther) {
            require(entry.customTargetSchedule != null && entry.customTargetColumn != null) {
                "Others Day Book entry requires explicit target schedule and column"
            }
        }
        dataDao.upsertDayBookEntries(listOf(entry.toEntity()))
    }

    suspend fun deleteDayBookEntry(yearId: String, id: String): DayBookEntry? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getDayBookEntries(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteDayBookEntryById(id)
        return existing
    }

    // ---- Bank Use-Cases ----

    suspend fun saveBankEntry(entry: BankEntry) {
        requireUnlockedYear(entry.yearId)
        require(entry.headId.isNotBlank()) { "Unmapped Bank entry cannot be saved" }
        val needsExplicit = entry.category == BankCategory.D_OTHER ||
            entry.category == BankCategory.C_OTHER ||
            entry.category == BankCategory.C_PAYMENT_RETURNED_ERROR
        if (needsExplicit) {
            require(entry.customTargetSchedule != null && entry.customTargetColumn != null) {
                "Others/Reversal Bank entry requires explicit target schedule and column"
            }
        }
        dataDao.upsertBankEntries(listOf(entry.toEntity()))
    }

    suspend fun deleteBankEntry(yearId: String, id: String): BankEntry? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getBankEntries(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteBankEntryById(id)
        return existing
    }

    // ---- Opening Stock & Opening FD helpers ----

    fun observeYearsForSociety(societyId: String): Flow<List<AuditYear>> =
        yearDao.observeForSociety(societyId).map { l -> l.map { it.toDomain() } }

    suspend fun saveStockItem(item: StockItem) {
        requireUnlockedYear(item.yearId)
        require(item.headId.isNotBlank()) { "Stock headId required" }
        dataDao.upsertStockItems(listOf(item.toEntity()))
    }

    suspend fun deleteStockItem(yearId: String, id: String): StockItem? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getStockItems(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteStockItemById(id)
        return existing
    }

    suspend fun saveFixedDeposit(fd: FixedDeposit) {
        requireUnlockedYear(fd.yearId)
        require(fd.headId.isNotBlank()) { "FD headId required" }
        dataDao.upsertFixedDeposits(listOf(fd.toEntity()))
    }

    suspend fun deleteFixedDeposit(yearId: String, id: String): FixedDeposit? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getFixedDeposits(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteFixedDepositById(id)
        return existing
    }

    // ---- Union Calculation Use-Cases (Phase 3B) ----

    suspend fun saveUnionPendingDue(yearId: String, amount: Money) {
        requireUnlockedYear(yearId)
        require(amount >= Money.ZERO) { "Pending due cannot be negative" }
        dataDao.upsertUnionCalcConfig(UnionCalcConfigEntity(yearId = yearId, pendingDuePaise = amount.paise))
    }

    suspend fun saveUnionLine(line: UnionLine) {
        requireUnlockedYear(line.yearId)
        require(line.headId.isNotBlank()) { "Unmapped Union line cannot be saved" }
        if (line.category == UnionLineCategory.DED_SPLIT_OTHER) {
            val den = line.splitDenominator ?: 0
            val num = line.splitNumerator ?: -1
            require(den > 0 && num in 0..den) { "Split ratio must satisfy 0 <= x <= y and y > 0" }
            require(!line.memberHeadId.isNullOrBlank() && !line.societyHeadId.isNullOrBlank()) {
                "Both member (Sch 5) and society (Sch 2) heads are required for x/y split"
            }
        }
        val isOther = line.category == UnionLineCategory.ADD_OTHER ||
            line.category == UnionLineCategory.DED_DUES_OTHER ||
            line.category == UnionLineCategory.DED_TRADE_OTHER ||
            line.category == UnionLineCategory.DED_PURCHASE_OTHER
        if (isOther) {
            require(
                line.customTargetSchedule != null &&
                    !line.customTargetHeadId.isNullOrBlank() &&
                    line.customTargetColumn != null,
            ) {
                "Custom Union head mapping requires target schedule, head, and column"
            }
        }
        dataDao.upsertUnionLines(listOf(line.toEntity()))
    }

    suspend fun deleteUnionLine(yearId: String, id: String): UnionLine? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getUnionLines(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteUnionLineById(id)
        return existing
    }

    fun describeUnionCategoryPosting(category: UnionLineCategory): List<String> {
        val rule = PostingRuleTable.unionRules[category] ?: return emptyList()
        return rule.legs.map { leg ->
            val target = if (leg.explicitOverride) "Mapped Target" else "${leg.targetArea?.name}${leg.targetColumn?.let { " ($it)" } ?: ""}"
            val signStr = if (leg.sign >= 0) "+" else "-"
            "$signStr $target"
        }
    }

    fun unionPostingSummary(category: UnionLineCategory): Pair<String, String> {
        val rule = PostingRuleTable.unionRules[category] ?: return "" to ""
        return rule.descriptionEn to rule.descriptionTa
    }

    fun previewUnionSplit(totalAmount: Money, xMemberNum: Int, yDenominator: Int): Pair<Money, Money> {
        if (yDenominator <= 0 || xMemberNum !in 0..yDenominator) return Money.ZERO to Money.ZERO
        val memberPaise = java.math.BigDecimal.valueOf(totalAmount.paise)
            .multiply(java.math.BigDecimal.valueOf(xMemberNum.toLong()))
            .divide(java.math.BigDecimal.valueOf(yDenominator.toLong()), 0, java.math.RoundingMode.HALF_UP)
            .longValueExact()
        val memberShare = Money(memberPaise)
        val societyShare = totalAmount - memberShare
        return memberShare to societyShare
    }

    // ---- Schedules 1–9 & Manual Adjustments Use-Cases (Phase 3B) ----

    suspend fun saveScheduleDueColB(yearId: String, schedule: ScheduleId, headId: String, amount: Money) {
        saveScheduleColumnAmount(yearId, schedule, headId, ScheduleColumn.COL_B_YEAR_END_DUE, amount)
    }

    suspend fun saveSchedule9Values(
        yearId: String,
        headId: String,
        openingObA: Money,
        reservationMadeB: Money,
        reservationReleasedC: Money,
    ) {
        requireUnlockedYear(yearId)
        require(headId.isNotBlank()) { "Schedule 9 head is required" }
        db.withTransaction {
            dataDao.deleteOpeningBalanceByKey(
                yearId = yearId,
                kind = OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB.name,
                headId = headId,
            )
            if (!openingObA.isZero) {
                dataDao.upsertOpeningBalances(
                    listOf(
                        OpeningBalance(
                            id = UUID.randomUUID().toString(),
                            yearId = yearId,
                            kind = OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB,
                            headId = headId,
                            amount = openingObA,
                        ).toEntity(),
                    ),
                )
            }
            dataDao.deleteScheduleInputByKey(
                yearId = yearId,
                schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES.name,
                headId = headId,
                column = ScheduleColumn.COL_9B_RESERVATION_MADE.name,
            )
            dataDao.deleteScheduleInputByKey(
                yearId = yearId,
                schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES.name,
                headId = headId,
                column = ScheduleColumn.COL_9C_RESERVATION_RELEASED.name,
            )
            val inputs = buildList {
                if (!reservationMadeB.isZero) {
                    add(
                        ScheduleInput(
                            id = UUID.randomUUID().toString(),
                            yearId = yearId,
                            schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                            headId = headId,
                            column = ScheduleColumn.COL_9B_RESERVATION_MADE,
                            amount = reservationMadeB,
                        ).toEntity(),
                    )
                }
                if (!reservationReleasedC.isZero) {
                    add(
                        ScheduleInput(
                            id = UUID.randomUUID().toString(),
                            yearId = yearId,
                            schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                            headId = headId,
                            column = ScheduleColumn.COL_9C_RESERVATION_RELEASED,
                            amount = reservationReleasedC,
                        ).toEntity(),
                    )
                }
            }
            if (inputs.isNotEmpty()) {
                dataDao.upsertScheduleInputs(inputs)
            }
        }
    }

    suspend fun saveScheduleColumnAmount(
        yearId: String,
        schedule: ScheduleId,
        headId: String,
        column: ScheduleColumn,
        amount: Money,
    ) {
        requireUnlockedYear(yearId)
        val valid = when (schedule) {
            ScheduleId.SCH_1_TRADING_EXPENSES,
            ScheduleId.SCH_2_EC_EXPENSES,
            ScheduleId.SCH_3_MISC_INCOME,
            -> column == ScheduleColumn.COL_B_YEAR_END_DUE
            ScheduleId.SCH_9_NON_STATUTORY_RESERVES ->
                column == ScheduleColumn.COL_9B_RESERVATION_MADE ||
                    column == ScheduleColumn.COL_9C_RESERVATION_RELEASED
            else -> false
        }
        require(valid) { "Unsupported schedule/column input: $schedule / $column" }
        require(headId.isNotBlank()) { "Schedule head is required" }
        db.withTransaction {
            dataDao.deleteScheduleInputByKey(
                yearId = yearId,
                schedule = schedule.name,
                headId = headId,
                column = column.name,
            )
            if (!amount.isZero) {
                dataDao.upsertScheduleInputs(
                    listOf(
                        ScheduleInput(
                            id = UUID.randomUUID().toString(),
                            yearId = yearId,
                            schedule = schedule,
                            headId = headId,
                            column = column,
                            amount = amount,
                        ).toEntity(),
                    ),
                )
            }
        }
    }

    suspend fun saveScheduleLfNumber(yearId: String, schedule: ScheduleId, headId: String, lfNumber: String) {
        requireUnlockedYear(yearId)
        val existing = dataDao.getScheduleRowConfigs(yearId)
            .firstOrNull { it.schedule == schedule.name && it.headId == headId }
        val entity = ScheduleRowConfig(
            yearId = yearId,
            schedule = schedule,
            headId = headId,
            lfNumber = BilingualText.normalizeNfc(lfNumber).trim(),
            displayOrder = existing?.displayOrder ?: 0,
        ).let {
            com.mpcs.audit.core.data.db.ScheduleRowConfigEntity(
                yearId = it.yearId,
                schedule = it.schedule.name,
                headId = it.headId,
                lfNumber = it.lfNumber,
                displayOrder = it.displayOrder,
            )
        }
        dataDao.upsertScheduleRowConfigs(listOf(entity))
    }

    suspend fun saveSch6BaseOverride(yearId: String, baseAmount: Money?) {
        requireUnlockedYear(yearId)
        val yearEntity = requireNotNull(yearDao.getById(yearId))
        val domainYear = yearEntity.toDomain()
        require(domainYear.assumptions.sch6BaseProfitMode == Sch6BaseProfitMode.EDITABLE_DEFAULT_OB) {
            "Schedule 6 Base Profit is locked to Undivided Profit O/B in Accounting Assumptions"
        }
        if (baseAmount != null) {
            require(baseAmount >= Money.ZERO) { "Schedule 6 Base Profit cannot be negative" }
        }
        val baseInput = repository.loadAuditInput(yearId)
        val candidateInput = baseInput.copy(year = domainYear.copy(sch6BaseOverride = baseAmount))
        val candidateResult = withContext(computeDispatcher) { AuditEngine.compute(candidateInput) }
        val undividedOb = baseInput.openingBalances
            .filter { it.kind == OpeningKind.UNDIVIDED_PROFIT_OB }
            .fold(Money.ZERO) { acc, ob -> acc + ob.amount }
        val sch6BTotal = candidateResult.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE).totalB
        if (sch6BTotal > undividedOb) {
            throw Sch6CapExceededException(excess = sch6BTotal - undividedOb, cap = undividedOb)
        }
        yearDao.update(
            yearEntity.copy(
                sch6BaseOverridePaise = baseAmount?.paise,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveSchedule6Row(row: Schedule6Row) {
        requireUnlockedYear(row.yearId)
        require(row.headId.isNotBlank()) { "Schedule 6 head is required" }
        require(row.valueScaled >= 0L) { "Amount or percentage cannot be negative" }
        val baseInput = repository.loadAuditInput(row.yearId)
        val mergedRows = baseInput.schedule6Rows.filterNot { it.headId == row.headId || it.id == row.id } + row
        val candidateResult = withContext(computeDispatcher) {
            AuditEngine.compute(baseInput.copy(schedule6Rows = mergedRows))
        }
        val undividedOb = baseInput.openingBalances
            .filter { it.kind == OpeningKind.UNDIVIDED_PROFIT_OB }
            .fold(Money.ZERO) { acc, ob -> acc + ob.amount }
        val sch6BTotal = candidateResult.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE).totalB
        if (sch6BTotal > undividedOb) {
            throw Sch6CapExceededException(excess = sch6BTotal - undividedOb, cap = undividedOb)
        }
        db.withTransaction {
            if (row.headType == Sch6HeadType.RETAINED) {
                val sch6Head = baseInput.heads.firstOrNull { it.id == row.headId }
                val sch7SystemKeys = setOf(
                    SystemHeadKeys.SCH6_RESERVE_FUND,
                    SystemHeadKeys.SCH6_BUILDING_FUND,
                    SystemHeadKeys.SCH6_CATTLE_DEV_FUND,
                    SystemHeadKeys.SCH6_GENERAL_WELFARE_FUND,
                )
                if (sch6Head != null && sch6Head.systemKey !in sch7SystemKeys) {
                    val hasSch7Match = baseInput.heads.any { h ->
                        h.schedule == ScheduleId.SCH_7_RESERVES_FUNDS &&
                            ((sch6Head.conceptGroupId != null && h.conceptGroupId == sch6Head.conceptGroupId) || h.matchKey == sch6Head.matchKey)
                    }
                    if (!hasSch7Match) {
                        val maxOrder = baseInput.heads.filter { it.schedule == ScheduleId.SCH_7_RESERVES_FUNDS }.maxOfOrNull { it.sortOrder } ?: 0
                        headDao.insert(
                            Head(
                                id = UUID.randomUUID().toString(),
                                societyId = baseInput.society.id,
                                systemKey = null,
                                conceptGroupId = sch6Head.conceptGroupId,
                                nameEn = sch6Head.nameEn,
                                nameTa = sch6Head.nameTa,
                                schedule = ScheduleId.SCH_7_RESERVES_FUNDS,
                                kind = HeadKind.RESERVE_FUND,
                                isSystem = false,
                                sortOrder = maxOrder + 1,
                                retainedOrPayable = null,
                                matchKey = sch6Head.matchKey,
                                aliases = sch6Head.aliases,
                                translationMissing = sch6Head.translationMissing,
                            ).toEntity(),
                        )
                    }
                }
            }
            dataDao.upsertSchedule6Rows(listOf(row.toEntity()))
        }
    }

    suspend fun deleteSchedule6Row(yearId: String, id: String): Schedule6Row? {
        requireUnlockedYear(yearId)
        val existing = dataDao.getSchedule6Rows(yearId).firstOrNull { it.id == id }?.toDomain() ?: return null
        dataDao.deleteSchedule6RowById(id)
        return existing
    }

    suspend fun saveManualAdjustments(adjustments: ManualAdjustments) {
        requireUnlockedYear(adjustments.yearId)
        dataDao.upsertManualAdjustments(adjustments.toEntity())
    }

    // ---- Check Centre Use-Cases (Phase 3B) ----

    fun negativePartyStatuses(input: AuditInput, result: AuditResult): List<NegativePartyStatus> {
        val confMap = input.confirmations
            .filter { it.checkId == CheckIds.CHK_9_NEGATIVE_PARTY }
            .associateBy { it.targetKey }
        val sch4Rows = result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows
            .map { ScheduleId.SCH_4_SUNDRY_CREDITORS to it }
        val sch5Rows = result.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows
            .map { ScheduleId.SCH_5_SUNDRY_DEBTORS to it }
        return (sch4Rows + sch5Rows)
            .filter { (_, row) -> row.closingOrTotal.isNegative }
            .map { (sched, row) ->
                val currentSig = row.closingOrTotal.paise.toString()
                val existing = confMap[row.headId]
                val matches = existing != null && existing.snapshotSignature == currentSig
                NegativePartyStatus(
                    headId = row.headId,
                    schedule = sched,
                    labelEn = row.labelEn,
                    labelTa = row.labelTa,
                    closingBalance = row.closingOrTotal,
                    isConfirmedForCurrentAmount = matches,
                    wasInvalidatedByAmountChange = existing != null && !matches,
                )
            }
    }

    suspend fun confirmNegativeParty(yearId: String, headId: String, closingBalance: Money) {
        requireUnlockedYear(yearId)
        require(closingBalance.isNegative) { "Only negative closing balances require confirmation" }
        db.withTransaction {
            dataDao.deleteConfirmationByTarget(yearId, CheckIds.CHK_9_NEGATIVE_PARTY, headId)
            dataDao.upsertConfirmations(
                listOf(
                    ValidationConfirmation(
                        id = "conf_neg_${yearId}_$headId",
                        yearId = yearId,
                        checkId = CheckIds.CHK_9_NEGATIVE_PARTY,
                        targetKey = headId,
                        snapshotSignature = closingBalance.paise.toString(),
                        confirmedAtEpochMs = System.currentTimeMillis(),
                    ).toEntity(),
                ),
            )
        }
    }

    suspend fun clearNegativePartyConfirmation(yearId: String, headId: String) {
        requireUnlockedYear(yearId)
        dataDao.deleteConfirmationByTarget(yearId, CheckIds.CHK_9_NEGATIVE_PARTY, headId)
    }

    suspend fun updateHeadBilingualNames(
        yearId: String,
        headId: String,
        nameEn: String,
        nameTa: String,
    ) {
        requireUnlockedYear(yearId)
        val existing = requireNotNull(headDao.getById(headId)) { "Head $headId not found" }
        val cleanEn = BilingualText.normalizeNfc(nameEn).trim()
        val cleanTa = BilingualText.normalizeNfc(nameTa).trim()
        require(cleanEn.isNotEmpty() || cleanTa.isNotEmpty()) { "At least one name is required" }
        headDao.update(
            existing.copy(
                nameEn = cleanEn,
                nameTa = cleanTa,
                matchKey = HeadSearchMatcher.buildCombinedMatchKey(cleanEn, cleanTa),
                translationMissing = cleanEn.isBlank() || cleanTa.isBlank(),
            ),
        )
    }

    fun missingTranslationHeads(input: AuditInput): List<Head> =
        input.heads.filter { it.translationMissing || it.nameEn.isBlank() || it.nameTa.isBlank() }

    private fun defaultKindForSchedule(schedule: ScheduleId): HeadKind = when (schedule) {
        ScheduleId.SCH_1_TRADING_EXPENSES, ScheduleId.SCH_2_EC_EXPENSES -> HeadKind.EXPENSE
        ScheduleId.SCH_3_MISC_INCOME -> HeadKind.INCOME
        ScheduleId.SCH_4_SUNDRY_CREDITORS -> HeadKind.CREDITOR
        ScheduleId.SCH_5_SUNDRY_DEBTORS -> HeadKind.DEBTOR
        ScheduleId.SCH_6_NET_PROFIT_SHARE -> HeadKind.PROFIT_SHARE
        ScheduleId.SCH_7_RESERVES_FUNDS -> HeadKind.RESERVE_FUND
        ScheduleId.SCH_8_FIXED_DEPOSITS -> HeadKind.FIXED_DEPOSIT
        ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> HeadKind.NON_STATUTORY_RESERVE
        ScheduleId.MILK_PURCHASE -> HeadKind.MILK_PURCHASE
        ScheduleId.MILK_SALE -> HeadKind.MILK_SALE
        ScheduleId.SHARE_CAPITAL, ScheduleId.FIXED_ASSETS, ScheduleId.FURNITURES, ScheduleId.SHARE_INVESTMENTS -> HeadKind.CAPITAL_OR_ASSET
        ScheduleId.BANK_ACCOUNT -> HeadKind.BANK_ACCOUNT
        ScheduleId.STOCK_ITEM -> HeadKind.STOCK
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 60L

        private val headOptionalOpeningKinds = setOf(
            OpeningKind.BANK_OB,
            OpeningKind.FIXED_ASSETS_OB,
            OpeningKind.FURNITURES_OB,
            OpeningKind.SHARE_INVESTMENT_OB,
            OpeningKind.SHARE_CAPITAL_OB,
        )

        private val scheduleOpeningKinds = setOf(
            OpeningKind.SCH1_LAST_YEAR_DUE_C,
            OpeningKind.SCH2_LAST_YEAR_DUE_C,
            OpeningKind.SCH3_LAST_YEAR_DUE_C,
            OpeningKind.SCH4_CREDITOR_OB,
            OpeningKind.SCH5_DEBTOR_OB,
            OpeningKind.SCH6_PAYABLE_OB,
            OpeningKind.SCH7_RESERVE_OB,
            OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB,
        )
    }

    private data class PartA(
        val society: com.mpcs.audit.core.model.domain.Society,
        val heads: List<Head>,
        val configs: List<com.mpcs.audit.core.model.domain.ScheduleRowConfig>,
        val openings: List<OpeningBalance>,
        val priors: List<PriorYearStatementLine>,
    )

    private data class PartB(
        val mps: List<MilkPurchase>,
        val mss: List<MilkSale>,
        val dbs: List<DayBookEntry>,
        val bks: List<BankEntry>,
        val unionPending: Money,
    )

    private data class PartC(
        val uls: List<com.mpcs.audit.core.model.domain.UnionLine>,
        val sis: List<com.mpcs.audit.core.model.domain.ScheduleInput>,
        val s6: List<com.mpcs.audit.core.model.domain.Schedule6Row>,
        val stocks: List<com.mpcs.audit.core.model.domain.StockItem>,
        val fds: List<com.mpcs.audit.core.model.domain.FixedDeposit>,
    )
}
