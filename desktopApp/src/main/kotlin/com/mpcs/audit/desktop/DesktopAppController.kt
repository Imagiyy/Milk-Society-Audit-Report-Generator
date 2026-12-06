package com.mpcs.audit.desktop

import com.mpcs.audit.core.data.desktop.DesktopFileSecurity
import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import com.mpcs.audit.core.data.desktop.MsarDesktopCodec
import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ReportExportRequest
import com.mpcs.audit.core.export.desktop.DesktopPdfReportExporter
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.usecases.port.AuditStoragePort
import com.mpcs.audit.core.usecases.rules.*
import com.mpcs.audit.core.usecases.security.PinAttemptGuard
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class DesktopUiState(
    val isInitializing: Boolean = true,
    val isLocked: Boolean = false,
    val hasPin: Boolean = false,
    val settings: AppSettings = AppSettings(appLanguage = AppLanguage.BILINGUAL),
    val currentRoute: DesktopNavRoute = DesktopNavRoute.SOCIETIES,
    val dismissedGuides: Set<DesktopNavRoute> = emptySet(),
    val societies: List<Society> = emptyList(),
    val selectedSocietyId: String? = null,
    val yearsForSociety: List<AuditYear> = emptyList(),
    val selectedYearId: String? = null,
    val auditInput: AuditInput? = null,
    val auditResult: AuditResult? = null,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
) {
    val selectedSociety: Society? get() = societies.firstOrNull { it.id == selectedSocietyId }
    val selectedYear: AuditYear? get() = yearsForSociety.firstOrNull { it.id == selectedYearId }
    val isYearLocked: Boolean get() = selectedYear?.isLocked == true
}

