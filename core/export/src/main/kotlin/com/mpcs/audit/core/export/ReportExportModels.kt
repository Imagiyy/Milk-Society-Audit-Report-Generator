package com.mpcs.audit.core.export

import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import java.io.File

enum class ExportFormat {
    PDF,
    XLSX,
}

enum class ExportMode {
    DRAFT,
    FINAL,
}

data class ReportExportRequest(
    val input: AuditInput,
    val result: AuditResult,
    val reportLanguage: AppLanguage = AppLanguage.BILINGUAL,
    val settings: AppSettings = AppSettings(),
    val allowDraftWhenFailingChecks: Boolean = false,
) {
    fun resolveModeOrThrow(): ExportMode {
        return if (result.checkReport.canExportFinalReport) {
            ExportMode.FINAL
        } else {
            if (!allowDraftWhenFailingChecks) {
                throw ExportBlockedException(
                    "Final audit report export is blocked while ${result.checkReport.items.count { it.isBlocking && it.status.name == "FAIL" }} blocking check(s) fail.",
                )
            }
            ExportMode.DRAFT
        }
    }
}

class ExportBlockedException(message: String) : IllegalStateException(message)

data class RenderedPdfPageSnapshot(
    val pageNumber: Int,
    val repeatedHeaderCount: Int,
    val hasWatermark: Boolean,
    val lines: List<String>,
)

data class ExportedReportFile(
    val file: File,
    val format: ExportFormat,
    val mode: ExportMode,
    val language: AppLanguage,
    val pageCount: Int,
    val sizeBytes: Long,
    val pdfPages: List<RenderedPdfPageSnapshot> = emptyList(),
)

