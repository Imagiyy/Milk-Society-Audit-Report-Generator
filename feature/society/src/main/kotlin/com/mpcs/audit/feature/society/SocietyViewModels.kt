package com.mpcs.audit.feature.society

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.backup.MsarBackupManager
import com.mpcs.audit.core.data.backup.MsarPasswordRequiredException
import com.mpcs.audit.core.data.backup.MsarRestorePreview
import com.mpcs.audit.core.data.backup.RestoreConflictMode
import com.mpcs.audit.core.data.backup.RollingBackupInfo
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.repo.DeletedSocietySnapshot
import com.mpcs.audit.core.data.repo.DuplicateAuditYearException
import com.mpcs.audit.core.data.repo.DuplicateSocietyCodeException
import com.mpcs.audit.core.data.repo.ReopenBlockedByClosedSuccessorException
import com.mpcs.audit.core.data.repo.YearLockedException
import com.mpcs.audit.core.data.security.KeystoreUnavailableException
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.CloseYearBlockedException
import com.mpcs.audit.core.data.usecase.CloseYearPreview
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.CheckReport
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.ui.locale.AppLocaleManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import javax.inject.Inject

sealed interface SocietyUiEvent {
    data class ShowMessage(val message: String) : SocietyUiEvent
    data class SocietyDeleted(val societyCode: String) : SocietyUiEvent
    data class BackupResult(val success: Boolean, val detail: String? = null) : SocietyUiEvent
    data class ImportedYear(val societyId: String, val yearLabel: String) : SocietyUiEvent
    data class ClosedAndCarriedForward(val sourceLabel: String, val targetLabel: String) : SocietyUiEvent
    data class ReopenBlockedByClosedSuccessor(val yearLabel: String, val successorLabel: String) : SocietyUiEvent
}

sealed interface PinSaveResult {
    data object Success : PinSaveResult
    data object WrongCurrentPin : PinSaveResult
    data class KeystoreUnavailable(val detail: String) : PinSaveResult
}

data class ExportableYearOption(
    val societyCode: String,
    val societyNameEn: String,
    val societyNameTa: String,
    val yearId: String,
    val yearLabel: String,
)

