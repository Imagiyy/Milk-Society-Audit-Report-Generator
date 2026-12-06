package com.mpcs.audit.feature.opening

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.data.usecase.PriorYearImportSummary
import com.mpcs.audit.core.data.usecase.UnmatchedOldHead
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.types.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed interface OpeningEvent {
    data class Imported(val matched: Int, val unmatched: Int) : OpeningEvent
    data class DeletedOpening(val label: String) : OpeningEvent
}

@HiltViewModel
class OpeningViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)
    private var lastDeletedOpening: OpeningBalance? = null
    private var lastDeletedStock: StockItem? = null
    private var lastDeletedFd: FixedDeposit? = null

    private val _unmatchedHeads = MutableStateFlow<List<UnmatchedOldHead>>(emptyList())
    val unmatchedHeads: StateFlow<List<UnmatchedOldHead>> = _unmatchedHeads.asStateFlow()

    private val _events = MutableSharedFlow<OpeningEvent>()
    val events = _events.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { id -> useCases.observeLiveAudit(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val otherYearsInSociety: StateFlow<List<AuditYear>> = liveState
        .filterNotNull()
        .flatMapLatest { state -> useCases.observeYearsForSociety(state.input.society.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) {
            yearIdFlow.value = yearId
        }
    }

    fun saveScalar(kind: OpeningKind, rawAmount: String, note: String = "", headId: String? = null) {
        val yearId = yearIdFlow.value ?: return
        val money = if (rawAmount.isBlank()) Money.ZERO else Money.parseOrNull(rawAmount) ?: return
        viewModelScope.launch {
            useCases.saveScalarOpeningBalance(yearId, kind, money, note, headId)
        }
    }

    suspend fun createBankAccount(nameEn: String, nameTa: String): Head? {
        val socId = liveState.value?.input?.society?.id ?: return null
        return useCases.createBankAccount(socId, nameEn, nameTa)
    }

    suspend fun deleteBankAccount(headId: String): String? =
        try {
            useCases.deleteHeadSafely(headId)
            null
        } catch (ex: Exception) {
            ex.message ?: "Bank account is in use"
        }

    fun saveHeadOpening(id: String?, kind: OpeningKind, headId: String, amount: Money, note: String = "") {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            useCases.upsertHeadOpeningBalance(id, yearId, kind, headId, amount, note)
        }
    }

    fun saveOtherScheduleOpening(id: String?, kind: OpeningKind, schedule: ScheduleId, note: String, amount: Money) {
        val yearId = yearIdFlow.value ?: return
        val socId = liveState.value?.input?.society?.id ?: return
        viewModelScope.launch {
            val head = useCases.resolveOrCreateOtherHead(socId, schedule, note)
            useCases.upsertHeadOpeningBalance(id, yearId, kind, head.id, amount, note)
        }
    }

    fun deleteHeadOpening(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            val removed = useCases.deleteOpeningBalance(yearId, id)
            if (removed != null) {
                lastDeletedOpening = removed
                lastDeletedStock = null
                lastDeletedFd = null
                _events.emit(OpeningEvent.DeletedOpening(label))
            }
        }
    }

    fun saveOpeningStock(headId: String, nameEn: String, nameTa: String, qtyScaled: Long, rate: Money, value: Money, editingId: String? = null) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            useCases.saveStockItem(
                StockItem(
                    id = editingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    headId = headId,
                    nameEn = nameEn,
                    nameTa = nameTa,
                    quantityScaled = qtyScaled,
                    rate = rate,
                    value = value,
                    isOverrideValue = true,
                    isOpening = true,
                ),
            )
        }
    }

    fun deleteOpeningStock(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            val removed = useCases.deleteStockItem(yearId, id)
            if (removed != null) {
                lastDeletedStock = removed
                lastDeletedOpening = null
                lastDeletedFd = null
                _events.emit(OpeningEvent.DeletedOpening(label))
            }
        }
    }

    fun saveOpeningFd(bankName: String, fdNumber: String, ob: Money, editingId: String? = null, headId: String? = null) {
        val yearId = yearIdFlow.value ?: return
        val heads = liveState.value?.input?.heads ?: return
        val fdHead = (headId?.let { id -> heads.firstOrNull { it.id == id } }
            ?: heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH8_FIXED_DEPOSIT }
            ?: heads.firstOrNull { it.schedule == ScheduleId.SCH_8_FIXED_DEPOSITS })
            ?: return
        viewModelScope.launch {
            useCases.saveFixedDeposit(
                FixedDeposit(
                    id = editingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    headId = fdHead.id,
                    bankName = bankName,
                    fdNumber = fdNumber,
                    ob = ob,
                    placed = Money.ZERO,
                    matured = Money.ZERO,
                ),
            )
        }
    }

    fun deleteOpeningFd(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            val removed = useCases.deleteFixedDeposit(yearId, id)
            if (removed != null) {
                lastDeletedFd = removed
                lastDeletedOpening = null
                lastDeletedStock = null
                _events.emit(OpeningEvent.DeletedOpening(label))
            }
        }
    }

    fun undoLastDelete() {
        viewModelScope.launch {
            lastDeletedOpening?.let {
                useCases.restoreOpeningBalance(it)
                lastDeletedOpening = null
            }
            lastDeletedStock?.let {
                useCases.saveStockItem(it)
                lastDeletedStock = null
            }
            lastDeletedFd?.let {
                useCases.saveFixedDeposit(it)
                lastDeletedFd = null
            }
        }
    }

    fun importFromPreviousYear(sourceYearId: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            val summary: PriorYearImportSummary = useCases.importFromPreviousYear(yearId, sourceYearId)
            _unmatchedHeads.value = summary.unmatchedOldHeads
            _events.emit(OpeningEvent.Imported(summary.matchedCount, summary.unmatchedOldHeads.size))
        }
    }

    fun mapOldHeadToExisting(unmatched: UnmatchedOldHead, targetHeadId: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            useCases.resolveUnmatchedOldHead(yearId, unmatched, targetHeadId)
            _unmatchedHeads.value = _unmatchedHeads.value.filterNot {
                it.sourceMatchKey == unmatched.sourceMatchKey && it.openingKind == unmatched.openingKind
            }
        }
    }

    fun createAndMapOldHead(unmatched: UnmatchedOldHead, nameEn: String, nameTa: String) {
        val yearId = yearIdFlow.value ?: return
        val societyId = liveState.value?.input?.society?.id ?: return
        viewModelScope.launch {
            val created = useCases.createManualHead(
                societyId = societyId,
                nameEn = nameEn,
                nameTa = nameTa,
                primarySchedule = unmatched.targetSchedule,
            )
            useCases.resolveUnmatchedOldHead(yearId, unmatched, created.id)
            _unmatchedHeads.value = _unmatchedHeads.value.filterNot {
                it.sourceMatchKey == unmatched.sourceMatchKey && it.openingKind == unmatched.openingKind
            }
        }
    }

    suspend fun createManualHead(
        nameEn: String,
        nameTa: String,
        primarySchedule: ScheduleId,
        extraSchedules: List<ScheduleId>,
        sch6Type: Sch6HeadType?,
    ): Head? {
        val socId = liveState.value?.input?.society?.id ?: return null
        return useCases.createManualHead(socId, nameEn, nameTa, primarySchedule, extraSchedules, sch6Type)
    }

    fun savePriorStatementLine(
        type: PriorStatementType,
        labelEn: String,
        labelTa: String,
        amount: Money,
        editingId: String? = null,
        lineKeyOverride: String? = null,
    ) {
        val yearId = yearIdFlow.value ?: return
        val resolvedKey = lineKeyOverride?.takeIf { it.isNotBlank() }
            ?: if (type == PriorStatementType.BS_LIABILITIES &&
                (
                    labelEn.trim().equals("Non-Statutory Reserves", ignoreCase = true) ||
                        labelTa.trim() == "சட்டப்பூர்வமற்ற காப்பு நிதிகள்"
                    )
            ) {
                com.mpcs.audit.core.model.domain.StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES
            } else {
                "manual_${UUID.randomUUID()}"
            }
        viewModelScope.launch {
            useCases.savePriorStatementLine(
                PriorYearStatementLine(
                    id = editingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    statementType = type,
                    lineKey = resolvedKey,
                    labelEn = labelEn,
                    labelTa = labelTa,
                    sortOrder = 999,
                    amount = amount,
                ),
            )
        }
    }

    fun deletePriorStatementLine(id: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            useCases.deletePriorStatementLine(yearId, id)
        }
    }
}

