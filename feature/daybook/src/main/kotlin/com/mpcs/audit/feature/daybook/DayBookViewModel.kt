package com.mpcs.audit.feature.daybook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.AutoDayBookRow
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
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

sealed interface DayBookEvent {
    data class Deleted(val label: String) : DayBookEvent
}

@HiltViewModel
class DayBookViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)
    private var lastDeleted: DayBookEntry? = null

    private val _events = MutableSharedFlow<DayBookEvent>()
    val events = _events.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }

    fun autoRows(isReceipt: Boolean): List<AutoDayBookRow> {
        val state = liveState.value ?: return emptyList()
        return useCases.extractAutoDayBookRows(state.input, state.result, isReceipt)
    }

    fun saveEntry(
        editingId: String?,
        part: DayBookPart,
        category: DayBookCategory,
        headId: String,
        customTargetSchedule: ScheduleId?,
        customTargetColumn: ScheduleColumn?,
        amount: Money,
        note: String,
    ) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            useCases.saveDayBookEntry(
                DayBookEntry(
                    id = editingId ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    part = part,
                    category = category,
                    headId = headId,
                    customTargetSchedule = customTargetSchedule,
                    customTargetColumn = customTargetColumn,
                    amount = amount,
                    note = note,
                ),
            )
        }
    }

    fun deleteEntry(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            val removed = useCases.deleteDayBookEntry(yearId, id)
            if (removed != null) {
                lastDeleted = removed
                _events.emit(DayBookEvent.Deleted(label))
            }
        }
    }

    fun undoDelete() {
        val removed = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch {
            useCases.saveDayBookEntry(removed)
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