@HiltViewModel
class SocietyListViewModel @Inject constructor(
    private val repository: AuditRepository,
    private val backupManager: MsarBackupManager,
) : ViewModel() {

    private val defaultLang = AppLocaleManager.defaultLanguageFromSystem()
    private var lastDeletedSnapshot: DeletedSocietySnapshot? = null

    private val _events = MutableSharedFlow<SocietyUiEvent>()
    val events = _events.asSharedFlow()

    private val _pendingMsarPreview = MutableStateFlow<MsarRestorePreview?>(null)
    val pendingMsarPreview: StateFlow<MsarRestorePreview?> = _pendingMsarPreview.asStateFlow()

    private var pendingEncryptedMsarBytes: ByteArray? = null
    private val _promptBackupPassword = MutableStateFlow(false)
    val promptBackupPassword: StateFlow<Boolean> = _promptBackupPassword.asStateFlow()

    val databaseIntegrityOk: StateFlow<Boolean?> = repository.databaseIntegrityOk

    val societies: StateFlow<List<Society>> = repository.observeSocieties()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = repository.observeSettings(defaultLang)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings(appLanguage = defaultLang))

    init {
        viewModelScope.launch {
            repository.getOrCreateSettings(defaultLang)
        }
    }

    fun selectLanguage(language: AppLanguage, markOnboarded: Boolean = false) {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    appLanguage = language,
                    hasCompletedLanguageOnboarding = it.hasCompletedLanguageOnboarding || markOnboarded,
                )
            }
            AppLocaleManager.applyAppLanguage(language)
        }
    }

    suspend fun saveSociety(
        editingId: String?,
        code: String,
        nameEn: String,
        nameTa: String,
    ): SocietyFormError? {
        if (code.isBlank() || (nameEn.isBlank() && nameTa.isBlank())) {
            return SocietyFormError.REQUIRED
        }
        return try {
            if (editingId == null) {
                repository.createSociety(code, nameEn, nameTa)
            } else {
                repository.updateSociety(editingId, code, nameEn, nameTa)
            }
            null
        } catch (_: DuplicateSocietyCodeException) {
            SocietyFormError.DUPLICATE_CODE
        }
    }

    fun deleteSociety(societyId: String) {
        viewModelScope.launch {
            val snap = repository.deleteSociety(societyId)
            if (snap != null) {
                lastDeletedSnapshot = snap
                _events.emit(SocietyUiEvent.SocietyDeleted(snap.society.code))
            }
        }
    }

    fun undoDeleteSociety() {
        val snap = lastDeletedSnapshot ?: return
        lastDeletedSnapshot = null
        viewModelScope.launch {
            repository.restoreSociety(snap)
        }
    }

    fun inspectAndImportMsar(streamProvider: () -> InputStream?) {
        viewModelScope.launch {
            val rawBytes = runCatching {
                streamProvider()?.use { it.readBytes() } ?: error("Cannot open file")
            }.getOrElse { err ->
                _events.emit(SocietyUiEvent.BackupResult(false, err.message))
                return@launch
            }
            tryInspectBytes(rawBytes, password = null)
        }
    }

    fun submitBackupPassword(password: String) {
        val bytes = pendingEncryptedMsarBytes ?: return
        viewModelScope.launch {
            tryInspectBytes(bytes, password = password)
        }
    }

    fun dismissPasswordPrompt() {
        pendingEncryptedMsarBytes = null
        _promptBackupPassword.value = false
    }

    private suspend fun tryInspectBytes(rawBytes: ByteArray, password: String?) {
        runCatching {
            backupManager.inspectMsar(ByteArrayInputStream(rawBytes), password)
        }.onSuccess { preview ->
            pendingEncryptedMsarBytes = null
            _promptBackupPassword.value = false
            if (preview.hasConflict) {
                _pendingMsarPreview.value = preview
            } else {
                restorePreview(preview, RestoreConflictMode.CREATE_NEW_OR_COPY)
            }
        }.onFailure { err ->
            if (err is MsarPasswordRequiredException) {
                pendingEncryptedMsarBytes = rawBytes
                _promptBackupPassword.value = true
            } else {
                if (password == null) {
                    pendingEncryptedMsarBytes = null
                    _promptBackupPassword.value = false
                }
                _events.emit(SocietyUiEvent.BackupResult(false, err.message))
            }
        }
    }

    fun confirmMsarRestore(mode: RestoreConflictMode) {
        val preview = _pendingMsarPreview.value ?: return
        _pendingMsarPreview.value = null
        viewModelScope.launch {
            restorePreview(preview, mode)
        }
    }

    fun dismissMsarPreview() {
        _pendingMsarPreview.value = null
    }

    private suspend fun restorePreview(preview: MsarRestorePreview, mode: RestoreConflictMode) {
        runCatching {
            backupManager.restoreFromPreview(preview, mode)
        }.onSuccess { imported ->
            _events.emit(SocietyUiEvent.ImportedYear(imported.societyId, imported.label))
        }.onFailure { err ->
            _events.emit(SocietyUiEvent.BackupResult(false, err.message))
        }
    }
}

enum class SocietyFormError {
    REQUIRED,
    DUPLICATE_CODE,
}

enum class YearFormError {
    REQUIRED,
    DUPLICATE_YEAR,
    INVALID_DATE,
}

data class YearListState(
    val society: Society? = null,
    val years: List<AuditYear> = emptyList(),
)

