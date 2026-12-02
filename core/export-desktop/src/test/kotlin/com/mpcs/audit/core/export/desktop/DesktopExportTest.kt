package com.mpcs.audit.core.export.desktop

import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ReportExportRequest
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.PortableAuditBundle
import kotlinx.serialization.json.Json
import org.apache.fop.events.Event
import org.apache.fop.events.EventFormatter
import org.apache.fop.events.EventListener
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
        val overflowWarnings = mutableListOf<String>()
        try {
            val doc = com.mpcs.audit.core.export.AuditReportDocumentBuilder.build(req)
            DesktopPdfReportExporter.exportPdf(doc, pdfFile) { userAgent ->
                userAgent.eventBroadcaster.addEventListener(
                    EventListener { event: Event ->
                        val msg = EventFormatter.format(event)
                        if (msg.contains("overflow", ignoreCase = true) ||
                            msg.contains("exceed the available area", ignoreCase = true)
                        ) {
                            overflowWarnings += msg
                        }
                    },
                )
            }
            assertTrue(overflowWarnings.isEmpty(), "Expected zero FOP overflow warnings, got: $overflowWarnings")
            assertTrue(pdfFile.exists() && pdfFile.length() > 10_000)

            PDDocument.load(pdfFile).use { pdf ->
                assertTrue(pdf.numberOfPages >= 4, "Expected multi-page portrait+landscape PDF")
                val text = PDFTextStripper().getText(pdf)
                assertTrue(text.contains(bundle.input.society.code), "Expected society code in PDF")
                assertTrue(text.contains("Page 1 of ${pdf.numberOfPages}"), "Expected continuous page numbering across orientations")
                assertTrue(text.contains("Page ${pdf.numberOfPages} of ${pdf.numberOfPages}"))
                val firstSize = pdf.getPage(0).mediaBox
                assertTrue(firstSize.height > firstSize.width, "Expected checks/union page 1 to be portrait")
                val lastSize = pdf.getPage(pdf.numberOfPages - 1).mediaBox
                assertTrue(lastSize.width > lastSize.height, "Expected schedule pages to be landscape for zero column overlap")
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

    @Test
    fun `export bilingual PDF with very long society names and large numbers produces zero FOP overflows`() {
        val bundle = loadSampleBundle()
        val longSoc = bundle.input.society.copy(
            code = "TPD-9999",
            nameEn = "Tiruppur District Primary Milk Producers Co-operative Society Ltd No. 9999\nBranch Perundurai",
            nameTa = "திருப்பூர் மாவட்ட தொடக்க பால் உற்பத்தியாளர் கூட்டுறவு சங்கம் எண் 9999\nகிளை பெருந்துறை",
        )
        val longHeadId = "custom-long-exp-1"
        val longHead = com.mpcs.audit.core.model.domain.Head(
            id = longHeadId,
            societyId = bundle.input.society.id,
            nameEn = "Long_Custom_Expense_Account_WithoutSpaces_For_Schedule_Test",
            nameTa = "நீண்ட தனிப்பயன் செலவுத் தலைப்பு அட்டவணை சோதனை",
            schedule = com.mpcs.audit.core.model.domain.ScheduleId.SCH_1_TRADING_EXPENSES,
            kind = com.mpcs.audit.core.model.domain.HeadKind.EXPENSE,
            isSystem = false,
            sortOrder = 999,
            matchKey = "long_custom_exp",
        )
        val extraDayBook = com.mpcs.audit.core.model.domain.DayBookEntry(
            id = "db-stress-long",
            yearId = bundle.input.year.id,
            part = com.mpcs.audit.core.model.domain.DayBookPart.PAYMENT,
            category = com.mpcs.audit.core.model.domain.DayBookCategory.P2_OTHER,
            headId = longHeadId,
            customTargetSchedule = com.mpcs.audit.core.model.domain.ScheduleId.SCH_1_TRADING_EXPENSES,
            customTargetColumn = com.mpcs.audit.core.model.domain.ScheduleColumn.COL_A_PAID_OR_RECEIVED,
            amount = com.mpcs.audit.core.model.types.Money.ofRupees(1_23_45_678),
            note = "SuperLongUnspacedNoteTokenWithoutBreaks_ForColumnWrappingCheck_2025",
        )
        val stressedObs = bundle.input.openingBalances.map { ob ->
            if (ob.kind == com.mpcs.audit.core.model.domain.OpeningKind.CASH_OB) {
                ob.copy(amount = com.mpcs.audit.core.model.types.Money.ofRupees(12_34_56_789))
            } else ob
        }
        val stressedInput = bundle.input.copy(
            society = longSoc,
            heads = bundle.input.heads + longHead,
            dayBookEntries = bundle.input.dayBookEntries + extraDayBook,
            openingBalances = stressedObs,
        )
        val result = AuditEngine.compute(stressedInput)
        val req = ReportExportRequest(
            input = stressedInput,
            result = result,
            reportLanguage = AppLanguage.BILINGUAL,
            settings = com.mpcs.audit.core.model.domain.AppSettings(
                currencyStyle = com.mpcs.audit.core.model.format.CurrencyStyle.TEXT,
                negativeStyle = com.mpcs.audit.core.model.format.NegativeStyle.BRACKETS,
            ),
            allowDraftWhenFailingChecks = true,
            scope = ExportScope.FullBundle,
        )
        val pdfFile = File.createTempFile("desktop_stress_", ".pdf")
        val bsFile = File.createTempFile("desktop_stress_bs_", ".pdf")
        val overflowWarnings = mutableListOf<String>()
        try {
            val doc = com.mpcs.audit.core.export.AuditReportDocumentBuilder.build(req)
            DesktopPdfReportExporter.exportPdf(doc, pdfFile) { userAgent ->
                userAgent.eventBroadcaster.addEventListener(
                    EventListener { event: Event ->
                        val msg = EventFormatter.format(event)
                        if (msg.contains("overflow", ignoreCase = true) ||
                            msg.contains("exceed the available area", ignoreCase = true)
                        ) {
                            overflowWarnings += msg
                        }
                    },
                )
            }
            assertTrue(overflowWarnings.isEmpty(), "Expected zero FOP overflow warnings under stress, got: $overflowWarnings")
            assertTrue(pdfFile.length() > 10_000)

            val bsDoc = com.mpcs.audit.core.export.AuditReportDocumentBuilder.build(req.copy(scope = ExportScope.BalanceSheet))
            DesktopPdfReportExporter.exportPdf(bsDoc, bsFile) { userAgent ->
                userAgent.eventBroadcaster.addEventListener(
                    EventListener { event: Event ->
                        val msg = EventFormatter.format(event)
                        if (msg.contains("overflow", ignoreCase = true) ||
                            msg.contains("exceed the available area", ignoreCase = true)
                        ) {
                            overflowWarnings += msg
                        }
                    },
                )
            }
            assertTrue(overflowWarnings.isEmpty(), "Expected zero FOP overflow warnings for single-scope BS, got: $overflowWarnings")
            PDDocument.load(bsFile).use { bsPdf ->
                val bsText = PDFTextStripper().getText(bsPdf)
                assertTrue(bsText.contains("DRAFT"), "Single-scope draft PDF must render inline DRAFT status banner")
                assertTrue(bsText.contains("TPD-9999"), "Single-scope draft PDF must render society code")
                assertTrue(bsText.contains("Sundry Creditors"))
                assertTrue(bsText.contains("Sundry Debtors"))
            }

            val rcFile = File.createTempFile("desktop_stress_rc_", ".pdf")
            try {
                val rcDoc = com.mpcs.audit.core.export.AuditReportDocumentBuilder.build(req.copy(scope = ExportScope.ReceiptsAndCharges))
                DesktopPdfReportExporter.exportPdf(rcDoc, rcFile) { userAgent ->
                    userAgent.eventBroadcaster.addEventListener(
                        EventListener { event: Event ->
                            val msg = EventFormatter.format(event)
                            if (msg.contains("overflow", ignoreCase = true) ||
                                msg.contains("exceed the available area", ignoreCase = true)
                            ) {
                                overflowWarnings += msg
                            }
                        },
                    )
                }
                assertTrue(overflowWarnings.isEmpty(), "Expected zero FOP overflow warnings for single-scope R&C, got: $overflowWarnings")
                PDDocument.load(rcFile).use { rcPdf ->
                    val rcText = PDFTextStripper().getText(rcPdf)
                    assertTrue(rcText.contains("Trade Expenses"))
                    assertTrue(rcText.contains("Establishment & Contingent Expenses"))
                    assertTrue(rcText.contains("Miscellaneous Income"))
                    assertTrue(!rcText.contains("Long_Custom_Expense_Account"))
                }
            } finally {
                rcFile.delete()
            }
        } finally {
            pdfFile.delete()
            bsFile.delete()
        }
    }
}

