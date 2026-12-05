package com.mpcs.audit.feature.schedules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.data.usecase.Sch6CapExceededException
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StockItem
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

sealed interface SchedulesEvent {
    data class DeletedSchedule6Row(val label: String) : SchedulesEvent
    data class DeletedFd(val label: String) : SchedulesEvent
    data class DeletedStock(val label: String) : SchedulesEvent
    data object ManualAdjustmentsSaved : SchedulesEvent
    data class Error(val message: String) : SchedulesEvent
}

@HiltViewModel
class SchedulesViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)
    private var lastDeletedSch6: Schedule6Row? = null
    private var lastDeletedFd: FixedDeposit? = null
    private var lastDeletedStock: StockItem? = null

    private val _events = MutableSharedFlow<SchedulesEvent>()
    val events = _events.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }

    fun saveDueColB(schedule: ScheduleId, headId: String, amount: Money) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.saveScheduleDueColB(yearId, schedule, headId, amount)
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to save Col B due"))
            }
        }
    }

    fun saveSchedule9Row(headId: String, openingObA: Money, madeB: Money, releasedC: Money) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.saveSchedule9Values(yearId, headId, openingObA, madeB, releasedC)
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to save Schedule 9 reserve"))
            }
        }
    }

    fun saveLfNumber(schedule: ScheduleId, headId: String, lfNumber: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.saveScheduleLfNumber(yearId, schedule, headId, lfNumber)
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to save LF number"))
            }
        }
    }

    suspend fun saveSch6BaseOverrideResult(baseAmount: Money?): String? {
        val yearId = yearIdFlow.value ?: return "Year not loaded"
        return try {
            useCases.saveSch6BaseOverride(yearId, baseAmount)
            null
        } catch (ex: Sch6CapExceededException) {
            "EXCESS:${ex.cap.paise}:${ex.excess.paise}"
        } catch (ex: Throwable) {
            ex.message ?: "Unable to update Schedule 6 Base Profit"
        }
    }

    suspend fun saveSchedule6RowResult(row: Schedule6Row): String? {
        val yearId = yearIdFlow.value ?: return "Year not loaded"
        return try {
            useCases.saveSchedule6Row(row.copy(yearId = yearId))
            null
        } catch (ex: Sch6CapExceededException) {
            "EXCESS:${ex.cap.paise}:${ex.excess.paise}"
        } catch (ex: Throwable) {
            ex.message ?: "Unable to save Schedule 6 allocation"
        }
    }

    fun deleteSchedule6Row(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                val removed = useCases.deleteSchedule6Row(yearId, id)
                if (removed != null) {
                    lastDeletedSch6 = removed
                    _events.emit(SchedulesEvent.DeletedSchedule6Row(label))
                }
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to delete Schedule 6 row"))
            }
        }
    }

    fun undoDeleteSchedule6Row() {
        val removed = lastDeletedSch6 ?: return
        lastDeletedSch6 = null
        viewModelScope.launch {
            runCatching {
                useCases.saveSchedule6Row(removed)
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to restore Schedule 6 row"))
            }
        }
    }

    fun saveFixedDeposit(fd: FixedDeposit) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.saveFixedDeposit(fd.copy(yearId = yearId))
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to save Fixed Deposit"))
            }
        }
    }

    fun deleteFixedDeposit(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                val removed = useCases.deleteFixedDeposit(yearId, id)
                if (removed != null) {
                    lastDeletedFd = removed
                    _events.emit(SchedulesEvent.DeletedFd(label))
                }
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to delete Fixed Deposit"))
            }
        }
    }

    fun undoDeleteFixedDeposit() {
        val removed = lastDeletedFd ?: return
        lastDeletedFd = null
        viewModelScope.launch {
            runCatching { useCases.saveFixedDeposit(removed) }
        }
    }

    fun saveStockItem(item: StockItem) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.saveStockItem(item.copy(yearId = yearId))
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to save stock item"))
            }
        }
    }

    fun deleteStockItem(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                val removed = useCases.deleteStockItem(yearId, id)
                if (removed != null) {
                    lastDeletedStock = removed
                    _events.emit(SchedulesEvent.DeletedStock(label))
                }
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to delete stock item"))
            }
        }
    }

    fun undoDeleteStockItem() {
        val removed = lastDeletedStock ?: return
        lastDeletedStock = null
        viewModelScope.launch {
            runCatching { useCases.saveStockItem(removed) }
        }
    }

    fun saveManualAdjustments(depreciation: Money, otherProvisions: Money, otherLiabilities: Money) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.saveManualAdjustments(
                    ManualAdjustments(
                        yearId = yearId,
                        depreciation = depreciation,
                        otherProvisions = otherProvisions,
                        otherLiabilities = otherLiabilities,
                    ),
                )
                _events.emit(SchedulesEvent.ManualAdjustmentsSaved)
            }.onFailure { err ->
                _events.emit(SchedulesEvent.Error(err.message ?: "Unable to save manual adjustments"))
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

    fun tracesForIds(traceIds: List<String>): List<PostingLine> {
        val result = liveState.value?.result ?: return emptyList()
        return useCases.resolveTraces(traceIds, result)
    }

    fun tracesForScheduleColumn(
        scheduleId: ScheduleId,
        headId: String?,
        column: ScheduleColumn?,
        fallbackTraceIds: List<String>,
    ): List<PostingLine> {
        val result = liveState.value?.result ?: return emptyList()
        val area = when (scheduleId) {
            ScheduleId.SCH_1_TRADING_EXPENSES -> PostingTargetArea.SCH_1
            ScheduleId.SCH_2_EC_EXPENSES -> PostingTargetArea.SCH_2
            ScheduleId.SCH_3_MISC_INCOME -> PostingTargetArea.SCH_3
            ScheduleId.SCH_4_SUNDRY_CREDITORS -> PostingTargetArea.SCH_4
            ScheduleId.SCH_5_SUNDRY_DEBTORS -> PostingTargetArea.SCH_5
            ScheduleId.SCH_6_NET_PROFIT_SHARE -> PostingTargetArea.SCH_6
            ScheduleId.SCH_7_RESERVES_FUNDS -> PostingTargetArea.SCH_7
            ScheduleId.SCH_8_FIXED_DEPOSITS -> PostingTargetArea.SCH_8
            ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> PostingTargetArea.SCH_9
            else -> return useCases.resolveTraces(fallbackTraceIds, result)
        }
        val filtered = result.postingLines.filter { line ->
            line.targetArea == area &&
                (headId == null || line.headId == headId) &&
                (column == null || line.targetColumn == column)
        }
        return if (filtered.isNotEmpty()) filtered else useCases.resolveTraces(fallbackTraceIds, result)
    }
}

