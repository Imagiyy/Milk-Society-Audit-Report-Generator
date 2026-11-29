package com.mpcs.audit.feature.checks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.data.usecase.NegativePartyStatus
import com.mpcs.audit.core.model.domain.Head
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

sealed interface CheckCentreEvent {
    data class Error(val message: String) : CheckCentreEvent
    data object NegativePartyConfirmed : CheckCentreEvent
    data object NegativePartyCleared : CheckCentreEvent
    data object TranslationUpdated : CheckCentreEvent
}

@HiltViewModel
class CheckCentreViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)

    private val _events = MutableSharedFlow<CheckCentreEvent>()
    val events = _events.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }

    /** Returns list of negative-balance debtor/creditor heads with confirmation status. */
    fun negativePartyStatuses(): List<NegativePartyStatus> {
        val state = liveState.value ?: return emptyList()
        return useCases.negativePartyStatuses(state.input, state.result)
    }

    /** Confirm a negative-balance debtor/creditor head at the current closing balance. */
    fun confirmNegativeParty(headId: String, closingBalance: Money) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.confirmNegativeParty(yearId, headId, closingBalance)
                _events.emit(CheckCentreEvent.NegativePartyConfirmed)
            }.onFailure { err ->
                _events.emit(CheckCentreEvent.Error(err.message ?: "Unable to confirm"))
            }
        }
    }

    /** Clear a negative-balance confirmation. */
    fun clearNegativePartyConfirmation(headId: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.clearNegativePartyConfirmation(yearId, headId)
                _events.emit(CheckCentreEvent.NegativePartyCleared)
            }.onFailure { err ->
                _events.emit(CheckCentreEvent.Error(err.message ?: "Unable to clear confirmation"))
            }
        }
    }

    /** Update bilingual names for a head (fix missing translations). */
    fun updateHeadBilingualNames(headId: String, nameEn: String, nameTa: String) {
        val yearId = yearIdFlow.value ?: return
        viewModelScope.launch {
            runCatching {
                useCases.updateHeadBilingualNames(yearId, headId, nameEn, nameTa)
                _events.emit(CheckCentreEvent.TranslationUpdated)
            }.onFailure { err ->
                _events.emit(CheckCentreEvent.Error(err.message ?: "Unable to update translations"))
            }
        }
    }

    /** Returns heads that are missing either Tamil or English translation. */
    fun missingTranslationHeads(): List<Head> {
        val state = liveState.value ?: return emptyList()
        return useCases.missingTranslationHeads(state.input)
    }
}

