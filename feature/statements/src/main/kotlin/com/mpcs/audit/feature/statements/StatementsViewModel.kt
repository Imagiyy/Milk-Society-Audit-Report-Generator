package com.mpcs.audit.feature.statements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.PostingLine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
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
}

