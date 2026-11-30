package com.mpcs.audit.core.export.desktop

import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ReportExportRequest
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.PortableAuditBundle
import kotlinx.serialization.json.Json
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.test.assertTrue

class DesktopExportTest {

    private fun loadSampleBundle(): PortableAuditBundle {
        val candidates = listOf(
            File("samples/SAMPLE_000_Demo_Society_2024-25.msar"),
            File("../../samples/SAMPLE_000_Demo_Society_2024-25.msar"),
        )
        val file = candidates.first { it.exists() }
        var rawJson: String? = null
        ZipInputStream(ByteArrayInputStream(file.readBytes())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == PortableAuditBundle.ARCHIVE_JSON_ENTRY) {
                    rawJson = zip.readBytes().toString(Charsets.UTF_8)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return Json { ignoreUnknownKeys = true }.decodeFromString(PortableAuditBundle.serializer(), rawJson!!)
    }

    @Test
    fun `export full bilingual PDF and XLSX from sample society`() {
        val bundle = loadSampleBundle()
        val result = AuditEngine.compute(bundle.input)
        val req = ReportExportRequest(
            input = bundle.input,
            result = result,
            reportLanguage = AppLanguage.BILINGUAL,
            allowDraftWhenFailingChecks = true,
            scope = ExportScope.FullBundle,
        )

        val pdfFile = File.createTempFile("desktop_export_", ".pdf")
        val xlsxFile = File.createTempFile("desktop_export_", ".xlsx")
        try {
            DesktopPdfReportExporter.exportPdf(req, pdfFile)
            assertTrue(pdfFile.exists() && pdfFile.length() > 10_000)

            PDDocument.load(pdfFile).use { pdf ->
                assertTrue(pdf.numberOfPages >= 2, "Expected multi-page full bundle PDF")
                val text = PDFTextStripper().getText(pdf)
                assertTrue(text.contains(bundle.input.society.code), "Expected society code in PDF")
                val embeddedFonts = pdf.pages.flatMap { page ->
                    page.resources.fontNames.mapNotNull { page.resources.getFont(it)?.name }
                }
                assertTrue(embeddedFonts.any { it.contains("NotoSansTamil", ignoreCase = true) }, "Expected embedded NotoSansTamil")
            }

            DesktopPdfReportExporter.exportXlsx(req, xlsxFile)
            assertTrue(xlsxFile.exists() && xlsxFile.length() > 5_000)
        } finally {
            pdfFile.delete()
            xlsxFile.delete()
        }
    }
}