@HiltViewModel
class YearListViewModel @Inject constructor(
    private val repository: AuditRepository,
    private val backupManager: MsarBackupManager,
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val activeSocietyId = MutableStateFlow<String?>(null)
    private val activeSociety = MutableStateFlow<Society?>(null)

    private val _events = MutableSharedFlow<SocietyUiEvent>()
    val events = _events.asSharedFlow()

    private val _pendingClosePreview = MutableStateFlow<CloseYearPreview?>(null)
    val pendingClosePreview: StateFlow<CloseYearPreview?> = _pendingClosePreview.asStateFlow()

    private val _blockedCloseReport = MutableStateFlow<CheckReport?>(null)
    val blockedCloseReport: StateFlow<CheckReport?> = _blockedCloseReport.asStateFlow()

    val state: StateFlow<YearListState> = combine(
        activeSociety,
        activeSocietyId,
    ) { soc, id -> soc to id }.let { pairFlow ->
        MutableStateFlow(YearListState()).also { out ->
            viewModelScope.launch {
                pairFlow.collect { (soc, id) ->
                    if (id == null) {
                        out.value = YearListState()
                    } else {
                        repository.observeYearsForSociety(id).collect { years ->
                            out.value = YearListState(society = soc, years = years)
                        }
                    }
                }
            }
        }
    }

    fun bindSociety(societyId: String) {
        if (activeSocietyId.value == societyId) return
        activeSocietyId.value = societyId
        viewModelScope.launch {
            activeSociety.value = repository.getSociety(societyId)
        }
    }

    fun defaultYearSuggestion(): Triple<String, String, String> {
        val today = LocalDate.now()
        val fyStartYear = if (today.monthValue >= 4) today.year else today.year - 1
        val nextShort = ((fyStartYear + 1) % 100).toString().padStart(2, '0')
        return Triple(
            "$fyStartYear-$nextShort",
            "$fyStartYear-04-01",
            "${fyStartYear + 1}-03-31",
        )
    }

    suspend fun createYear(
        societyId: String,
        label: String,
        startDateIso: String,
        endDateIso: String,
        carriedForwardFromYearId: String?,
    ): YearFormError? {
        if (label.isBlank()) return YearFormError.REQUIRED
        val parsedOk = runCatching {
            val s = LocalDate.parse(startDateIso.trim())
            val e = LocalDate.parse(endDateIso.trim())
            require(!e.isBefore(s))
        }.isSuccess
        if (!parsedOk) return YearFormError.INVALID_DATE

        return try {
            repository.createAuditYear(
                societyId = societyId,
                label = label,
                startDateIso = startDateIso,
                endDateIso = endDateIso,
                carriedForwardFromYearId = carriedForwardFromYearId,
            )
            null
        } catch (_: DuplicateAuditYearException) {
            YearFormError.DUPLICATE_YEAR
        }
    }

    val appLockEnabled: StateFlow<Boolean> = repository.observeSettings(AppLocaleManager.defaultLanguageFromSystem())
        .map { it.appLockEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setYearStatus(yearId: String, status: AuditYearStatus) {
        viewModelScope.launch {
            runCatching {
                repository.setYearStatus(yearId, status)
            }.onFailure { err ->
                if (err is ReopenBlockedByClosedSuccessorException) {
                    _events.emit(SocietyUiEvent.ReopenBlockedByClosedSuccessor(err.yearLabel, err.successorLabel))
                } else {
                    _events.emit(SocietyUiEvent.ShowMessage(err.message ?: "Status update failed"))
                }
            }
        }
    }

    fun reopenYear(yearId: String) {
        setYearStatus(yearId, AuditYearStatus.DRAFT)
    }

    fun requestCloseYear(yearId: String) {
        viewModelScope.launch {
            runCatching {
                val preview = useCases.previewCloseAndCarryForward(yearId)
                when {
                    preview.checkReport.hasBlockingFailures -> _blockedCloseReport.value = preview.checkReport
                    preview.requiresDiffConfirm -> _pendingClosePreview.value = preview
                    else -> {
                        val res = useCases.closeYearAndCarryForward(yearId)
                        _events.emit(SocietyUiEvent.ClosedAndCarriedForward(res.closedYear.label, res.targetYear.label))
                    }
                }
            }.onFailure { err ->
                if (err is CloseYearBlockedException) {
                    _blockedCloseReport.value = err.checkReport
                } else {
                    _events.emit(SocietyUiEvent.ShowMessage(err.message ?: "Close year failed"))
                }
            }
        }
    }

    fun confirmCloseYearFromPreview() {
        val preview = _pendingClosePreview.value ?: return
        _pendingClosePreview.value = null
        viewModelScope.launch {
            runCatching {
                val res = useCases.closeYearAndCarryForward(preview.sourceYear.id)
                _events.emit(SocietyUiEvent.ClosedAndCarriedForward(res.closedYear.label, res.targetYear.label))
            }.onFailure { err ->
                if (err is CloseYearBlockedException) {
                    _blockedCloseReport.value = err.checkReport
                } else {
                    _events.emit(SocietyUiEvent.ShowMessage(err.message ?: "Close year failed"))
                }
            }
        }
    }

    fun dismissCloseDialogs() {
        _pendingClosePreview.value = null
        _blockedCloseReport.value = null
    }

    fun exportYearMsar(
        yearId: String,
        password: String? = null,
        streamProvider: () -> OutputStream?,
    ) {
        viewModelScope.launch {
            runCatching {
                streamProvider()?.use { out ->
                    backupManager.exportYearToMsar(yearId, out, password)
                } ?: error("Cannot write file")
            }.onSuccess {
                _events.emit(SocietyUiEvent.BackupResult(true))
            }.onFailure { err ->
                _events.emit(SocietyUiEvent.BackupResult(false, err.message))
            }
        }
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: AuditRepository,
    private val backupManager: MsarBackupManager,
) : ViewModel() {

    private val defaultLang = AppLocaleManager.defaultLanguageFromSystem()
    private val boundYearId = MutableStateFlow<String?>(null)

    private val _events = MutableSharedFlow<SocietyUiEvent>()
    val events = _events.asSharedFlow()

    val settings: StateFlow<AppSettings> = repository.observeSettings(defaultLang)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings(appLanguage = defaultLang))

    val hasPinConfigured: StateFlow<Boolean> = repository.observeHasPinConfigured()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _rollingBackups = MutableStateFlow<List<RollingBackupInfo>>(emptyList())
    val rollingBackups: StateFlow<List<RollingBackupInfo>> = _rollingBackups.asStateFlow()

    private val _pendingRollingPreview = MutableStateFlow<MsarRestorePreview?>(null)
    val pendingRollingPreview: StateFlow<MsarRestorePreview?> = _pendingRollingPreview.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val exportableYears: StateFlow<List<ExportableYearOption>> = repository.observeSocieties()
        .flatMapLatest { societies ->
            if (societies.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(
                    societies.map { soc ->
                        repository.observeYearsForSociety(soc.id).map { years ->
                            years.map { y ->
                                ExportableYearOption(
                                    societyCode = soc.code,
                                    societyNameEn = soc.nameEn,
                                    societyNameTa = soc.nameTa,
                                    yearId = y.id,
                                    yearLabel = y.label,
                                )
                            }
                        }
                    },
                ) { lists -> lists.toList().flatten() }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeYear: StateFlow<AuditYear?> = MutableStateFlow<AuditYear?>(null).also { out ->
        viewModelScope.launch {
            boundYearId.collect { id ->
                if (id == null) {
                    out.value = null
                } else {
                    repository.observeYear(id).collect { out.value = it }
                }
            }
        }
    }

    init {
        refreshRollingBackups()
    }

    fun bindYear(yearId: String?) {
        boundYearId.value = yearId
    }

    fun refreshRollingBackups() {
        _rollingBackups.value = backupManager.listRollingBackups()
    }

    fun exportYearMsar(
        yearId: String,
        password: String? = null,
        streamProvider: () -> OutputStream?,
    ) {
        viewModelScope.launch {
            runCatching {
                streamProvider()?.use { out ->
                    backupManager.exportYearToMsar(yearId, out, password)
                } ?: error("Cannot write file")
            }.onSuccess {
                refreshRollingBackups()
                _events.emit(SocietyUiEvent.BackupResult(true))
            }.onFailure { err ->
                _events.emit(SocietyUiEvent.BackupResult(false, err.message))
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            val updated = repository.updateSettings(transform)
            AppLocaleManager.applyAppLanguage(updated.appLanguage)
        }
    }

    fun toggleAppLock(enabled: Boolean) {
        viewModelScope.launch {
            val hasPin = repository.hasPinConfigured()
            if (enabled && !hasPin) return@launch
            repository.updateSettings { it.copy(appLockEnabled = enabled) }
        }
    }

    fun toggleBiometric(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(biometricEnabled = enabled) }
        }
    }

    fun setLockTimeoutSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(lockTimeoutSeconds = seconds) }
        }
    }

    fun toggleHideInRecents(hide: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(hideInRecents = hide) }
        }
    }

    suspend fun savePin(currentPin: String?, newPin: String): PinSaveResult {
        if (repository.hasPinConfigured()) {
            if (currentPin.isNullOrBlank() || !repository.verifyAppPin(currentPin)) {
                return PinSaveResult.WrongCurrentPin
            }
        }
        return try {
            repository.setAppPin(newPin)
            PinSaveResult.Success
        } catch (ex: KeystoreUnavailableException) {
            PinSaveResult.KeystoreUnavailable(ex.message ?: "Keystore unavailable")
        }
    }

    fun removePin() {
        viewModelScope.launch {
            repository.clearAppPin()
        }
    }

    fun inspectRollingBackup(info: RollingBackupInfo) {
        viewModelScope.launch {
            runCatching {
                backupManager.inspectRollingBackup(info.file)
            }.onSuccess { preview ->
                if (preview.hasConflict) {
                    _pendingRollingPreview.value = preview
                } else {
                    val restored = backupManager.restoreFromPreview(preview, RestoreConflictMode.CREATE_NEW_OR_COPY)
                    refreshRollingBackups()
                    _events.emit(SocietyUiEvent.ImportedYear(restored.societyId, restored.label))
                }
            }.onFailure { err ->
                _events.emit(SocietyUiEvent.BackupResult(false, err.message))
            }
        }
    }

    fun confirmRollingRestore(mode: RestoreConflictMode) {
        val preview = _pendingRollingPreview.value ?: return
        _pendingRollingPreview.value = null
        viewModelScope.launch {
            runCatching {
                backupManager.restoreFromPreview(preview, mode)
            }.onSuccess { restored ->
                refreshRollingBackups()
                _events.emit(SocietyUiEvent.ImportedYear(restored.societyId, restored.label))
            }.onFailure { err ->
                _events.emit(SocietyUiEvent.BackupResult(false, err.message))
            }
        }
    }

    fun dismissRollingPreview() {
        _pendingRollingPreview.value = null
    }

    fun updateAssumptions(assumptions: AccountingAssumptions) {
        val yearId = boundYearId.value
        viewModelScope.launch {
            if (yearId == null) {
                repository.updateSettings { it.copy(defaultAssumptions = assumptions) }
            } else {
                try {
                    repository.updateYearAssumptions(yearId, assumptions)
                } catch (_: YearLockedException) {
                    // Closed years remain locked
                }
            }
        }
    }
}

@HiltViewModel
class YearWorkspaceViewModel @Inject constructor(
    private val useCases: AuditWorkspaceUseCases,
) : ViewModel() {

    private val yearIdFlow = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }
}

