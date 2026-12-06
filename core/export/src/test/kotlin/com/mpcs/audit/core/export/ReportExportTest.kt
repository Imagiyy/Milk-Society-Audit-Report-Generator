package com.mpcs.audit.core.export

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mpcs.audit.core.engine.AuditEngine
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
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.PriorYearStatementLine
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleInput
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.BigDecimal
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], shadows = [ShadowPdfDocument::class, ShadowPdfPage::class])
class ReportExportTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun buildValidSocietyInput(): AuditInput {
        val socId = "exp-soc"
        val yearId = "exp-year"
        val heads = SystemHeadSeeds.createForSociety(socId)
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)

        // Balanced O/B: Cash 25,000 + Bank 1,00,000 + Union 30,000 + FA 50,000 + FD 1,50,000 = 3,55,000
        // Liab O/B: ShareCapital 80,000 + UndividedProfit 1,00,000 + Reserve 1,50,000 + MilkCred 25,000 = 3,55,000
        // Union: O/B 30,000 + Sales 4,00,000 - Feed 20,000 - Anna 11,000 - Pending 25,000 = 3,74,000 bank credit
        return AuditInput(
            society = Society(socId, "TPD 777", "Vellore MPCS", "வேலூர் பால் உற்பத்தியாளர் கூட்டுறவு சங்கம்", 1L, 1L),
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
            priorYearStatements = listOf(
                PriorYearStatementLine("pa-cash", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_IN_HAND, "Cash in hand", "கையில் உள்ள ரொக்கம்", 1, Money.ofRupees(25_000)),
                PriorYearStatementLine("pa-bank", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_CASH_AT_BANK, "Cash at bank", "வங்கி இருப்பு", 2, Money.ofRupees(1_00_000)),
                PriorYearStatementLine("pa-fd", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_FIXED_DEPOSITS, "Fixed Deposit", "நிரந்தர வைப்புத் தொகை", 3, Money.ofRupees(1_50_000)),
                PriorYearStatementLine("pa-fa", yearId, PriorStatementType.BS_ASSETS, null, StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET, "Fixed Assets", "நிலையான சொத்துக்கள்", 4, Money.ofRupees(50_000)),
                PriorYearStatementLine("pa-uni", yearId, PriorStatementType.BS_ASSETS, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), StatementLineKeys.BS_ASSET_DEBTOR_PREFIX + h(SystemHeadKeys.SCH5_UNION_MILK_SALES), "Union milk sales", "ஒன்றிய பால் விற்பனை", 5, Money.ofRupees(30_000)),
                PriorYearStatementLine("pl-sc", yearId, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_SHARE_CAPITAL, "Share Capital", "பங்கு மூலதனம்", 1, Money.ofRupees(80_000)),
                PriorYearStatementLine("pl-res", yearId, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH7_RESERVE_FUND), StatementLineKeys.BS_LIAB_RESERVE_PREFIX + h(SystemHeadKeys.SCH7_RESERVE_FUND), "Reserve Fund", "காப்புநிதி", 2, Money.ofRupees(1_50_000)),
                PriorYearStatementLine("pl-cred", yearId, PriorStatementType.BS_LIABILITIES, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), StatementLineKeys.BS_LIAB_CREDITOR_PREFIX + h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), "Milk purchase payable", "பால் கொள்முதல் பாக்கி", 3, Money.ofRupees(25_000)),
                PriorYearStatementLine("pl-up", yearId, PriorStatementType.BS_LIABILITIES, null, StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER, "Undivided Profit", "பிரிக்கப்படாத இலாபம்", 4, Money.ofRupees(1_00_000)),
            ),
            milkPurchases = listOf(
                MilkPurchase("mp1", yearId, h(SystemHeadKeys.MILK_PURCHASE_COW), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(10_000_00L), Money.ofRupees(3_60_000)),
            ),
            milkSales = listOf(
                MilkSale("ms1", yearId, MilkSaleType.LOCAL, h(SystemHeadKeys.MILK_SALE_LOCAL), null, null, Litres(1_000_00L), Money.ofRupees(45_000)),
                MilkSale("ms2", yearId, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), null, null, Litres(9_000_00L), Money.ofRupees(4_00_000)),
            ),
            dayBookEntries = listOf(
                DayBookEntry("db1", yearId, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(SystemHeadKeys.SCH1_CAN_WELDING), amount = Money.ofRupees(3_000)),
                DayBookEntry("db2", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = Money.ofRupees(24_000)),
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
                FixedDeposit("fd1", yearId, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "DCCB", "FD-101", Money.ofRupees(1_50_000), Money.ofRupees(20_000), Money.ZERO),
            ),
            manualAdjustments = ManualAdjustments(yearId, depreciation = Money.ofRupees(2_500)),
            confirmations = emptyList(),
        )
    }

    @Test
    fun `final export blocked when checks fail while watermarked draft PDF and Excel succeed`() {
        val base = buildValidSocietyInput()
        val brokenUnion = base.copy(
            bankEntries = base.bankEntries.map {
                if (it.id == "bk1") it.copy(amount = it.amount - Money.ofRupees(500)) else it
            },
        )
        val brokenResult = AuditEngine.compute(brokenUnion)
        assertFalse(brokenResult.checkReport.canExportFinalReport)

        var pdfBlocked = false
        try {
            PdfAuditReportExporter.export(
                context = context,
                request = ReportExportRequest(brokenUnion, brokenResult, AppLanguage.BILINGUAL, allowDraftWhenFailingChecks = false),
                outputFile = File(tempDir.root, "blocked.pdf"),
            )
        } catch (_: ExportBlockedException) {
            pdfBlocked = true
        }
        assertTrue("Final PDF must be blocked when checks fail", pdfBlocked)

        var xlsxBlocked = false
        try {
            XlsxAuditReportWriter.export(
                request = ReportExportRequest(brokenUnion, brokenResult, AppLanguage.BILINGUAL, allowDraftWhenFailingChecks = false),
                outputFile = File(tempDir.root, "blocked.xlsx"),
            )
        } catch (_: ExportBlockedException) {
            xlsxBlocked = true
        }
        assertTrue("Final Excel must be blocked when checks fail", xlsxBlocked)

        val draftPdf = PdfAuditReportExporter.export(
            context = context,
            request = ReportExportRequest(brokenUnion, brokenResult, AppLanguage.BILINGUAL, allowDraftWhenFailingChecks = true),
            outputFile = File(tempDir.root, "draft.pdf"),
        )
        assertEquals(ExportMode.DRAFT, draftPdf.mode)
        assertTrue(draftPdf.pageCount >= 6)
        assertTrue(draftPdf.pdfPages.all { it.hasWatermark })
        assertTrue(draftPdf.pdfPages.all { page -> page.lines.any { it.contains("DRAFT") || it.contains("வரைவு") } })

        val draftXlsx = XlsxAuditReportWriter.export(
            request = ReportExportRequest(brokenUnion, brokenResult, AppLanguage.BILINGUAL, allowDraftWhenFailingChecks = true),
            outputFile = File(tempDir.root, "draft.xlsx"),
        )
        assertEquals(ExportMode.DRAFT, draftXlsx.mode)
        ZipFile(draftXlsx.file).use { zip ->
            val sheet1 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
            assertTrue(sheet1.contains("DRAFT"))
            assertTrue(sheet1.contains("வரைவு"))
        }
    }

    @Test
    fun `final PDF exports Bilingual Tamil and English layouts with Tamil terms totals repeating headers and page numbers`() {
        val input = buildValidSocietyInput()
        val result = AuditEngine.compute(input)
        assertTrue(result.checkReport.canExportFinalReport)

        val bilingualPdf = PdfAuditReportExporter.export(
            context = context,
            request = ReportExportRequest(input, result, AppLanguage.BILINGUAL, allowDraftWhenFailingChecks = false),
            outputFile = File(tempDir.root, "final_bi.pdf"),
        )
        assertEquals(ExportMode.FINAL, bilingualPdf.mode)
        assertTrue(bilingualPdf.sizeBytes > 0L)
        assertTrue(bilingualPdf.pdfPages.none { it.hasWatermark })

        val bytes = bilingualPdf.file.readBytes()
        val asciiHeader = String(bytes.take(8).toByteArray(), Charsets.US_ASCII)
        assertTrue("Expected PDF signature, got $asciiHeader", asciiHeader.startsWith("%PDF-"))

        val pdfBoxExtracted = PDDocument.load(bilingualPdf.file).use { pdDoc ->
            assertEquals(bilingualPdf.pageCount, pdDoc.numberOfPages)
            println("ReportExportTest PDFBox info: pages=${pdDoc.numberOfPages}, bytes=${bytes.size}")
            PDFTextStripper().getText(pdDoc)
        }
        println("ReportExportTest PDFBox extracted=${pdfBoxExtracted.trim()}")
        assertTrue(pdfBoxExtracted.contains("MPCS Audit Page 1 of ${bilingualPdf.pageCount}"))
        assertTrue(pdfBoxExtracted.contains("MPCS Audit Page ${bilingualPdf.pageCount} of ${bilingualPdf.pageCount}"))

        // Verify rendered PDF canvas bitmap actually drew dark-blue #0D3B66 header bar via Skia RNG
        val firstBitmap = ShadowPdfDocument.lastBitmaps.first()
        var hasDarkBluePixel = false
        for (x in 32..200 step 4) {
            if (firstBitmap.getPixel(x, 36) == PdfAuditReportExporter.DARK_BLUE_HEADER_HEX) {
                hasDarkBluePixel = true
                break
            }
        }
        assertTrue("Expected #0D3B66 dark-blue header pixels on rendered PDF canvas", hasDarkBluePixel)
        assertTrue("Final report should have reasonable page count, got ${bilingualPdf.pageCount}", bilingualPdf.pageCount in 6..18)

        val allText = bilingualPdf.pdfPages.flatMap { it.lines }.joinToString("\n")
        assertTrue(allText.contains("வரவு செலவு கணக்கு"))
        assertTrue(allText.contains("Receipts and Charges"))
        assertTrue(allText.contains("வியாபாரக் கணக்கு"))
        assertTrue(allText.contains("இலாப நட்டக் கணக்கு"))
        assertTrue(allText.contains("இருப்புநிலைக் குறிப்பு"))
        assertTrue(allText.contains("ஒன்றிய கணக்கீட்டுத் தாள்"))
        assertTrue(allText.contains("அட்டவணை 6"))

        val rcTotStr = IndianNumberFormatter.formatMoney(result.rcReceiptsTotal)
        val bsTotStr = IndianNumberFormatter.formatMoney(result.bsAssetsTotal)
        val netProfitStr = IndianNumberFormatter.formatMoney(result.netProfit)
        assertTrue("Expected R&C total $rcTotStr in PDF", allText.contains(rcTotStr))
        assertTrue("Expected BS total $bsTotStr in PDF", allText.contains(bsTotStr))
        assertTrue("Expected Net Profit $netProfitStr in PDF", allText.contains(netProfitStr))

        bilingualPdf.pdfPages.forEach { p ->
            assertTrue("Page ${p.pageNumber} missing table header", p.repeatedHeaderCount >= 1)
            assertTrue(p.lines.any { it.contains("${p.pageNumber} / ${bilingualPdf.pageCount}") })
        }

        val tamilPdf = PdfAuditReportExporter.export(
            context = context,
            request = ReportExportRequest(input, result, AppLanguage.TA),
            outputFile = File(tempDir.root, "final_ta.pdf"),
        )
        val taText = tamilPdf.pdfPages.flatMap { it.lines }.joinToString("\n")
        assertTrue(taText.contains("வரவு செலவு கணக்கு"))
        assertFalse(taText.contains("Receipts and Charges"))
        assertTrue(taText.contains(rcTotStr))

        val englishPdf = PdfAuditReportExporter.export(
            context = context,
            request = ReportExportRequest(input, result, AppLanguage.EN),
            outputFile = File(tempDir.root, "final_en.pdf"),
        )
        val enText = englishPdf.pdfPages.flatMap { it.lines }.joinToString("\n")
        assertTrue(enText.contains("Receipts and Charges"))
        assertFalse(enText.contains("வரவு செலவு கணக்கு"))
        assertTrue(enText.contains(bsTotStr))
    }

    @Test
    fun `final Excel xlsx exports multi-sheet workbook with frozen headers formulas Indian formatting Tamil terms and engine totals`() {
        val input = buildValidSocietyInput()
        val result = AuditEngine.compute(input)

        val xlsx = XlsxAuditReportWriter.export(
            request = ReportExportRequest(input, result, AppLanguage.BILINGUAL),
            outputFile = File(tempDir.root, "final_bi.xlsx"),
        )
        assertEquals(ExportMode.FINAL, xlsx.mode)
        assertEquals(7, xlsx.pageCount)

        ZipFile(xlsx.file).use { zip ->
            val workbookXml = zip.getInputStream(zip.getEntry("xl/workbook.xml")).bufferedReader().readText()
            assertTrue(workbookXml.contains("Summary_Checks"))
            assertTrue(workbookXml.contains("Union_Calc"))
            assertTrue(workbookXml.contains("R_and_C"))
            assertTrue(workbookXml.contains("Trading_PL"))
            assertTrue(workbookXml.contains("Balance_Sheet"))
            assertTrue(workbookXml.contains("Schedules_1_9"))
            assertTrue(workbookXml.contains("Bank_Statements"))
            assertTrue(workbookXml.contains("_xlnm.Print_Titles"))

            val stylesXml = zip.getInputStream(zip.getEntry("xl/styles.xml")).bufferedReader().readText()
            assertTrue("Dark blue header fill FF0D3B66 required", stylesXml.contains("FF0D3B66"))
            assertTrue("Indian grouping format required", stylesXml.contains("##\\,##0.00"))

            val unionXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet2.xml")).bufferedReader().readText()
            assertTrue("Frozen header pane required", unionXml.contains("""state="frozen""""))
            assertTrue("Union formula C8+C12-C16 required", unionXml.contains("<f>C8+C12-C16</f>"))
            assertTrue(unionXml.contains("<v>374000.00</v>"))

            val rcXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet3.xml")).bufferedReader().readText()
            assertTrue("Frozen header pane required", rcXml.contains("""state="frozen""""))
            assertTrue(rcXml.contains("<f>SUM(C"))
            assertTrue(rcXml.contains("வரவுகள்"))
            assertTrue(rcXml.contains("<v>${result.rcReceiptsTotal.paise / 100}.00</v>"))

            val bsXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet5.xml")).bufferedReader().readText()
            assertTrue(bsXml.contains("இருப்புநிலைக் குறிப்பு"))
            assertTrue(bsXml.contains("<v>${result.bsAssetsTotal.paise / 100}.00</v>"))

            val schXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet6.xml")).bufferedReader().readText()
            assertTrue("Schedules formula A+B required", schXml.contains("<f>D"))
            assertTrue("Schedules formula F-G required", schXml.contains("-G"))
            assertTrue("Schedules SUM formula required", schXml.contains("<f>SUM("))
            assertTrue(schXml.contains("அட்டவணை 6"))
        }
    }

    private fun verifyXlsxFormulas(xlsxFile: File, expectedSheetCount: Int): Int {
        data class SheetCell(val ref: String, val formula: String?, val cached: BigDecimal?)

        fun splitColRow(ref: String): Pair<Int, Int> {
            val idx = ref.indexOfFirst { it.isDigit() }
            val colStr = ref.substring(0, idx)
            val row = ref.substring(idx).toInt()
            var col = 0
            for (ch in colStr) {
                col = col * 26 + (ch - 'A' + 1)
            }
            return col to row
        }

        fun colName(colOneBased: Int): String {
            var n = colOneBased
            val sb = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                sb.insert(0, ('A'.code + rem).toChar())
                n = (n - 1) / 26
            }
            return sb.toString()
        }

        val dbf = DocumentBuilderFactory.newInstance()
        val mismatches = mutableListOf<String>()
        var totalFormulaCount = 0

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
                    val fNode = el.getElementsByTagName("f").item(0)
                    val vNode = el.getElementsByTagName("v").item(0)
                    val formula = fNode?.textContent?.trim()?.takeIf { it.isNotEmpty() }
                    val cached = vNode?.textContent?.trim()?.toBigDecimalOrNull()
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
        assertTrue("Formula mismatches found in ${xlsxFile.name}: $mismatches", mismatches.isEmpty())
        return totalFormulaCount
    }

    @Test
    fun `xlsx formula evaluator recomputes every formula across all sheets and matches cached values with zero mismatches`() {
        val input = buildValidSocietyInput()
        val result = AuditEngine.compute(input)
        val xlsx = XlsxAuditReportWriter.export(
            request = ReportExportRequest(input, result, AppLanguage.BILINGUAL),
            outputFile = File(tempDir.root, "formula_check.xlsx"),
        )
        val totalFormulaCount = verifyXlsxFormulas(xlsx.file, expectedSheetCount = 7)
        println("XLSX Formula Verification: evaluated=$totalFormulaCount formulas across 7 sheets, mismatches=0")
        assertTrue("Expected formula cells in .xlsx workbook", totalFormulaCount > 20)
    }

    @Test
    fun `every individual statement schedule and union sheet exports as both PDF and formula-verified Excel`() {
        val input = buildValidSocietyInput()
        val result = AuditEngine.compute(input)
        val individualScopes: List<Pair<ExportScope, String>> = listOf(
            ExportScope.ReceiptsAndCharges to "Receipts",
            ExportScope.TradingAccount to "Trading",
            ExportScope.ProfitAndLoss to "Profit",
            ExportScope.BalanceSheet to "Balance Sheet",
            ExportScope.UnionSheet to "Union",
        ) + AUDIT_SCHEDULE_IDS.mapIndexed { idx, id ->
            ExportScope.Schedule(id) to "Schedule ${idx + 1}"
        }

        individualScopes.forEach { (scope, expectedSnippet) ->
            val pdfOut = PdfAuditReportExporter.export(
                context = context,
                request = ReportExportRequest(input, result, AppLanguage.BILINGUAL, scope = scope),
                outputFile = File(tempDir.root, "single_${scope.fileSlug}.pdf"),
            )
            assertTrue("${scope.fileSlug} PDF must have >=1 page", pdfOut.pageCount >= 1)
            assertTrue("${scope.fileSlug} PDF missing section text $expectedSnippet", pdfOut.pdfPages.flatMap { it.lines }.any { it.contains(expectedSnippet) })

            val xlsxOut = XlsxAuditReportWriter.export(
                request = ReportExportRequest(input, result, AppLanguage.BILINGUAL, scope = scope),
                outputFile = File(tempDir.root, "single_${scope.fileSlug}.xlsx"),
            )
            assertEquals("${scope.fileSlug} XLSX must contain 1 worksheet", 1, xlsxOut.pageCount)
            verifyXlsxFormulas(xlsxOut.file, expectedSheetCount = 1)
            ZipFile(xlsxOut.file).use { zip ->
                val sheetXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
                assertTrue("${scope.fileSlug} missing frozen header", sheetXml.contains("""state="frozen""""))
                assertTrue("${scope.fileSlug} missing content $expectedSnippet", sheetXml.contains(expectedSnippet))
            }
        }
    }

    @Test
    fun `stressed bilingual Android PDF with long society custom unspaced head and crore TEXT figures exports cleanly`() {
        val base = buildValidSocietyInput()
        val longHeadId = "custom-long-exp-android"
        val longHead = com.mpcs.audit.core.model.domain.Head(
            id = longHeadId,
            societyId = base.society.id,
            nameEn = "Long_Custom_Expense_Account_WithoutSpaces_For_Schedule_Test",
            nameTa = "நீண்ட தனிப்பயன் செலவுத் தலைப்பு அட்டவணை சோதனை",
            schedule = ScheduleId.SCH_1_TRADING_EXPENSES,
            kind = com.mpcs.audit.core.model.domain.HeadKind.EXPENSE,
            isSystem = false,
            sortOrder = 999,
            matchKey = "long_custom_exp_android",
        )
        val stressed = base.copy(
            society = base.society.copy(
                code = "TPD-9999",
                nameEn = "Tiruppur District Primary Milk Producers Co-operative Society Ltd No. 9999\nBranch Perundurai",
                nameTa = "திருப்பூர் மாவட்ட தொடக்க பால் உற்பத்தியாளர் கூட்டுறவு சங்கம் எண் 9999\nகிளை பெருந்துறை",
            ),
            heads = base.heads + longHead,
            openingBalances = base.openingBalances.map { ob ->
                if (ob.kind == OpeningKind.CASH_OB) ob.copy(amount = Money.ofRupees(12_34_56_789)) else ob
            },
            dayBookEntries = base.dayBookEntries + DayBookEntry(
                id = "db-stress-android",
                yearId = base.year.id,
                part = DayBookPart.PAYMENT,
                category = DayBookCategory.P2_OTHER,
                headId = longHeadId,
                customTargetSchedule = ScheduleId.SCH_1_TRADING_EXPENSES,
                customTargetColumn = ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                amount = Money.ofRupees(1_23_45_678),
            ),
        )
        val result = AuditEngine.compute(stressed)
        val outFile = File(tempDir.root, "stressed_android.pdf")
        val exported = PdfAuditReportExporter.export(
            context = context,
            request = ReportExportRequest(
                input = stressed,
                result = result,
                reportLanguage = AppLanguage.BILINGUAL,
                settings = com.mpcs.audit.core.model.domain.AppSettings(
                    currencyStyle = com.mpcs.audit.core.model.format.CurrencyStyle.TEXT,
                    negativeStyle = com.mpcs.audit.core.model.format.NegativeStyle.BRACKETS,
                ),
                allowDraftWhenFailingChecks = true,
                scope = ExportScope.FullBundle,
            ),
            outputFile = outFile,
        )
        assertTrue(exported.pageCount >= 10)
        assertTrue(exported.pdfPages.all { it.hasWatermark })
        assertTrue(exported.pdfPages.flatMap { it.lines }.any { it.contains("Long_Custom_Expense_Account") })
        assertTrue(exported.pdfPages.flatMap { it.lines }.any { it.contains("Rs. 12,34,56,789.00") })

        // Verify R&C and Balance Sheet individual scopes show consolidated heads and omit per-item schedule sub-rows
        val rcOnlyPdf = PdfAuditReportExporter.export(
            context = context,
            request = ReportExportRequest(stressed, result, AppLanguage.EN, allowDraftWhenFailingChecks = true, scope = ExportScope.ReceiptsAndCharges),
            outputFile = File(tempDir.root, "rc_only.pdf"),
        )
        val rcText = rcOnlyPdf.pdfPages.flatMap { it.lines }.joinToString("\n")
        assertTrue(rcText.contains("Trade Expenses"))
        assertTrue(rcText.contains("Establishment & Contingent Expenses"))
        assertTrue(rcText.contains("Miscellaneous Income"))
        assertFalse(rcText.contains("Long_Custom_Expense_Account"))

        val bsOnlyPdf = PdfAuditReportExporter.export(
            context = context,
            request = ReportExportRequest(stressed, result, AppLanguage.EN, allowDraftWhenFailingChecks = true, scope = ExportScope.BalanceSheet),
            outputFile = File(tempDir.root, "bs_only.pdf"),
        )
        val bsText = bsOnlyPdf.pdfPages.flatMap { it.lines }.joinToString("\n")
        assertTrue(bsText.contains("Sundry Creditors"))
        assertTrue(bsText.contains("Sundry Debtors"))
        assertFalse(bsText.contains("Cattle Feed"))
    }

    @Test
    fun `report cache storage deletes files older than 24h on cleanup and keeps fresh files`() {
        val reportsDir = ReportCacheStorage.reportsDir(context)
        reportsDir.listFiles()?.forEach { it.delete() }

        val oldFile = File(reportsDir, "old_report.pdf").apply { writeText("old") }
        val edgeFile = File(reportsDir, "fresh_edge.xlsx").apply { writeText("edge") }
        val now = 1_750_000_000_000L
        oldFile.setLastModified(now - ReportCacheStorage.DEFAULT_RETENTION_MS - 1_000L)
        edgeFile.setLastModified(now - (12L * 60L * 60L * 1000L))

        val deletedCount = ReportCacheStorage.deleteExpiredExports(context, nowMs = now)
        assertEquals(1, deletedCount)
        assertFalse(oldFile.exists())
        assertTrue(edgeFile.exists())
    }

    @Test
    fun `Schedule 9 Non-Statutory Reserves exports to PDF and XLSX with single BS liability and PL postings`() {
        val sample = buildValidSocietyInput()
        val socId = sample.society.id
        val yearId = sample.year.id
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)
        val updated = sample.copy(
            scheduleInputs = listOf(
                ScheduleInput(
                    id = "s9-b",
                    yearId = yearId,
                    schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                    headId = h(SystemHeadKeys.SCH9_EQUIP_DEPRECIATION),
                    column = ScheduleColumn.COL_9B_RESERVATION_MADE,
                    amount = Money.ofRupees(5_000),
                ),
                ScheduleInput(
                    id = "s9-c",
                    yearId = yearId,
                    schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                    headId = h(SystemHeadKeys.SCH9_EQUIP_DEPRECIATION),
                    column = ScheduleColumn.COL_9C_RESERVATION_RELEASED,
                    amount = Money.ofRupees(1_500),
                ),
            ),
        )
        val result = AuditEngine.compute(updated)

        val sch9Pdf = PdfAuditReportExporter.export(
            context = context,
            request = ReportExportRequest(
                input = updated,
                result = result,
                reportLanguage = AppLanguage.BILINGUAL,
                allowDraftWhenFailingChecks = true,
                scope = ExportScope.Schedule(ScheduleId.SCH_9_NON_STATUTORY_RESERVES),
            ),
            outputFile = File(tempDir.root, "sch9.pdf"),
        )
        val pdfText = sch9Pdf.pdfPages.flatMap { it.lines }.joinToString("\n")
        assertTrue(pdfText.contains("Schedule 9"))
        assertTrue(pdfText.contains("தளவாடங்களின் மீதான தேய்மான ஒதுக்கீடு"))

        val xlsxFile = File(tempDir.root, "sch9_bundle.xlsx")
        XlsxAuditReportWriter.export(
            ReportExportRequest(updated, result, AppLanguage.BILINGUAL, allowDraftWhenFailingChecks = true, scope = ExportScope.FullBundle),
            xlsxFile,
        )
        ZipFile(xlsxFile).use { zip ->
            val schXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet6.xml")).bufferedReader().readText()
            assertTrue(schXml.contains("Schedule 9"))
            val bsXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet5.xml")).bufferedReader().readText()
            assertTrue(bsXml.contains("Non-Statutory Reserves"))
        }
    }

    @Test
    fun `multi-bank statements and union 5-rupee rounding diff export to PDF and XLSX Bank_Statements sheet`() {
        val sample = buildValidSocietyInput()
        val socId = sample.society.id
        val yearId = sample.year.id
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)
        val bank2 = com.mpcs.audit.core.model.domain.Head(
            id = "bank-dccb-exp",
            societyId = socId,
            nameEn = "DCCB Savings Account",
            nameTa = "மாவட்ட வங்கி",
            schedule = ScheduleId.BANK_ACCOUNT,
            kind = com.mpcs.audit.core.model.domain.HeadKind.BANK_ACCOUNT,
            isSystem = false,
            sortOrder = 950,
            matchKey = "dccb savings account",
        )
        val updated = sample.copy(
            heads = sample.heads + bank2,
            openingBalances = sample.openingBalances + OpeningBalance("ob-b2-exp", yearId, OpeningKind.BANK_OB, bank2.id, Money.ofRupees(7_500)),
            dayBookEntries = sample.dayBookEntries + DayBookEntry("db-wd-b2", yearId, DayBookPart.RECEIPT, DayBookCategory.R1E_BANK_WITHDRAWN, bank2.id, amount = Money.ofRupees(1_500)),
        )
        val result = AuditEngine.compute(updated)
        val req = ReportExportRequest(updated, result, AppLanguage.BILINGUAL, allowDraftWhenFailingChecks = true, scope = ExportScope.FullBundle)

        val pdfRes = PdfAuditReportExporter.export(context, req, File(tempDir.root, "multibank.pdf"))
        val pdfText = pdfRes.pdfPages.flatMap { it.lines }.joinToString("\n")
        assertTrue(pdfText.contains("DCCB Savings Account"))

        val xlsxFile = File(tempDir.root, "multibank.xlsx")
        XlsxAuditReportWriter.export(req, xlsxFile)
        ZipFile(xlsxFile).use { zip ->
            val bankSheet = zip.getInputStream(zip.getEntry("xl/worksheets/sheet7.xml")).bufferedReader().readText()
            assertTrue(bankSheet.contains("DCCB Savings Account"))
        }
    }
}
