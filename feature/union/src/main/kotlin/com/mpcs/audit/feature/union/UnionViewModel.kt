package com.mpcs.audit.feature.union

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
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
import javax.inject.Inject

sealed interface UnionEvent {
    data class Deleted(val label: String) : UnionEvent
    data class Error(val message: String) : UnionEvent
}

@HiltViewModel
class UnionViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)
    private var lastDeleted: UnionLine? = null

    private val _events = MutableSharedFlow<UnionEvent>()
    val events = _events.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }

    fun savePendingDue(amount: Money) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.saveUnionPendingDue(yearId, amount)
            }.onFailure { err ->
                _events.emit(UnionEvent.Error(err.message ?: "Unable to save pending due"))
            }
        }
    }

    fun saveUnionLine(line: UnionLine) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.saveUnionLine(line.copy(yearId = yearId))
            }.onFailure { err ->
                _events.emit(UnionEvent.Error(err.message ?: "Unable to save Union line"))
            }
        }
    }

    fun deleteUnionLine(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                val removed = useCases.deleteUnionLine(yearId, id)
                if (removed != null) {
                    lastDeleted = removed
                    _events.emit(UnionEvent.Deleted(label))
                }
            }.onFailure { err ->
                _events.emit(UnionEvent.Error(err.message ?: "Unable to delete Union line"))
            }
        }
    }

    fun undoDelete() {
        val removed = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch {
            runCatching {
                useCases.saveUnionLine(removed)
            }.onFailure { err ->
                _events.emit(UnionEvent.Error(err.message ?: "Unable to restore Union line"))
            }
        }
    }

    fun describeCategoryPosting(category: UnionLineCategory): List<String> =
        useCases.describeUnionCategoryPosting(category)

    fun categoryPostingSummary(category: UnionLineCategory): Pair<String, String> =
        useCases.unionPostingSummary(category)

    fun previewSplit(totalAmount: Money, xMemberNum: Int, yDenominator: Int): Pair<Money, Money> =
        useCases.previewUnionSplit(totalAmount, xMemberNum, yDenominator)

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

    fun tracesForSourceIds(sourceIds: Set<String>): List<PostingLine> {
        val result = liveState.value?.result ?: return emptyList()
        return result.postingLines.filter { it.sourceEntryId in sourceIds }
    }

    fun tracesForTargetArea(area: com.mpcs.audit.core.model.domain.PostingTargetArea): List<PostingLine> {
        val result = liveState.value?.result ?: return emptyList()
        return result.postingLines.filter { it.targetArea == area }
    }
}

