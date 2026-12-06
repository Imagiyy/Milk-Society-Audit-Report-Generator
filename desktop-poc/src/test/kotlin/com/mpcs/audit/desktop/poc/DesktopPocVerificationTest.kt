package com.mpcs.audit.desktop.poc

import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.export.AuditReportDocumentBuilder
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ReportExportRequest
import com.mpcs.audit.core.export.XlsxAuditReportWriter
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleInput
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.math.BigDecimal
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory

class DesktopPocVerificationTest {

    private fun outputDir(): File = File("build/poc_output").apply { mkdirs() }

    @Test
    fun `skiko awt lacks SkDocument PDF backend confirming vector PDF fallback is required`() {
        val nativePdfPresent = SkikoTamilPocRenderer.isSkikoNativePdfAvailable()
        assertFalse(
            nativePdfPresent,
            "Expected skiko-awt 0.9.22.2 to lack SkDocument/SkPDF; update fallback strategy accordingly",
        )
    }

    @Test
    fun `skiko HarfBuzz shaper forms Tamil conjunct ligatures and renders crisp UI sample PNG with zero missing glyphs`() {
        val sriRun = SkikoTamilPocRenderer.shapeTamilTextWithHarfBuzz("ஸ்ரீ")
        assertTrue(
            sriRun.shapedGlyphCount in 1 until sriRun.inputCodePoints,
            "Expected HarfBuzz GSUB to ligate 'ஸ்ரீ' (4 codepoints) into fewer glyphs, got ${sriRun.shapedGlyphCount}",
        )

        val kshaRun = SkikoTamilPocRenderer.shapeTamilTextWithHarfBuzz("க்ஷேம நிதி – கொள ₹12,34,567.00")
        assertTrue(kshaRun.shapedGlyphCount > 0 && kshaRun.widthPx > 0f)

        val pngOut = File(outputDir(), "skiko_tamil_sample_page.png")
        val renderResult = SkikoTamilPocRenderer.renderBilingualSamplePageToPng(pngOut)
        assertTrue(renderResult.pngFile.exists() && renderResult.pngFile.length() > 10_000L)
        assertEquals(0, renderResult.unresolvedGlyphCount, "All Tamil/English/₹ codepoints must resolve cleanly")
        assertTrue(renderResult.totalParagraphs > 0)
        println("7B.0 Skiko raster preview saved to: ${pngOut.absolutePath} (${pngOut.length()} bytes)")
    }

    @Test
    fun `desktop pure-JVM xlsx exporter builds bilingual workbook with verified zero-mismatch formulas`() {
        val socId = "poc-demo"
        val yearId = "poc-yr-2024"
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)
        val conjunctHeadId = "poc-custom-conjunct-head"
        val heads = SystemHeadSeeds.createForSociety(socId) + Head(
            id = conjunctHeadId,
            societyId = socId,
            systemKey = null,
            conceptGroupId = null,
            nameEn = "Sreevilliputhur Welfare Allowance (Demo)",
            nameTa = "ஸ்ரீவில்லிபுத்தூர் க்ஷேம நிதி உதவி – கொள",
            schedule = ScheduleId.SCH_2_EC_EXPENSES,
            kind = HeadKind.EXPENSE,
            isSystem = false,
            sortOrder = 99,
            retainedOrPayable = null,
            matchKey = "sreevilliputhur kshema nidhi",
            aliases = listOf("sree", "ksha"),
            translationMissing = false,
        )

