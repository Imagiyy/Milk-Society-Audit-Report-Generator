package com.mpcs.audit.feature.report

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.export.AUDIT_SCHEDULE_IDS
import com.mpcs.audit.core.export.ExportFormat
import com.mpcs.audit.core.export.ExportMode
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ExportedReportFile
import com.mpcs.audit.core.export.scheduleNumber
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.theme.AuditPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportExportScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    viewModel: ReportViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val overrideLang by viewModel.selectedReportLanguage.collectAsStateWithLifecycle()
    val selectedScope by viewModel.selectedScope.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val generatedFiles by viewModel.generatedFiles.collectAsStateWithLifecycle()
    val reportLanguage = overrideLang ?: settings.reportLanguage

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val noAppMsg = stringResource(R.string.report_no_app_to_open)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { ev ->
            when (ev) {
                is ReportEvent.Exported -> {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.report_export_success_msg, ev.file.file.name),
                        duration = SnackbarDuration.Short,
                    )
                }

                is ReportEvent.Error -> {
                    snackbarHostState.showSnackbar(ev.message)
                }
            }
        }
    }

    val state = liveState
    val result = state?.result
    val canExportFinal = result?.checkReport?.canExportFinalReport == true
    val checkStatus = when {
        result == null -> CheckStatus.WARNING
        result.checkReport.hasBlockingFailures -> CheckStatus.FAIL
        result.checkReport.hasWarnings -> CheckStatus.WARNING
        else -> CheckStatus.PASS
    }

    fun mimeFor(format: ExportFormat): String = when (format) {
        ExportFormat.PDF -> "application/pdf"
        ExportFormat.XLSX -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    }

    fun openFile(exported: ExportedReportFile) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exported.file)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeFor(exported.format))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            android.widget.Toast.makeText(context, noAppMsg, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun shareFile(exported: ExportedReportFile) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exported.file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeFor(exported.format)
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, exported.file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, exported.file.name))
    }

    AuditWorkspaceScaffold(
        title = stringResource(R.string.report_title),
        societyCode = state?.input?.society?.code.orEmpty(),
        yearLabel = state?.input?.year?.label.orEmpty(),
        isYearLocked = state?.input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = state?.isRecalculating == true,
        activeSection = WorkspaceSection.REPORT,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = {},
        snackbarHostState = snackbarHostState,
    ) {
        if (state == null || result == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = stringResource(R.string.recalculating))
            }
            return@AuditWorkspaceScaffold
        }

        val missingCount = state.input.heads.count { it.translationMissing || it.nameEn.isBlank() || it.nameTa.isBlank() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Validation Gate Banner
            item(key = "gate") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (canExportFinal) {
                            AuditPalette.StatusPassGreen.copy(alpha = 0.12f)
                        } else {
                            AuditPalette.StatusFailRed.copy(alpha = 0.12f)
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (canExportFinal) Icons.Default.CheckCircle else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (canExportFinal) AuditPalette.StatusPassGreen else AuditPalette.StatusFailRed,
                            )
                            Text(
                                text = stringResource(
                                    if (canExportFinal) R.string.report_gate_final_ready else R.string.report_gate_draft_only,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (!canExportFinal) {
                            OutlinedButton(
                                onClick = { onNavigateSection(WorkspaceSection.CHECKS) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(text = stringResource(R.string.report_review_failing_checks))
                            }
                        }
                        if (missingCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = AuditPalette.StatusWarnAmber)
                                Text(
                                    text = stringResource(R.string.report_warning_translations_note, missingCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AuditPalette.StatusWarnAmber,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Report Export Language Selector (Tamil / English / Bilingual)
            item(key = "lang_selector") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.report_language_section),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                AppLanguage.TA to R.string.lang_tamil,
                                AppLanguage.EN to R.string.lang_english,
                                AppLanguage.BILINGUAL to R.string.lang_bilingual,
                            ).forEach { (lang, resId) ->
                                FilterChip(
                                    selected = reportLanguage == lang,
                                    onClick = { viewModel.selectReportLanguage(lang) },
                                    label = { Text(text = stringResource(resId)) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2b. Scope selector (Full Bundle or Individual Statement / Schedule / Union Sheet)
            item(key = "scope_selector") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.export_scope_section),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val scopeOptions = listOf(
                            ExportScope.FullBundle to stringResource(R.string.export_scope_full),
                            ExportScope.ReceiptsAndCharges to stringResource(R.string.export_scope_rc),
                            ExportScope.TradingAccount to stringResource(R.string.export_scope_trading),
                            ExportScope.ProfitAndLoss to stringResource(R.string.export_scope_pl),
                            ExportScope.BalanceSheet to stringResource(R.string.export_scope_bs),
                            ExportScope.UnionSheet to stringResource(R.string.export_scope_union),
                        ) + AUDIT_SCHEDULE_IDS.map { sch ->
                            ExportScope.Schedule(sch) to stringResource(R.string.export_scope_schedule_n, sch.scheduleNumber())
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            scopeOptions.forEach { (scopeItem, labelText) ->
                                FilterChip(
                                    selected = selectedScope == scopeItem,
                                    onClick = { viewModel.selectExportScope(scopeItem) },
                                    label = { Text(text = labelText) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 3. Report Contents + Action Buttons
            item(key = "actions") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.report_contents_summary),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.report_contents_detail),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (isGenerating) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = stringResource(R.string.report_generating),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { viewModel.exportReport(ExportFormat.PDF, allowDraft = false) },
                                enabled = canExportFinal && !isGenerating,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.report_export_final_pdf))
                            }
                            Button(
                                onClick = { viewModel.exportReport(ExportFormat.XLSX, allowDraft = false) },
                                enabled = canExportFinal && !isGenerating,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.report_export_final_xlsx))
                            }
                        }

                        if (!canExportFinal) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.exportReport(ExportFormat.PDF, allowDraft = true) },
                                    enabled = !isGenerating,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = stringResource(R.string.report_export_draft_pdf))
                                }
                                OutlinedButton(
                                    onClick = { viewModel.exportReport(ExportFormat.XLSX, allowDraft = true) },
                                    enabled = !isGenerating,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Icon(Icons.Default.TableChart, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = stringResource(R.string.report_export_draft_xlsx))
                                }
                            }
                        }
                    }
                }
            }

            // 4. Generated Files History with Open & Share
            if (generatedFiles.isNotEmpty()) {
                item(key = "files_header") {
                    Text(
                        text = stringResource(R.string.report_generated_files),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                items(generatedFiles, key = { it.file.absolutePath }) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.file.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    color = if (item.mode == ExportMode.FINAL) {
                                        AuditPalette.StatusPassGreen
                                    } else {
                                        AuditPalette.StatusWarnAmber
                                    },
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (item.mode == ExportMode.FINAL) R.string.report_badge_final else R.string.report_badge_draft,
                                        ),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TextButton(onClick = { openFile(item) }) {
                                    Text(text = stringResource(R.string.report_open_file))
                                }
                                TextButton(onClick = { shareFile(item) }) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = stringResource(R.string.report_share_file))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

