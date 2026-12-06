package com.mpcs.audit.feature.statements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.types.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class StatementsViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
    private val repository: AuditRepository,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val appSettings: StateFlow<AppSettings> = repository
        .observeSettings(AppLanguage.EN)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }

    fun resolveTraces(traceIds: List<String>): List<PostingLine> {
        if (traceIds.isEmpty()) return emptyList()
        val lines = liveState.value?.result?.postingLines ?: return emptyList()
        val idSet = traceIds.toSet()
        return lines.filter { it.id in idSet }
    }

    fun savePriorLine(
        statementType: PriorStatementType,
        lineKey: String,
        labelEn: String,
        labelTa: String,
        amount: Money,
        headId: String? = null,
        sortOrder: Int = 50,
    ) {
        val current = liveState.value ?: return
        val yearId = current.input.year.id
        if (current.input.year.isLocked) return
        viewModelScope.launch {
            val existing = current.input.priorYearStatements.firstOrNull {
                it.statementType == statementType && it.lineKey == lineKey
            }
            if (amount.isZero && existing != null && lineKey.startsWith("custom_")) {
                useCases.deletePriorStatementLine(yearId, existing.id)
            } else {
                useCases.savePriorStatementLine(
                    PriorYearStatementLine(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        yearId = yearId,
                        statementType = statementType,
                        headId = headId ?: existing?.headId,
                        lineKey = lineKey,
                        labelEn = labelEn.trim().ifBlank { lineKey },
                        labelTa = labelTa.trim().ifBlank { labelEn.trim().ifBlank { lineKey } },
                        sortOrder = existing?.sortOrder ?: sortOrder,
                        amount = amount,
                    ),
                )
            }
        }
    }

    fun deletePriorLine(id: String) {
        val current = liveState.value ?: return
        if (current.input.year.isLocked) return
        viewModelScope.launch {
            useCases.deletePriorStatementLine(current.input.year.id, id)
        }
    }
}

