package com.mpcs.audit.feature.bank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.types.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed interface BankEvent {
    data class Deleted(val label: String) : BankEvent
}

@HiltViewModel
class BankViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)
    private var lastDeleted: BankEntry? = null

    private val _events = MutableSharedFlow<BankEvent>()
    val events = _events.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }

    fun saveEntry(
        editingId: String?,
        side: BankSide,
        category: BankCategory,
        headId: String,
        customTargetSchedule: ScheduleId?,
        customTargetColumn: ScheduleColumn?,
        amount: Money,
        note: String,
        bankHeadId: String? = null,
    ) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            useCases.saveBankEntry(
                BankEntry(
                    id = editingId ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    side = side,
                    category = category,
                    headId = headId,
                    customTargetSchedule = customTargetSchedule,
                    customTargetColumn = customTargetColumn,
                    amount = amount,
                    note = note,
                    bankHeadId = bankHeadId,
                ),
            )
        }
    }

    fun autoRows(isDebit: Boolean, bankHeadId: String? = null): List<com.mpcs.audit.core.data.usecase.AutoDayBookRow> {
        val s = liveState.value ?: return emptyList()
        return useCases.extractAutoBankRows(s.input, s.result, isDebit, bankHeadId)
    }

    suspend fun createBankAccount(nameEn: String, nameTa: String): com.mpcs.audit.core.model.domain.Head? {
        val socId = liveState.value?.input?.society?.id ?: return null
        return useCases.createBankAccount(socId, nameEn, nameTa)
    }

    fun deleteEntry(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            val removed = useCases.deleteBankEntry(yearId, id)
            if (removed != null) {
                lastDeleted = removed
                _events.emit(BankEvent.Deleted(label))
            }
        }
    }

    fun undoDelete() {
        val removed = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch {
            useCases.saveBankEntry(removed)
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

    fun tracesForIds(traceIds: List<String>): List<PostingLine> {
        val res = liveState.value?.result ?: return emptyList()
        return useCases.resolveTraces(traceIds, res)
    }
}

