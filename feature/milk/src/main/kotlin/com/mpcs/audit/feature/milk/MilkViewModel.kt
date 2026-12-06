package com.mpcs.audit.feature.milk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.types.Litres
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

sealed interface MilkEvent {
    data class Deleted(val label: String) : MilkEvent
}

@HiltViewModel
class MilkViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)
    private var lastDeletedPurchase: MilkPurchase? = null
    private var lastDeletedSale: MilkSale? = null

    private val _events = MutableSharedFlow<MilkEvent>()
    val events = _events.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }

    fun savePurchase(editingId: String?, headId: String, litres: Litres, amount: Money) {
        val state = liveState.value ?: return
        val yearId = state.input.year.id
        val milkCreditorId = state.input.heads
            .firstOrNull { it.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE }
            ?.id ?: return
        viewModelScope.launch {
            useCases.saveMilkPurchase(
                MilkPurchase(
                    id = editingId ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    headId = headId,
                    targetCreditorHeadId = milkCreditorId,
                    litres = litres,
                    amount = amount,
                ),
            )
        }
    }

    fun deletePurchase(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            val removed = useCases.deleteMilkPurchase(yearId, id)
            if (removed != null) {
                lastDeletedPurchase = removed
                lastDeletedSale = null
                _events.emit(MilkEvent.Deleted(label))
            }
        }
    }

    fun saveSale(
        editingId: String?,
        saleType: MilkSaleType,
        headId: String,
        counterTarget: MilkSaleCounterTarget?,
        counterHeadId: String?,
        litres: Litres,
        amount: Money,
        bankHeadId: String? = null,
    ) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            useCases.saveMilkSale(
                MilkSale(
                    id = editingId ?: UUID.randomUUID().toString(),
                    yearId = yearId,
                    saleType = saleType,
                    headId = headId,
                    customCounterTarget = if (saleType == MilkSaleType.OTHER) counterTarget else null,
                    customCounterHeadId = if (saleType == MilkSaleType.OTHER) counterHeadId else null,
                    litres = litres,
                    amount = amount,
                    bankHeadId = if (saleType == MilkSaleType.OTHER && counterTarget == MilkSaleCounterTarget.BANK_CREDIT) bankHeadId else null,
                ),
            )
        }
    }

    fun deleteSale(id: String, label: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            val removed = useCases.deleteMilkSale(yearId, id)
            if (removed != null) {
                lastDeletedSale = removed
                lastDeletedPurchase = null
                _events.emit(MilkEvent.Deleted(label))
            }
        }
    }

    fun undoLastDelete() {
        viewModelScope.launch {
            lastDeletedPurchase?.let {
                useCases.saveMilkPurchase(it)
                lastDeletedPurchase = null
            }
            lastDeletedSale?.let {
                useCases.saveMilkSale(it)
                lastDeletedSale = null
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
        val res = liveState.value?.result ?: return emptyList()
        return useCases.resolveTraces(traceIds, res)
    }
}