class DesktopAppController(
    private val storage: AuditStoragePort,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    val rules = AuditRulesEngine(storage)

    private val _state = MutableStateFlow(DesktopUiState())
    val state: StateFlow<DesktopUiState> = _state.asStateFlow()

    private var yearObserverJob: Job? = null
    private var auditInputJob: Job? = null
    private var lastActivityMs: Long = System.currentTimeMillis()
    private val pinAttemptGuard = PinAttemptGuard()

    init {
        scope.launch {
            val settings = storage.getOrCreateSettings(AppLanguage.BILINGUAL)
            val hasPin = storage.hasPinConfigured()
            _state.update {
                it.copy(
                    isInitializing = false,
                    settings = settings,
                    hasPin = hasPin,
                    isLocked = settings.appLockEnabled && hasPin,
                )
            }
        }
        scope.launch {
            storage.observeSocieties().distinctUntilChanged().collect { list ->
                _state.update { st ->
                    val activeId = st.selectedSocietyId?.takeIf { id -> list.any { it.id == id } }
                        ?: list.firstOrNull()?.id
                    if (activeId != st.selectedSocietyId && activeId != null) {
                        selectSocietyInternal(activeId)
                    }
                    st.copy(societies = list, selectedSocietyId = activeId)
                }
            }
        }
        scope.launch {
            storage.observeSettings(AppLanguage.BILINGUAL).distinctUntilChanged().collect { s ->
                _state.update { it.copy(settings = s) }
            }
        }
        scope.launch {
            storage.observeHasPinConfigured().distinctUntilChanged().collect { hasPin ->
                _state.update { it.copy(hasPin = hasPin) }
            }
        }
    }

    fun recordUserActivity() {
        lastActivityMs = System.currentTimeMillis()
    }

    fun checkIdleTimeout() {
        val st = _state.value
        if (st.settings.appLockEnabled && st.hasPin && !st.isLocked) {
            val elapsedSec = (System.currentTimeMillis() - lastActivityMs) / 1000
            if (elapsedSec >= st.settings.lockTimeoutSeconds) {
                _state.update { it.copy(isLocked = true) }
            }
        }
    }

    fun pinLockoutRemainingSeconds(): Long = pinAttemptGuard.remainingLockSeconds()

    suspend fun unlockWithPin(pin: String): Boolean {
        if (pinAttemptGuard.remainingLockSeconds() > 0L) return false
        val ok = storage.verifyAppPin(pin)
        if (ok) {
            pinAttemptGuard.recordSuccess()
            lastActivityMs = System.currentTimeMillis()
            _state.update { it.copy(isLocked = false, errorBanner = null) }
        } else {
            pinAttemptGuard.recordFailure()
        }
        return ok
    }

    fun lockNow() {
        if (_state.value.hasPin) {
            _state.update { it.copy(isLocked = true) }
        }
    }

    fun navigate(route: DesktopNavRoute) {
        recordUserActivity()
        _state.update { it.copy(currentRoute = route, errorBanner = null, statusBanner = null) }
    }

    fun dismissGuide(route: DesktopNavRoute) {
        _state.update { it.copy(dismissedGuides = it.dismissedGuides + route) }
    }

    fun clearBanners() {
        _state.update { it.copy(statusBanner = null, errorBanner = null) }
    }

    fun selectSociety(societyId: String) {
        recordUserActivity()
        _state.update { it.copy(selectedSocietyId = societyId, selectedYearId = null, auditInput = null, auditResult = null) }
        selectSocietyInternal(societyId)
    }

    private fun selectSocietyInternal(societyId: String) {
        scope.launch { runCatching { storage.ensureSystemHeads(societyId) } }
        yearObserverJob?.cancel()
        yearObserverJob = scope.launch {
            storage.observeYears(societyId).distinctUntilChanged().collect { years ->
                _state.update { st ->
                    val activeYearId = st.selectedYearId?.takeIf { id -> years.any { it.id == id } }
                        ?: years.firstOrNull()?.id
                    if (activeYearId != st.selectedYearId && activeYearId != null) {
                        observeYear(activeYearId)
                    }
                    st.copy(yearsForSociety = years, selectedYearId = activeYearId)
                }
            }
        }
    }

    fun selectYear(yearId: String) {
        recordUserActivity()
        _state.update { it.copy(selectedYearId = yearId) }
        observeYear(yearId)
    }

    private fun observeYear(yearId: String) {
        auditInputJob?.cancel()
        auditInputJob = scope.launch {
            storage.observeAuditInput(yearId).distinctUntilChanged().collect { input ->
                val result = input?.let {
                    withContext(computeDispatcher) { AuditEngine.compute(it) }
                }
                _state.update { it.copy(auditInput = input, auditResult = result) }
            }
        }
    }

    // ── Societies & Years ─────────────────────────────────────────────────────

    fun createSociety(code: String, nameEn: String, nameTa: String) = runAction {
        val now = System.currentTimeMillis()
        val soc = Society(
            id = UUID.randomUUID().toString(),
            code = code.trim().uppercase(),
            nameEn = nameEn.trim(),
            nameTa = nameTa.trim().ifBlank { nameEn.trim() },
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        storage.insertSociety(soc)
        storage.ensureSystemHeads(soc.id)
        selectSociety(soc.id)
        "Society ${soc.code} created."
    }

    fun createYear(societyId: String, label: String, startIso: String, endIso: String) = runAction {
        val now = System.currentTimeMillis()
        val year = AuditYear(
            id = UUID.randomUUID().toString(),
            societyId = societyId,
            label = label.trim(),
            startDateIso = startIso.trim(),
            endDateIso = endIso.trim(),
            status = AuditYearStatus.DRAFT,
            assumptions = AccountingAssumptions(),
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        storage.insertYear(year)
        selectYear(year.id)
        "Audit year ${year.label} created."
    }

    fun closeSelectedYear() = runAction {
        val yearId = _state.value.selectedYearId ?: error("No year selected")
        when (val res = rules.closeYear(yearId)) {
            CloseYearResult.Success -> "Year closed and locked."
            CloseYearResult.AlreadyClosed -> "Year is already closed."
            CloseYearResult.NotFound -> error("Year not found.")
            is CloseYearResult.BlockedByChecks -> error("Cannot close year. Failing checks: ${res.failingCheckIds.joinToString()}")
        }
    }

    fun reopenSelectedYear() = runAction {
        val yearId = _state.value.selectedYearId ?: error("No year selected")
        when (val res = rules.reopenYear(yearId)) {
            ReopenResult.Success -> "Year reopened to Draft."
            ReopenResult.NotClosed -> "Year is already open."
            ReopenResult.NotFound -> error("Year not found.")
            is ReopenResult.BlockedBySuccessor -> error("Blocked: successor year ${res.successorLabel} is closed.")
        }
    }

    fun carryForwardSelectedYear(newLabel: String, newStartIso: String, newEndIso: String) = runAction {
        val sourceId = _state.value.selectedYearId ?: error("No source year selected")
        val societyId = _state.value.selectedSocietyId ?: error("No society selected")
        val now = System.currentTimeMillis()
        val newYear = AuditYear(
            id = UUID.randomUUID().toString(),
            societyId = societyId,
            label = newLabel.trim(),
            startDateIso = newStartIso.trim(),
            endDateIso = newEndIso.trim(),
            status = AuditYearStatus.DRAFT,
            assumptions = AccountingAssumptions(),
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        when (rules.carryForwardYear(sourceId, newYear)) {
            is CarryForwardResult.Success -> {
                selectYear(newYear.id)
                "Carried forward to $newLabel."
            }
            CarryForwardResult.SourceNotClosed -> error("Close the source year before carrying forward.")
            CarryForwardResult.SourceNotFound -> error("Source year not found.")
        }
    }

    // ── Entry CRUD ────────────────────────────────────────────────────────────

    fun saveOpeningBalance(
        kind: OpeningKind,
        headId: String?,
        amountRaw: String,
        note: String = "",
        editingId: String? = null,
        isOtherSubHead: Boolean = false,
    ) = runYearAction { yearId ->
        val money = Money.parseOrNull(amountRaw) ?: error("Invalid amount: $amountRaw")
        val cleanNote = note.trim()
        val socId = _state.value.selectedSocietyId ?: error("No society selected")
        val requiresHead = kind in setOf(
            OpeningKind.SCH1_LAST_YEAR_DUE_C,
            OpeningKind.SCH2_LAST_YEAR_DUE_C,
            OpeningKind.SCH3_LAST_YEAR_DUE_C,
            OpeningKind.SCH4_CREDITOR_OB,
            OpeningKind.SCH5_DEBTOR_OB,
            OpeningKind.SCH6_PAYABLE_OB,
            OpeningKind.SCH7_RESERVE_OB,
            OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB,
        )
        val resolvedHeadId = when {
            isOtherSubHead -> {
                val sched = openingScheduleForKind(kind)
                if (sched != null) resolveOrCreateOtherHead(socId, sched, cleanNote).id else null
            }
            requiresHead -> {
                headId?.takeIf { it.isNotBlank() } ?: error("Select a sub-heading for ${kind.name}")
            }
            else -> headId?.takeIf { it.isNotBlank() }
        }
        val existing = when {
            editingId != null -> null
            resolvedHeadId == null -> _state.value.auditInput?.openingBalances
                ?.firstOrNull { it.kind == kind && it.headId == null }
            else -> _state.value.auditInput?.openingBalances
                ?.firstOrNull { it.kind == kind && it.headId == resolvedHeadId }
        }
        val ob = OpeningBalance(
            id = editingId ?: existing?.id ?: UUID.randomUUID().toString(),
            yearId = yearId,
            kind = kind,
            headId = resolvedHeadId,
            amount = money,
            note = cleanNote,
        )
        storage.saveOpeningBalance(yearId, ob)
        if (editingId != null) "Opening balance updated." else "Opening balance saved."
    }

    fun deleteOpeningBalance(obId: String) = runYearAction {
        storage.deleteOpeningBalanceById(obId)
        "Opening balance deleted."
    }

    private fun openingScheduleForKind(kind: OpeningKind): ScheduleId? = when (kind) {
        OpeningKind.SCH1_LAST_YEAR_DUE_C -> ScheduleId.SCH_1_TRADING_EXPENSES
        OpeningKind.SCH2_LAST_YEAR_DUE_C -> ScheduleId.SCH_2_EC_EXPENSES
        OpeningKind.SCH3_LAST_YEAR_DUE_C -> ScheduleId.SCH_3_MISC_INCOME
        OpeningKind.SCH4_CREDITOR_OB -> ScheduleId.SCH_4_SUNDRY_CREDITORS
        OpeningKind.SCH5_DEBTOR_OB -> ScheduleId.SCH_5_SUNDRY_DEBTORS
        OpeningKind.SCH6_PAYABLE_OB -> ScheduleId.SCH_6_NET_PROFIT_SHARE
        OpeningKind.SCH7_RESERVE_OB -> ScheduleId.SCH_7_RESERVES_FUNDS
        OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB -> ScheduleId.SCH_9_NON_STATUTORY_RESERVES
        OpeningKind.BANK_OB -> ScheduleId.BANK_ACCOUNT
        OpeningKind.FURNITURES_OB -> ScheduleId.FURNITURES
        OpeningKind.SHARE_INVESTMENT_OB -> ScheduleId.SHARE_INVESTMENTS
        else -> null
    }

    private suspend fun resolveOrCreateOtherHead(societyId: String, schedule: ScheduleId, note: String): Head {
        val targetEn = note.trim().ifBlank { "Other" }
        val targetTa = note.trim().ifBlank { "பிற" }
        val existing = storage.getHeads(societyId).firstOrNull {
            it.schedule == schedule && (it.nameEn.equals(targetEn, ignoreCase = true) || it.nameTa.equals(targetTa, ignoreCase = true))
        }
        if (existing != null) return existing
        val kind = when (schedule) {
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
        val created = Head(
            id = UUID.randomUUID().toString(),
            societyId = societyId,
            nameEn = targetEn,
            nameTa = targetTa,
            schedule = schedule,
            kind = kind,
            isSystem = false,
            sortOrder = 950,
            retainedOrPayable = if (schedule == ScheduleId.SCH_6_NET_PROFIT_SHARE) Sch6HeadType.PAYABLE else null,
            matchKey = targetEn.lowercase(),
        )
        rules.createManualHead(societyId, created)
        return storage.getHeads(societyId).first {
            it.schedule == schedule && it.nameEn.equals(targetEn, ignoreCase = true)
        }
    }

    fun saveMilkPurchase(
        headId: String,
        creditorHeadId: String,
        litresRaw: String,
        amountRaw: String,
        editingId: String? = null,
    ) = runYearAction { yearId ->
        val litres = Litres.parseOrNull(litresRaw) ?: error("Invalid litres: $litresRaw")
        val money = Money.parseOrNull(amountRaw) ?: error("Invalid amount: $amountRaw")
        storage.saveMilkPurchase(
            yearId,
            MilkPurchase(
                id = editingId ?: UUID.randomUUID().toString(),
                yearId = yearId,
                headId = headId,
                targetCreditorHeadId = creditorHeadId,
                litres = litres,
                amount = money,
            ),
        )
        if (editingId != null) "Milk purchase updated." else "Milk purchase saved."
    }

    fun deleteMilkPurchase(purchaseId: String) = runYearAction {
        storage.deleteMilkPurchase(purchaseId)
        "Milk purchase deleted."
    }

    fun saveMilkSale(
        saleType: MilkSaleType,
        headId: String,
        litresRaw: String,
        amountRaw: String,
        editingId: String? = null,
        customCounterTarget: MilkSaleCounterTarget? = null,
        customCounterHeadId: String? = null,
        bankHeadId: String? = null,
    ) = runYearAction { yearId ->
        val litres = Litres.parseOrNull(litresRaw) ?: error("Invalid litres: $litresRaw")
        val money = Money.parseOrNull(amountRaw) ?: error("Invalid amount: $amountRaw")
        val resolvedCounterTarget = if (saleType == MilkSaleType.OTHER) {
            customCounterTarget ?: _state.value.auditInput?.year?.assumptions?.defaultExtraMilkSaleCounterTarget
                ?: MilkSaleCounterTarget.CASH_DAYBOOK
        } else {
            null
        }
        val resolvedCounterHeadId = if (saleType == MilkSaleType.OTHER) customCounterHeadId else null
        storage.saveMilkSale(
            yearId,
            MilkSale(
                id = editingId ?: UUID.randomUUID().toString(),
                yearId = yearId,
                saleType = saleType,
                headId = headId,
                customCounterTarget = resolvedCounterTarget,
                customCounterHeadId = resolvedCounterHeadId,
                litres = litres,
                amount = money,
                bankHeadId = if (saleType == MilkSaleType.OTHER && resolvedCounterTarget == MilkSaleCounterTarget.BANK_CREDIT) bankHeadId else null,
            ),
        )
        if (editingId != null) "Milk sale updated." else "Milk sale saved."
    }

    fun deleteMilkSale(saleId: String) = runYearAction {
        storage.deleteMilkSale(saleId)
        "Milk sale deleted."
    }

    fun addDayBookEntry(
        part: DayBookPart,
        category: DayBookCategory,
        headId: String,
        amountRaw: String,
        note: String,
        customTargetSchedule: ScheduleId? = null,
        customTargetColumn: ScheduleColumn? = null,
        editingId: String? = null,
    ) =
        runYearAction { yearId ->
            val money = Money.parseOrNull(amountRaw) ?: error("Invalid amount: $amountRaw")
            val isOther = category == DayBookCategory.P2_OTHER || category == DayBookCategory.R1_OTHER
            val resolvedSched = if (isOther) {
                customTargetSchedule ?: error("Select target schedule for $category")
            } else null
            val resolvedCol = if (isOther) {
                customTargetColumn ?: ScheduleColumn.COL_A_PAID_OR_RECEIVED
            } else null
            storage.saveDayBookEntry(
                yearId,
                DayBookEntry(
                    id = editingId ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    part = part,
                    category = category,
                    headId = headId,
                    customTargetSchedule = resolvedSched,
                    customTargetColumn = resolvedCol,
                    amount = money,
                    note = note.trim(),
                ),
            )
            if (editingId != null) "Day Book entry updated." else "Day Book entry saved."
        }

    fun deleteDayBookEntry(entryId: String) = runYearAction {
        storage.deleteDayBookEntry(entryId)
        "Day Book entry deleted."
    }

    fun addBankEntry(
        side: BankSide,
        category: BankCategory,
        headId: String,
        amountRaw: String,
        note: String,
        bankHeadId: String? = null,
        customTargetSchedule: ScheduleId? = null,
        customTargetColumn: ScheduleColumn? = null,
    ) =
        runYearAction { yearId ->
            val money = Money.parseOrNull(amountRaw) ?: error("Invalid amount: $amountRaw")
            storage.saveBankEntry(
                yearId,
                BankEntry(
                    id = UUID.randomUUID().toString(),
                    yearId = yearId,
                    side = side,
                    category = category,
                    headId = headId,
                    customTargetSchedule = customTargetSchedule,
                    customTargetColumn = customTargetColumn,
                    amount = money,
                    note = note.trim(),
                    bankHeadId = bankHeadId,
                ),
            )
            "Bank entry saved."
        }

    fun addBankAccount(nameEn: String, nameTa: String = nameEn) =
        addManualHead(ScheduleId.BANK_ACCOUNT, HeadKind.BANK_ACCOUNT, nameEn.ifBlank { nameTa }, nameTa.ifBlank { nameEn })

    fun deleteBankEntry(entryId: String) = runYearAction {
        storage.deleteBankEntry(entryId)
        "Bank entry deleted."
    }

    fun saveUnionPendingDue(amountRaw: String) = runYearAction { yearId ->
        val money = Money.parseOrNull(amountRaw) ?: error("Invalid amount: $amountRaw")
        storage.saveUnionConfig(yearId, mapOf("unionPendingDuePaise" to money.paise.toString()))
        "Union pending due updated."
    }

    fun saveUnionLine(
        section: UnionSection,
        direction: UnionDirection,
        category: UnionLineCategory,
        headId: String,
        amountRaw: String,
        editingId: String? = null,
        splitNumerator: Int? = null,
        splitDenominator: Int? = null,
        memberHeadId: String? = null,
        societyHeadId: String? = null,
        customTargetSchedule: ScheduleId? = null,
        customTargetHeadId: String? = null,
        customTargetColumn: ScheduleColumn? = null,
    ) = runYearAction { yearId ->
        val money = Money.parseOrNull(amountRaw) ?: error("Invalid amount: $amountRaw")
        storage.saveUnionLine(
            yearId,
            UnionLine(
                id = editingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                yearId = yearId,
                section = section,
                direction = direction,
                category = category,
                headId = headId,
                amount = money,
                splitNumerator = splitNumerator,
                splitDenominator = splitDenominator,
                memberHeadId = memberHeadId,
                societyHeadId = societyHeadId,
                customTargetSchedule = customTargetSchedule,
                customTargetHeadId = customTargetHeadId,
                customTargetColumn = customTargetColumn,
            ),
        )
        if (editingId != null) "Union line updated." else "Union line added."
    }

    fun addUnionLine(section: UnionSection, direction: UnionDirection, category: UnionLineCategory, headId: String, amountRaw: String) =
        saveUnionLine(section, direction, category, headId, amountRaw)

    fun deleteUnionLine(lineId: String) = runYearAction {
        storage.deleteUnionLine(lineId)
        "Union line deleted."
    }

    fun saveScheduleInput(schedule: ScheduleId, headId: String, column: ScheduleColumn, amountRaw: String) =
        runYearAction { yearId ->
            val money = Money.parseOrNull(amountRaw) ?: error("Invalid amount: $amountRaw")
            val existingId = storage.getAuditInput(yearId)?.scheduleInputs
                ?.firstOrNull { it.schedule == schedule && it.headId == headId && it.column == column }
                ?.id
            storage.saveScheduleInput(
                yearId,
                ScheduleInput(
                    id = existingId ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    schedule = schedule,
                    headId = headId,
                    column = column,
                    amount = money,
                ),
            )
            "Schedule entry saved."
        }

    fun saveSchedule9Row(headId: String, obARaw: String, madeBRaw: String, releasedCRaw: String) =
        runYearAction { yearId ->
            val obA = Money.parseOrNull(obARaw.ifBlank { "0" }) ?: error("Invalid Opening A amount")
            val madeB = Money.parseOrNull(madeBRaw.ifBlank { "0" }) ?: error("Invalid Reservation made B amount")
            val releasedC = Money.parseOrNull(releasedCRaw.ifBlank { "0" }) ?: error("Invalid Reservation released C amount")
            val input = storage.getAuditInput(yearId)
            val existingOb = input?.openingBalances?.firstOrNull {
                it.kind == OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB && it.headId == headId
            }
            if (obA.isZero && existingOb != null) {
                storage.deleteOpeningBalanceById(existingOb.id)
            } else if (!obA.isZero) {
                storage.saveOpeningBalance(
                    yearId,
                    OpeningBalance(
                        id = existingOb?.id ?: UUID.randomUUID().toString(),
                        yearId = yearId,
                        kind = OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB,
                        headId = headId,
                        amount = obA,
                    ),
                )
            }
            val existingB = input?.scheduleInputs?.firstOrNull {
                it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES &&
                    it.headId == headId &&
                    it.column == ScheduleColumn.COL_9B_RESERVATION_MADE
            }
            storage.saveScheduleInput(
                yearId,
                ScheduleInput(
                    id = existingB?.id ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                    headId = headId,
                    column = ScheduleColumn.COL_9B_RESERVATION_MADE,
                    amount = madeB,
                ),
            )
            val existingC = input?.scheduleInputs?.firstOrNull {
                it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES &&
                    it.headId == headId &&
                    it.column == ScheduleColumn.COL_9C_RESERVATION_RELEASED
            }
            storage.saveScheduleInput(
                yearId,
                ScheduleInput(
                    id = existingC?.id ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                    headId = headId,
                    column = ScheduleColumn.COL_9C_RESERVATION_RELEASED,
                    amount = releasedC,
                ),
            )
            "Schedule 9 Non-Statutory Reserve saved."
        }

    fun savePriorBsNonStatutoryReserves(amountRaw: String) = runYearAction { yearId ->
        val money = Money.parseOrNull(amountRaw.ifBlank { "0" }) ?: error("Invalid Prior Non-Statutory Reserves amount")
        val existing = storage.getAuditInput(yearId)?.priorYearStatements?.firstOrNull {
            it.statementType == PriorStatementType.BS_LIABILITIES &&
                it.lineKey == StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES
        }
        storage.savePriorYearLine(
            yearId,
            PriorYearStatementLine(
                id = existing?.id ?: UUID.randomUUID().toString(),
                yearId = yearId,
                statementType = PriorStatementType.BS_LIABILITIES,
                lineKey = StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES,
                labelEn = "Non-Statutory Reserves",
                labelTa = "சட்டப்பூர்வமற்ற காப்பு நிதிகள்",
                sortOrder = existing?.sortOrder ?: 90,
                amount = money,
            ),
        )
        "Prior BS Non-Statutory Reserves saved."
    }

    fun upsertPriorStatementLine(
        statementType: PriorStatementType,
        lineKey: String,
        labelEn: String,
        labelTa: String,
        amountRaw: String,
        headId: String? = null,
        editingId: String? = null,
    ) = runYearAction { yearId ->
        val money = Money.parseOrNull(amountRaw.ifBlank { "0" }) ?: error("Invalid prior amount: $amountRaw")
        val existingList = storage.getAuditInput(yearId)?.priorYearStatements.orEmpty()
        val matched = editingId?.let { eid -> existingList.firstOrNull { it.id == eid } }
            ?: existingList.firstOrNull { it.statementType == statementType && it.lineKey == lineKey }
        storage.savePriorYearLine(
            yearId,
            PriorYearStatementLine(
                id = matched?.id ?: UUID.randomUUID().toString(),
                yearId = yearId,
                statementType = statementType,
                headId = headId ?: matched?.headId,
                lineKey = lineKey,
                labelEn = labelEn.trim().ifBlank { lineKey },
                labelTa = labelTa.trim().ifBlank { labelEn.trim().ifBlank { lineKey } },
                sortOrder = matched?.sortOrder ?: 50,
                amount = money,
            ),
        )
        "Prior year statement updated."
    }

    fun addManualHead(schedule: ScheduleId, kind: HeadKind, nameEn: String, nameTa: String) = runAction {
        val societyId = _state.value.selectedSocietyId ?: error("No society selected")
        val head = Head(
            id = UUID.randomUUID().toString(),
            societyId = societyId,
            nameEn = nameEn.trim(),
            nameTa = nameTa.trim().ifBlank { nameEn.trim() },
            schedule = schedule,
            kind = kind,
            isSystem = false,
            sortOrder = 900,
            matchKey = nameEn.trim().lowercase(),
        )
        when (rules.createManualHead(societyId, head)) {
            is CreateHeadResult.Success -> "Head '${head.nameEn}' created."
            CreateHeadResult.Duplicate -> error("Head '${head.nameEn}' already exists in $schedule.")
        }
    }

    fun saveStockItem(
        headId: String,
        nameEn: String,
        nameTa: String,
        qtyRaw: String,
        rateRaw: String,
        isOpening: Boolean,
        editingId: String? = null,
    ) = runYearAction { yearId ->
        val rate = Money.parseOrNull(rateRaw) ?: error("Invalid rate: $rateRaw")
        val qtyScaled = ((qtyRaw.trim().toDoubleOrNull() ?: error("Invalid qty")) * 100.0).toLong()
        val value = Money((qtyScaled * rate.paise) / 100L)
        storage.saveStockItem(
            yearId,
            StockItem(
                id = editingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                yearId = yearId,
                headId = headId,
                nameEn = nameEn.trim(),
                nameTa = nameTa.trim().ifBlank { nameEn.trim() },
                quantityScaled = qtyScaled,
                rate = rate,
                value = value,
                isOpening = isOpening,
            ),
        )
        if (editingId != null) "Stock item updated." else "Stock item saved."
    }

    fun deleteStockItem(itemId: String) = runYearAction {
        storage.deleteStockItem(itemId)
        "Stock item deleted."
    }

    fun saveFixedDeposit(
        headId: String,
        bankName: String,
        fdNumber: String,
        obRaw: String,
        placedRaw: String,
        maturedRaw: String,
        editingId: String? = null,
        customSubHeadNote: String? = null,
    ) = runYearAction { yearId ->
        val societyId = _state.value.selectedSocietyId ?: error("No society selected")
        val resolvedHeadId = if (!customSubHeadNote.isNullOrBlank()) {
            resolveOrCreateOtherHead(societyId, ScheduleId.SCH_8_FIXED_DEPOSITS, customSubHeadNote).id
        } else {
            headId.ifBlank {
                storage.getHeads(societyId).firstOrNull { it.systemKey == SystemHeadKeys.SCH8_FIXED_DEPOSIT }?.id
                    ?: storage.getHeads(societyId).firstOrNull { it.schedule == ScheduleId.SCH_8_FIXED_DEPOSITS }?.id
                    ?: error("No Schedule 8 Fixed Deposit head available")
            }
        }
        storage.saveFixedDeposit(
            yearId,
            FixedDeposit(
                id = editingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                yearId = yearId,
                headId = resolvedHeadId,
                bankName = bankName.trim(),
                fdNumber = fdNumber.trim(),
                ob = Money.parseOrNull(obRaw) ?: Money.ZERO,
                placed = Money.parseOrNull(placedRaw) ?: Money.ZERO,
                matured = Money.parseOrNull(maturedRaw) ?: Money.ZERO,
            ),
        )
        if (editingId != null) "Fixed Deposit updated." else "Fixed Deposit saved."
    }

    fun deleteFixedDeposit(fdId: String) = runYearAction {
        storage.deleteFixedDeposit(fdId)
        "Fixed Deposit deleted."
    }

    fun saveManualAdjustments(depRaw: String, provRaw: String, liabRaw: String) = runYearAction { yearId ->
        storage.saveManualAdjustments(
            yearId,
            ManualAdjustments(
                yearId = yearId,
                depreciation = Money.parseOrNull(depRaw) ?: Money.ZERO,
                otherProvisions = Money.parseOrNull(provRaw) ?: Money.ZERO,
                otherLiabilities = Money.parseOrNull(liabRaw) ?: Money.ZERO,
            ),
        )
        "Manual adjustments saved."
    }

    // ── Settings, Backup & Export ─────────────────────────────────────────────

    fun setAppLanguage(lang: AppLanguage) = runAction {
        val updated = _state.value.settings.copy(appLanguage = lang, reportLanguage = lang)
        storage.saveSettings(updated)
        "Language switched to ${lang.name}."
    }

    fun toggleTamilNumerals(enabled: Boolean) = runAction {
        storage.saveSettings(_state.value.settings.copy(showTamilNumerals = enabled))
        "Tamil numerals ${if (enabled) "enabled" else "disabled"}."
    }

    fun setPin(pin: String) = runAction {
        storage.setAppPin(pin)
        storage.saveSettings(_state.value.settings.copy(appLockEnabled = true))
        "App Lock PIN enabled."
    }

    fun clearPin() = runAction {
        storage.clearAppPin()
        "App Lock PIN removed."
    }

    fun importMsarFile(file: File, password: String?) = runAction {
        val bundle = withContext(ioDispatcher) { MsarDesktopCodec.readFromFile(file, password) }
        if (storage is DesktopSqliteStorage) {
            storage.importBundle(bundle)
        } else {
            storage.importMsar(file.absolutePath, password).getOrThrow()
        }
        selectSociety(bundle.input.society.id)
        selectYear(bundle.input.year.id)
        "Imported ${bundle.input.society.code} (${bundle.input.year.label})."
    }

    fun exportMsarFile(file: File, password: String?) = runAction {
        val yearId = _state.value.selectedYearId ?: error("Select a society & year first.")
        if (storage is DesktopSqliteStorage) {
            storage.exportYearMsar(yearId, file, password)
        } else {
            storage.exportMsar(file.absolutePath, password).getOrThrow()
        }
        "Exported backup to ${file.name}"
    }

    fun exportReportPdf(outputFile: File, scopeEnum: ExportScope, lang: AppLanguage, allowDraft: Boolean) = runAction {
        val input = _state.value.auditInput ?: error("No audit year loaded.")
        val result = _state.value.auditResult ?: error("Audit not computed.")
        val req = ReportExportRequest(
            input = input,
            result = result,
            reportLanguage = lang,
            settings = _state.value.settings,
            allowDraftWhenFailingChecks = allowDraft,
            scope = scopeEnum,
        )
        withContext(ioDispatcher) {
            DesktopPdfReportExporter.exportPdf(req, outputFile)
            DesktopFileSecurity.restrictFileToOwner(outputFile)
        }
        "PDF exported: ${outputFile.absolutePath}"
    }

    fun exportReportXlsx(outputFile: File, scopeEnum: ExportScope, lang: AppLanguage, allowDraft: Boolean) = runAction {
        val input = _state.value.auditInput ?: error("No audit year loaded.")
        val result = _state.value.auditResult ?: error("Audit not computed.")
        val req = ReportExportRequest(
            input = input,
            result = result,
            reportLanguage = lang,
            settings = _state.value.settings,
            allowDraftWhenFailingChecks = allowDraft,
            scope = scopeEnum,
        )
        withContext(ioDispatcher) {
            DesktopPdfReportExporter.exportXlsx(req, outputFile)
            DesktopFileSecurity.restrictFileToOwner(outputFile)
        }
        "Excel exported: ${outputFile.absolutePath}"
    }

    private fun runYearAction(block: suspend (yearId: String) -> String) = runAction {
        val yearId = _state.value.selectedYearId ?: error("Select an audit year first.")
        rules.assertYearEditable(yearId)
        block(yearId)
    }

    private fun runAction(block: suspend () -> String) {
        recordUserActivity()
        scope.launch {
            runCatching { block() }
                .onSuccess { msg -> _state.update { it.copy(statusBanner = msg, errorBanner = null) } }
                .onFailure { err -> _state.update { it.copy(errorBanner = err.message ?: err.toString(), statusBanner = null) } }
        }
    }

    fun shutdown() {
        yearObserverJob?.cancel()
        auditInputJob?.cancel()
    }
}

