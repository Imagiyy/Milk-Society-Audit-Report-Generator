package com.mpcs.audit.feature.report

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.LiveAuditState
import com.mpcs.audit.core.export.ExportBlockedException
import com.mpcs.audit.core.export.ExportFormat
import com.mpcs.audit.core.export.ExportMode
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ExportedReportFile
import com.mpcs.audit.core.export.PdfAuditReportExporter
import com.mpcs.audit.core.export.ReportCacheStorage
import com.mpcs.audit.core.export.ReportExportRequest
import com.mpcs.audit.core.export.XlsxAuditReportWriter
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

sealed interface ReportEvent {
    data class Exported(val file: ExportedReportFile) : ReportEvent
    data class Error(val message: String) : ReportEvent
}

@HiltViewModel
class ReportViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val useCases: AuditWorkspaceUseCases,
    private val repository: AuditRepository,
) : ViewModel() {

    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    private val yearIdFlow = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val liveState: StateFlow<LiveAuditState?> = yearIdFlow
        .filterNotNull()
        .flatMapLatest { useCases.observeLiveAudit(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val appSettings: StateFlow<AppSettings> = repository
        .observeSettings(AppLanguage.EN)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _selectedReportLanguage = MutableStateFlow<AppLanguage?>(null)
    val selectedReportLanguage = _selectedReportLanguage.asStateFlow()

    private val _selectedScope = MutableStateFlow<ExportScope>(ExportScope.FullBundle)
    val selectedScope = _selectedScope.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating = _isGenerating.asStateFlow()

    private val _generatedFiles = MutableStateFlow<List<ExportedReportFile>>(emptyList())
    val generatedFiles = _generatedFiles.asStateFlow()

    private val _events = MutableSharedFlow<ReportEvent>()
    val events = _events.asSharedFlow()

    fun bindYear(yearId: String) {
        if (yearIdFlow.value != yearId) yearIdFlow.value = yearId
    }

    fun selectReportLanguage(lang: AppLanguage) {
        _selectedReportLanguage.value = lang
        viewModelScope.launch {
            runCatching {
                repository.updateSettings { it.copy(reportLanguage = lang) }
            }
        }
    }

    fun selectExportScope(scope: ExportScope) {
        _selectedScope.value = scope
    }

    fun exportReport(
        format: ExportFormat,
        allowDraft: Boolean,
        scope: ExportScope = _selectedScope.value,
    ) {
        val state = liveState.value ?: return
        val settings = appSettings.value
        val lang = _selectedReportLanguage.value ?: settings.reportLanguage
        val canFinal = state.result.checkReport.canExportFinalReport
        if (!canFinal && !allowDraft) {
            viewModelScope.launch {
                _events.emit(ReportEvent.Error("Final report export is blocked while validation checks fail."))
            }
            return
        }

        viewModelScope.launch {
            _isGenerating.value = true
            try {
                val request = ReportExportRequest(
                    input = state.input,
                    result = state.result,
                    reportLanguage = lang,
                    settings = settings,
                    allowDraftWhenFailingChecks = allowDraft,
                    scope = scope,
                )
                val safeCode = state.input.society.code.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val safeYear = state.input.year.label.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val modeTag = if (canFinal) ExportMode.FINAL.name.lowercase() else ExportMode.DRAFT.name.lowercase()
                val ext = if (format == ExportFormat.PDF) "pdf" else "xlsx"
                val fileName = "MPCS_${safeCode}_${safeYear}_${scope.fileSlug}_${modeTag}_${lang.tag}.$ext"
                val outDir = ReportCacheStorage.reportsDir(appContext)
                val outFile = File(outDir, fileName)

                val exported = withContext(ioDispatcher) {
                    when (format) {
                        ExportFormat.PDF -> PdfAuditReportExporter.export(appContext, request, outFile)
                        ExportFormat.XLSX -> XlsxAuditReportWriter.export(request, outFile)
                    }
                }
                _generatedFiles.value = listOf(exported) + _generatedFiles.value.filterNot { it.file.name == exported.file.name }
                _events.emit(ReportEvent.Exported(exported))
            } catch (ex: ExportBlockedException) {
                _events.emit(ReportEvent.Error(ex.message ?: "Export blocked"))
            } catch (t: Throwable) {
                _events.emit(ReportEvent.Error(t.message ?: "Export failed"))
            } finally {
                _isGenerating.value = false
            }
        }
    }
}