        val input = AuditInput(
            society = Society(
                socId,
                "DEMO 000",
                "Demo Sample MPCS (Fake Data Only)",
                "ஸ்ரீவில்லிபுத்தூர் மாதிரி பால் சங்கம் (மாதிரி மட்டும்)",
                1L,
                1L,
            ),
            year = AuditYear(yearId, socId, "2024-25", "2024-04-01", "2025-03-31", AuditYearStatus.DRAFT, assumptions = AccountingAssumptions(), createdAtEpochMs = 1L, updatedAtEpochMs = 1L),
            heads = heads,
            scheduleRowConfigs = emptyList(),
            openingBalances = listOf(
                OpeningBalance("o1", yearId, OpeningKind.CASH_OB, null, Money.ofRupees(25_000)),
                OpeningBalance("o2", yearId, OpeningKind.BANK_OB, null, Money.ofRupees(1_00_000)),
                OpeningBalance("o3", yearId, OpeningKind.FIXED_ASSETS_OB, null, Money.ofRupees(50_000)),
                OpeningBalance("o4", yearId, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), Money.ofRupees(30_000)),
                OpeningBalance("o5", yearId, OpeningKind.SHARE_CAPITAL_OB, null, Money.ofRupees(80_000)),
                OpeningBalance("o6", yearId, OpeningKind.UNDIVIDED_PROFIT_OB, null, Money.ofRupees(1_00_000)),
                OpeningBalance("o7", yearId, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_RESERVE_FUND), Money.ofRupees(1_50_000)),
                OpeningBalance("o8", yearId, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Money.ofRupees(25_000)),
            ),
            priorYearStatements = emptyList(),
            milkPurchases = listOf(
                MilkPurchase("mp1", yearId, h(SystemHeadKeys.MILK_PURCHASE_COW), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(10_000_00L), Money.ofRupees(3_60_000)),
            ),
            milkSales = listOf(
                MilkSale("ms1", yearId, MilkSaleType.LOCAL, h(SystemHeadKeys.MILK_SALE_LOCAL), null, null, Litres(1_000_00L), Money.ofRupees(45_000)),
                MilkSale("ms2", yearId, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), null, null, Litres(9_000_00L), Money.ofRupees(4_00_000)),
            ),
            dayBookEntries = listOf(
                DayBookEntry("db1", yearId, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(SystemHeadKeys.SCH1_CAN_WELDING), amount = Money.ofRupees(3_000)),
                DayBookEntry("db2", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = Money.ofRupees(22_000)),
                DayBookEntry("db2b", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, conjunctHeadId, amount = Money.ofRupees(2_000)),
                DayBookEntry("db3", yearId, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), amount = Money.ofRupees(3_50_000)),
                DayBookEntry("db4", yearId, DayBookPart.RECEIPT, DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, h(SystemHeadKeys.SCH5_CATTLE_FEED), amount = Money.ofRupees(18_000)),
            ),
            bankEntries = listOf(
                BankEntry("bk1", yearId, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = Money.ofRupees(3_74_000)),
                BankEntry("bk2", yearId, BankSide.CREDIT, BankCategory.C_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), amount = Money.ofRupees(8_000)),
                BankEntry("bk3", yearId, BankSide.DEBIT, BankCategory.D_CASH_WITHDRAWN, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(3_60_000)),
            ),
            unionPendingDue = Money.ofRupees(25_000),
            unionLines = listOf(
                UnionLine("u1", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(20_000)),
                UnionLine("u2", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_ANNA_FUND, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), Money.ofRupees(11_000)),
            ),
            scheduleInputs = listOf(
                ScheduleInput("si1", yearId, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_SALARY), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(2_000)),
            ),
            schedule6Rows = listOf(
                Schedule6Row("s6-1", yearId, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT, BasisPoints(2500L).value, Sch6HeadType.RETAINED),
                Schedule6Row("s6-2", yearId, h(SystemHeadKeys.SCH6_MEMBERS_BONUS), Sch6EntryMode.AMOUNT, Money.ofRupees(15_000).paise, Sch6HeadType.PAYABLE),
            ),
            stockItems = listOf(
                StockItem("st1", yearId, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 100L, Money.ofRupees(5_000), Money.ofRupees(5_000), isOverrideValue = true, isOpening = false),
            ),
            fixedDeposits = listOf(
                FixedDeposit("fd1", yearId, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "Demo Co-op Bank", "FD-101", Money.ofRupees(1_50_000), Money.ofRupees(20_000), Money.ZERO),
            ),
            manualAdjustments = ManualAdjustments(yearId, depreciation = Money.ofRupees(2_500)),
            confirmations = emptyList(),
        )

        val result = AuditEngine.compute(input)
        assertTrue(result.checkReport.canExportFinalReport)

        val xlsxOut = XlsxAuditReportWriter.export(
            request = ReportExportRequest(
                input = input,
                result = result,
                reportLanguage = AppLanguage.BILINGUAL,
                scope = ExportScope.FullBundle,
            ),
            outputFile = File(outputDir(), "desktop_demo_000.xlsx"),
        )
        assertTrue(xlsxOut.file.exists() && xlsxOut.file.length() > 4_000L)

        // Verify frozen headers, Tamil conjunct content, and recompute every Excel formula
        val formulaCount = verifyXlsxFormulas(xlsxOut.file, expectedSheetCount = 7)
        assertTrue(formulaCount > 20, "Expected live Excel formulas, found $formulaCount")
        ZipFile(xlsxOut.file).use { zip ->
            val sheetsXml = zip.entries().asSequence()
                .filter { it.name.startsWith("xl/worksheets/sheet") }
                .joinToString("\n") { zip.getInputStream(it).bufferedReader().readText() }
            assertTrue(sheetsXml.contains("""state="frozen""""))
            assertTrue(sheetsXml.contains("ஸ்ரீவில்லிபுத்தூர் க்ஷேம நிதி உதவி – கொள"))
        }
        println("7B.0 Desktop .xlsx saved to: ${xlsxOut.file.absolutePath} (formulas=$formulaCount, mismatches=0)")
    }

    @Test
    fun `stage A candidate 1 Apache FOP 2_10 generates 2-page bilingual PDF with embedded Noto fonts and raster PNGs`() {
        val (doc, rows) = StageAPocSampleFixture.buildTwoPageAuditDocument()
        val pdfFile = FopPdfPocExporter.export(doc, rows, File(outputDir(), "fop_tamil_poc.pdf"))
        assertTrue(pdfFile.exists() && pdfFile.length() > 5_000L)

        inspectAndRasterizePdf(
            pdfFile = pdfFile,
            label = "Apache FOP 2.10",
            pngPrefix = "fop_tamil_page",
            expectFooterPageNumbers = true,
        )
    }

    @Test
    fun `stage A candidate 2 zero-JS HTML+CSS embeds base64 Noto fonts and prints 2-page PDF via Chromium or Edge`() {
        val (doc, rows) = StageAPocSampleFixture.buildTwoPageAuditDocument()
        val htmlFile = File(outputDir(), "edge_tamil_poc.html")
        val pdfFile = File(outputDir(), "edge_chromium_tamil_poc.pdf")
        val generatedPdf = EdgeHtmlPdfPocExporter.writeHtmlAndPrintPdfIfBrowserAvailable(
            doc = doc,
            rows = rows,
            outputHtml = htmlFile,
            outputPdf = pdfFile,
        )

        assertTrue(htmlFile.exists() && htmlFile.length() > 10_000L)
        val html = htmlFile.readText(Charsets.UTF_8)
        assertFalse(html.contains("<script", ignoreCase = true), "HTML must contain ZERO JavaScript")
        assertTrue(html.contains("data:font/ttf;base64,"), "HTML must embed base64 Noto TTF fonts")
        assertTrue(html.contains("ஸ்ரீவில்லிபுத்தூர்"), "HTML must contain Tamil conjunct strings from AuditReportDocument")
        assertTrue(html.contains("12,34,567.00"), "HTML must contain Indian formatted currency")

        assertNotNull(generatedPdf, "Headless Chromium/Edge executable expected for Stage A verification")
        inspectAndRasterizePdf(
            pdfFile = generatedPdf!!,
            label = "Chromium/Edge PrintToPDF",
            pngPrefix = "edge_chromium_page",
            expectFooterPageNumbers = true,
        )
    }

    private fun inspectAndRasterizePdf(
        pdfFile: File,
        label: String,
        pngPrefix: String,
        expectFooterPageNumbers: Boolean,
    ) {
        PDDocument.load(pdfFile).use { pdDoc ->
            assertTrue(pdDoc.numberOfPages >= 2, "$label expected >=2 pages, was ${pdDoc.numberOfPages}")

            val embeddedFontNames = mutableSetOf<String>()
            for (page in pdDoc.pages) {
                val res = page.resources
                for (name in res.fontNames) {
                    val font = res.getFont(name)
                    if (font != null && font.isEmbedded) {
                        embeddedFontNames.add("${font.name} (${font.javaClass.simpleName})")
                        if (font is PDType0Font) {
                            assertTrue(font.isEmbedded, "$label Type0 font ${font.name} must be embedded")
                        }
                    }
                }
            }
            assertTrue(embeddedFontNames.isNotEmpty(), "$label must embed fonts in PDF")

            val pageTexts = (1..pdDoc.numberOfPages).map { p ->
                PDFTextStripper().apply {
                    startPage = p
                    endPage = p
                }.getText(pdDoc)
            }
            val fullText = pageTexts.joinToString("\n")
            println("=== $label (${pdDoc.numberOfPages} pages, ${pdfFile.length()} bytes) ===")
            println("Embedded fonts: $embeddedFontNames")
            pageTexts.forEachIndexed { idx, txt ->
                println("--- $label Page ${idx + 1} extracted snippet ---")
                println(txt.lines().take(18).joinToString("\n"))
                println("--- $label Page ${idx + 1} footer snippet ---")
                println(txt.lines().takeLast(6).joinToString("\n"))
            }

            // Key bilingual & audit strings must be extractable from the vector PDF
            assertTrue(fullText.contains("DEMO 000"), "$label missing society code")
            assertTrue(fullText.contains("12,34,567.00"), "$label missing Indian grouped amount 12,34,567.00")
            assertTrue(fullText.contains("DRAFT"), "$label missing DRAFT watermark text")
            // Check Tamil Unicode characters present (Tamil script block U+0B80-U+0BFF)
            val tamilCharsCount = fullText.count { it in '\u0B80'..'\u0BFF' }
            assertTrue(tamilCharsCount > 80, "$label extracted too few Tamil characters ($tamilCharsCount)")
            // Verify repeating dark-blue header title appears on both Page 1 and Page 2
            assertTrue(pageTexts[0].contains("Audit Line Item"), "$label Page 1 missing repeating table header")
            assertTrue(pageTexts[1].contains("Audit Line Item"), "$label Page 2 missing repeating table header")
            if (expectFooterPageNumbers) {
                assertTrue(pageTexts[0].contains("Page 1 of ${pdDoc.numberOfPages}"), "$label Page 1 missing Page X of Y: ${pageTexts[0].takeLast(120)}")
                assertTrue(pageTexts[1].contains("Page 2 of ${pdDoc.numberOfPages}"), "$label Page 2 missing Page X of Y: ${pageTexts[1].takeLast(120)}")
            }

            val renderer = PDFRenderer(pdDoc)
            for (idx in 0 until pdDoc.numberOfPages) {
                val img = renderer.renderImageWithDPI(idx, 200f)
                val outPng = File(outputDir(), "${pngPrefix}_${idx + 1}.png")
                ImageIO.write(img, "PNG", outPng)
                assertTrue(outPng.exists() && outPng.length() > 5_000L)
            }
        }
    }

    private fun verifyXlsxFormulas(xlsxFile: File, expectedSheetCount: Int): Int {
        data class SheetCell(val ref: String, val formula: String?, val cached: BigDecimal?)

        fun splitColRow(ref: String): Pair<Int, Int> {
            var idx = 0
            while (idx < ref.length && ref[idx].isLetter()) idx++
            val colStr = ref.substring(0, idx).uppercase()
            val rowNum = ref.substring(idx).toInt()
            var colNum = 0
            for (ch in colStr) colNum = colNum * 26 + (ch - 'A' + 1)
            return colNum to rowNum
        }

        fun colName(colNum: Int): String {
            var n = colNum
            val sb = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                sb.append(('A'.code + rem).toChar())
                n = (n - 1) / 26
            }
            return sb.reverse().toString()
        }

        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
        var totalFormulaCount = 0
        val mismatches = mutableListOf<String>()

        ZipFile(xlsxFile).use { zip ->
            val sheetEntries = zip.entries().asSequence()
                .filter { it.name.startsWith("xl/worksheets/sheet") && it.name.endsWith(".xml") }
                .sortedBy { it.name }
                .toList()
            assertEquals(expectedSheetCount, sheetEntries.size)

            for (entry in sheetEntries) {
                val doc = zip.getInputStream(entry).use { dbf.newDocumentBuilder().parse(it) }
                val cellNodes = doc.getElementsByTagName("c")
                val cells = mutableMapOf<String, SheetCell>()
                for (i in 0 until cellNodes.length) {
                    val el = cellNodes.item(i) as org.w3c.dom.Element
                    val ref = el.getAttribute("r")
                    val formula = el.getElementsByTagName("f").item(0)?.textContent?.trim()?.takeIf { it.isNotEmpty() }
                    val cached = el.getElementsByTagName("v").item(0)?.textContent?.trim()?.toBigDecimalOrNull()
                    cells[ref] = SheetCell(ref, formula, cached)
                }

                val memo = mutableMapOf<String, BigDecimal>()
                val visiting = mutableSetOf<String>()

                fun evalRef(ref: String): BigDecimal {
                    memo[ref]?.let { return it }
                    val cell = cells[ref] ?: return BigDecimal.ZERO
                    if (cell.formula == null) {
                        val v = cell.cached ?: BigDecimal.ZERO
                        memo[ref] = v
                        return v
                    }
                    check(visiting.add(ref)) { "Cycle in formula at $ref" }
                    fun evalExpr(expr: String): BigDecimal {
                        val trimmed = expr.trim()
                        if (trimmed.startsWith("SUM(") && trimmed.endsWith(")")) {
                            val inner = trimmed.removePrefix("SUM(").removeSuffix(")")
                            val (startRef, endRef) = inner.split(":")
                            val (c1, r1) = splitColRow(startRef.trim())
                            val (c2, r2) = splitColRow(endRef.trim())
                            var sum = BigDecimal.ZERO
                            for (c in minOf(c1, c2)..maxOf(c1, c2)) {
                                for (r in minOf(r1, r2)..maxOf(r1, r2)) {
                                    sum += evalRef("${colName(c)}$r")
                                }
                            }
                            return sum
                        }
                        var acc = BigDecimal.ZERO
                        var op = '+'
                        val token = StringBuilder()
                        fun flush() {
                            val t = token.toString().trim()
                            token.setLength(0)
                            if (t.isEmpty()) return
                            val v = if (t.first().isLetter()) evalRef(t) else t.toBigDecimal()
                            acc = if (op == '+') acc + v else acc - v
                        }
                        for (ch in trimmed) {
                            if ((ch == '+' || ch == '-') && token.isNotEmpty()) {
                                flush()
                                op = ch
                            } else {
                                token.append(ch)
                            }
                        }
                        flush()
                        return acc
                    }
                    val computed = evalExpr(cell.formula)
                    visiting.remove(ref)
                    memo[ref] = computed
                    return computed
                }

                cells.values.filter { it.formula != null }.forEach { cell ->
                    totalFormulaCount++
                    val computed = evalRef(cell.ref)
                    val cached = cell.cached
                    if (cached == null || computed.compareTo(cached) != 0) {
                        mismatches.add("${entry.name}!${cell.ref} [${cell.formula}]: evaluated=$computed != cached=$cached")
                    }
                }
            }
        }
        assertTrue(mismatches.isEmpty(), "Formula mismatches in ${xlsxFile.name}: $mismatches")
        return totalFormulaCount
    }
}

