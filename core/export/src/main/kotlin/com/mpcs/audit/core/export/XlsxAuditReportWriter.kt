package com.mpcs.audit.core.export

import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.types.Money
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin OOXML `.xlsx` multi-sheet workbook generator derived from [AuditReportDocument].
 *
 * Features:
 * - Frozen top header panes (`state="frozen"`) on every worksheet
 * - Dark-blue `#0D3B66` bold white headers matching the PDF report palette
 * - Real Excel formulas (`SUM`, `A+B`, `A+B-C`, Union net equation `A+B-C`) paired with cached values
 * - Indian number grouping (`#,##,##0.00` / currency-prefixed per settings)
 * - Draft banner row when validation checks fail; final export blocked upstream by [ReportExportRequest]
 */
object XlsxAuditReportWriter {

    private const val STYLE_DEFAULT = 0
    private const val STYLE_TITLE = 1
    private const val STYLE_SUBTITLE = 2
    private const val STYLE_BANNER_DRAFT = 3
    private const val STYLE_BANNER_FINAL = 4
    private const val STYLE_HEADER_BLUE = 5
    private const val STYLE_TEXT_WRAP = 6
    private const val STYLE_MONEY = 7
    private const val STYLE_TOTAL_TEXT = 8
    private const val STYLE_TOTAL_MONEY = 9
    private const val STYLE_INT = 10

    private sealed interface XCell {
        val style: Int

        data class Str(val text: String, override val style: Int = STYLE_TEXT_WRAP) : XCell
        data class Num(val value: BigDecimal, override val style: Int = STYLE_MONEY) : XCell
        data class Formula(val formula: String, val cachedValue: BigDecimal, override val style: Int = STYLE_MONEY) : XCell
    }

    private data class SheetDef(
        val name: String,
        val freezeRows: Int,
        val colWidths: List<Int>,
        val rows: List<List<XCell>>,
        val printTitleRowEnd: Int = freezeRows,
    )

    fun export(request: ReportExportRequest, outputFile: File): ExportedReportFile {
        val doc = AuditReportDocumentBuilder.build(request)
        val sheets = buildSheets(doc)

        outputFile.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            writeEntry(zip, "[Content_Types].xml", contentTypesXml(sheets.size))
            writeEntry(zip, "_rels/.rels", rootRelsXml())
            writeEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            writeEntry(zip, "xl/workbook.xml", workbookXml(sheets))
            writeEntry(zip, "xl/styles.xml", stylesXml(doc.settings.currencyStyle))
            sheets.forEachIndexed { idx, sheet ->
                writeEntry(zip, "xl/worksheets/sheet${idx + 1}.xml", sheetXml(sheet))
            }
        }

        return ExportedReportFile(
            file = outputFile,
            format = ExportFormat.XLSX,
            mode = doc.mode,
            language = doc.language,
            pageCount = sheets.size,
            sizeBytes = outputFile.length(),
        )
    }

    private fun buildSheets(doc: AuditReportDocument): List<SheetDef> {
        val lang = doc.language
        val bannerStyle = if (doc.mode == ExportMode.DRAFT) STYLE_BANNER_DRAFT else STYLE_BANNER_FINAL

        fun headerRows(sheetTitle: String): List<List<XCell>> = listOf(
            listOf(XCell.Str("${doc.societyCode} – ${doc.societyName.replace('\n', ' ')} (${doc.yearLabel})", STYLE_TITLE)),
            listOf(XCell.Str("$sheetTitle | ${doc.periodLabel}", STYLE_SUBTITLE)),
            listOf(XCell.Str(doc.bannerText, bannerStyle)),
        )

        // Sheet 1: Summary & Validation Checks
        val summaryRows = buildList {
            addAll(headerRows(t("Summary & Checks", "சுருக்கம் & சரிபார்ப்புகள்", lang)))
            add(
                listOf(
                    XCell.Str("Check ID", STYLE_HEADER_BLUE),
                    XCell.Str(t("Validation Check", "சரிபார்ப்பு", lang), STYLE_HEADER_BLUE),
                    XCell.Str(t("Status", "நிலை", lang), STYLE_HEADER_BLUE),
                    XCell.Str(t("Difference", "வேறுபாடு", lang), STYLE_HEADER_BLUE),
                    XCell.Str(t("Details", "விவரம்", lang), STYLE_HEADER_BLUE),
                ),
            )
            doc.checkRows.forEach { c ->
                add(
                    listOf(
                        XCell.Str(c.checkId, STYLE_DEFAULT),
                        XCell.Str(c.title),
                        XCell.Str(c.status.name, STYLE_DEFAULT),
                        XCell.Num(c.difference.toRupeesBigDecimal()),
                        XCell.Str(c.message),
                    ),
                )
            }
        }
        val sheet1 = SheetDef("Summary_Checks", freezeRows = 4, colWidths = listOf(22, 34, 12, 18, 48), rows = summaryRows)

        // Sheet 2: Union Calculation Sheet with Formulas (A + B - C)
        val u = doc.unionSummary
        val unionRows = buildList {
            addAll(headerRows(u.title))
            add(
                listOf(
                    XCell.Str(t("Section", "பிரிவு", lang), STYLE_HEADER_BLUE),
                    XCell.Str(t("Particulars", "விவரம்", lang), STYLE_HEADER_BLUE),
                    XCell.Str(t("Amount", "தொகை", lang), STYLE_HEADER_BLUE),
                ),
            )
            // Row 5 (1-based) .. Row 20
            add(listOf(XCell.Str("Last Year"), XCell.Str(t("Last-Year O/B", "முந்தைய ஆண்டு தொடக்க இருப்பு", lang)), XCell.Num(u.lastYearOb.toRupeesBigDecimal()))) // row 5
            add(listOf(XCell.Str("Last Year"), XCell.Str(t("Less: Last-year deductions", "கழி: முந்தைய ஆண்டு பிடித்தங்கள்", lang)), XCell.Num(u.lastYearDeductions.toRupeesBigDecimal()))) // row 6
            add(listOf(XCell.Str("Last Year"), XCell.Str(t("Add: Last-year additions", "கூட்டு: முந்தைய ஆண்டு கூடுதல்கள்", lang)), XCell.Num(u.lastYearAdditions.toRupeesBigDecimal()))) // row 7
            add(listOf(XCell.Str("Last Year"), XCell.Str(t("Net Last-Year Receivable (A)", "நிகர முந்தைய ஆண்டு வரவேண்டியது (A)", lang), STYLE_TOTAL_TEXT), XCell.Formula("C5-C6+C7", u.netLastYearReceivableA.toRupeesBigDecimal(), STYLE_TOTAL_MONEY))) // row 8

            add(listOf(XCell.Str("Current Year"), XCell.Str(t("Current-year Union Milk Sales", "நடப்பு ஆண்டு ஒன்றிய பால் விற்பனை", lang)), XCell.Num(u.currentYearUnionSales.toRupeesBigDecimal()))) // row 9
            add(listOf(XCell.Str("Current Year"), XCell.Str(t("Less: Current-year deductions", "கழி: நடப்பு ஆண்டு பிடித்தங்கள்", lang)), XCell.Num(u.currentYearDeductions.toRupeesBigDecimal()))) // row 10
            add(listOf(XCell.Str("Current Year"), XCell.Str(t("Add: Current-year additions", "கூட்டு: நடப்பு ஆண்டு கூடுதல்கள்", lang)), XCell.Num(u.currentYearAdditions.toRupeesBigDecimal()))) // row 11
            add(listOf(XCell.Str("Current Year"), XCell.Str(t("Net Current-Year Receivable (B)", "நிகர நடப்பு ஆண்டு வரவேண்டியது (B)", lang), STYLE_TOTAL_TEXT), XCell.Formula("C9-C10+C11", u.netCurrentYearReceivableB.toRupeesBigDecimal(), STYLE_TOTAL_MONEY))) // row 12

            add(listOf(XCell.Str("Pending"), XCell.Str(t("Pending Union Due (Gross)", "நிலுவை ஒன்றிய வரவேண்டியது (மொத்தம்)", lang)), XCell.Num(u.pendingDueGross.toRupeesBigDecimal()))) // row 13
            add(listOf(XCell.Str("Pending"), XCell.Str(t("Less: Pending deductions", "கழி: நிலுவை பிடித்தங்கள்", lang)), XCell.Num(u.pendingDeductions.toRupeesBigDecimal()))) // row 14
            add(listOf(XCell.Str("Pending"), XCell.Str(t("Add: Pending additions", "கூட்டு: நிலுவை கூடுதல்கள்", lang)), XCell.Num(u.pendingAdditions.toRupeesBigDecimal()))) // row 15
            add(listOf(XCell.Str("Pending"), XCell.Str(t("Net Pending Due (C)", "நிகர நிலுவை (C)", lang), STYLE_TOTAL_TEXT), XCell.Formula("C13-C14+C15", u.netPendingDueC.toRupeesBigDecimal(), STYLE_TOTAL_MONEY))) // row 16

            add(listOf(XCell.Str("Reconciliation"), XCell.Str(t("Calculated Union Receipt (A + B - C)", "கணக்கிடப்பட்ட ஒன்றிய வரவு (A + B - C)", lang), STYLE_TOTAL_TEXT), XCell.Formula("C8+C12-C16", u.calculatedUnionReceipt.toRupeesBigDecimal(), STYLE_TOTAL_MONEY))) // row 17
            add(listOf(XCell.Str("Reconciliation"), XCell.Str(t("Bank-Entered Union Receipt", "வங்கியில் பதிந்த ஒன்றிய வரவு", lang)), XCell.Num(u.bankEnteredUnionReceipt.toRupeesBigDecimal()))) // row 18
            add(listOf(XCell.Str("Reconciliation"), XCell.Str(t("Receipt Difference", "வரவு வேறுபாடு", lang), STYLE_TOTAL_TEXT), XCell.Formula("C17-C18", u.receiptDifference.toRupeesBigDecimal(), STYLE_TOTAL_MONEY))) // row 19
            if (!doc.unionPaymentDifferencePosted.isZero) {
                add(listOf(XCell.Str("Reconciliation"), XCell.Str(t("Trade Expense: Union payment difference", "வியாபாரச் செலவு: ஒன்றிய பில் வேறுபாடு", lang)), XCell.Num(doc.unionPaymentDifferencePosted.toRupeesBigDecimal())))
            }

            if (u.rows.isNotEmpty()) {
                add(listOf(XCell.Str(""), XCell.Str(""), XCell.Str("")))
                add(
                    listOf(
                        XCell.Str(t("Section", "பிரிவு", lang), STYLE_HEADER_BLUE),
                        XCell.Str(t("Head", "தலைப்பு", lang), STYLE_HEADER_BLUE),
                        XCell.Str(t("Direction / Amount", "வகை / தொகை", lang), STYLE_HEADER_BLUE),
                    ),
                )
                u.rows.forEach { line ->
                    val secLabel = when (line.section) {
                        UnionSection.LAST_YEAR -> t("Last Year", "முந்தைய ஆண்டு", lang)
                        UnionSection.CURRENT_YEAR -> t("Current Year", "நடப்பு ஆண்டு", lang)
                        UnionSection.PENDING -> t("Pending", "நிலுவை", lang)
                    }
                    add(listOf(XCell.Str(secLabel), XCell.Str("${line.headLabel} (${line.directionLabel})"), XCell.Num(line.amount.toRupeesBigDecimal())))
                }
            }
        }
        val sheet2 = SheetDef("Union_Calc", freezeRows = 4, colWidths = listOf(18, 46, 20), rows = unionRows)

        // Sheet 3: Receipts & Charges with SUM formulas
        val rcSheet = buildStatementSheet(
            sheetName = "R_and_C",
            doc = doc,
            statements = listOf(doc.rcStatement),
            lang = lang,
        )

        // Sheet 4: Trading & P&L Accounts with SUM formulas
        val tradingPlSheet = buildStatementSheet(
            sheetName = "Trading_PL",
            doc = doc,
            statements = listOf(doc.tradingStatement, doc.plStatement),
            lang = lang,
        )

        // Sheet 5: Balance Sheet with SUM formulas
        val bsSheet = buildStatementSheet(
            sheetName = "Balance_Sheet",
            doc = doc,
            statements = listOf(doc.balanceSheet),
            lang = lang,
        )
        val bankSheet = if (doc.bankAccounts.isNotEmpty()) {
            val bankRows = buildList {
                addAll(headerRows(t("Bank Accounts Statement", "வங்கி கணக்குகள் விவரம்", lang)))
                add(
                    listOf(
                        XCell.Str(t("Bank Account", "வங்கி கணக்கு", lang), STYLE_HEADER_BLUE),
                        XCell.Str(t("Opening Balance", "தொடக்க இருப்பு", lang), STYLE_HEADER_BLUE),
                        XCell.Str(t("Credits (+)", "வரவு (+)", lang), STYLE_HEADER_BLUE),
                        XCell.Str(t("Debits (-)", "பற்று (-)", lang), STYLE_HEADER_BLUE),
                        XCell.Str(t("Closing Balance", "இறுதி இருப்பு", lang), STYLE_HEADER_BLUE),
                    ),
                )
                val startRow = size + 1
                doc.bankAccounts.forEach { b ->
                    val r = size + 1
                    add(
                        listOf(
                            XCell.Str(b.bankLabel),
                            XCell.Num(b.openingBalance.toRupeesBigDecimal()),
                            XCell.Num(b.creditsTotal.toRupeesBigDecimal()),
                            XCell.Num(b.debitsTotal.toRupeesBigDecimal()),
                            XCell.Formula("B$r+C$r-D$r", b.closingBalance.toRupeesBigDecimal()),
                        ),
                    )
                }
                val endRow = size
                val totalOb = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.openingBalance }
                val totalCr = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.creditsTotal }
                val totalDr = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.debitsTotal }
                val totalCb = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.closingBalance }
                add(
                    listOf(
                        XCell.Str(t("Total", "மொத்தம்", lang), STYLE_TOTAL_TEXT),
                        XCell.Formula("SUM(B$startRow:B$endRow)", totalOb.toRupeesBigDecimal(), STYLE_TOTAL_MONEY),
                        XCell.Formula("SUM(C$startRow:C$endRow)", totalCr.toRupeesBigDecimal(), STYLE_TOTAL_MONEY),
                        XCell.Formula("SUM(D$startRow:D$endRow)", totalDr.toRupeesBigDecimal(), STYLE_TOTAL_MONEY),
                        XCell.Formula("SUM(E$startRow:E$endRow)", totalCb.toRupeesBigDecimal(), STYLE_TOTAL_MONEY),
                    ),
                )
            }
            SheetDef("Bank_Statements", freezeRows = 4, colWidths = listOf(38, 20, 20, 20, 20), rows = bankRows)
        } else null

        // Sheet 6: Schedules 1 to 9 (or individual schedule) with A+B, Closing formulas, SUM totals
        fun buildSchedulesSheet(
            sheetName: String,
            sheetHeaderTitle: String,
            schedules: List<ReportScheduleSection>,
        ): SheetDef {
            val schRows = buildList {
                addAll(headerRows(sheetHeaderTitle))
                schedules.forEach { sch ->
                    if (schedules.size > 1) {
                        add(listOf(XCell.Str(sch.title, STYLE_SUBTITLE)))
                    }
                    add(
                        listOf(
                            XCell.Str(t("Sl No", "வ. எண்", lang), STYLE_HEADER_BLUE),
                            XCell.Str(t("LF No", "பே.எண்", lang), STYLE_HEADER_BLUE),
                            XCell.Str(t("Particulars", "விவரம்", lang), STYLE_HEADER_BLUE),
                            XCell.Str(sch.colATitle.replace('\n', ' '), STYLE_HEADER_BLUE),
                            XCell.Str(sch.colBTitle.replace('\n', ' '), STYLE_HEADER_BLUE),
                            XCell.Str(sch.colAPlusBTitle, STYLE_HEADER_BLUE),
                            XCell.Str(sch.colCTitle.replace('\n', ' '), STYLE_HEADER_BLUE),
                            XCell.Str(sch.closingTitle.replace('\n', ' '), STYLE_HEADER_BLUE),
                        ),
                    )
                    val dataStartRow = size + 1 // 1-based Excel row index
                    sch.rows.forEach { r ->
                        val excelRow = size + 1
                        val closingCell: XCell = if (sch.scheduleId == ScheduleId.SCH_6_NET_PROFIT_SHARE &&
                            r.sch6HeadType == Sch6HeadType.RETAINED
                        ) {
                            XCell.Num(Money.ZERO.toRupeesBigDecimal())
                        } else {
                            XCell.Formula("F$excelRow-G$excelRow", r.closingOrTotal.toRupeesBigDecimal())
                        }
                        add(
                            listOf(
                                XCell.Num(BigDecimal.valueOf(r.slNo.toLong()), STYLE_INT),
                                XCell.Str(r.lfNumber, STYLE_DEFAULT),
                                XCell.Str(r.headLabel),
                                XCell.Num(r.colA.toRupeesBigDecimal()),
                                XCell.Num(r.colB.toRupeesBigDecimal()),
                                XCell.Formula("D$excelRow+E$excelRow", r.colAPlusB.toRupeesBigDecimal()),
                                XCell.Num(r.colC.toRupeesBigDecimal()),
                                closingCell,
                            ),
                        )
                    }
                    val dataEndRow = size
                    fun sumOrZero(colLetter: String, fallback: Money): XCell = if (dataEndRow >= dataStartRow) {
                        XCell.Formula("SUM($colLetter$dataStartRow:$colLetter$dataEndRow)", fallback.toRupeesBigDecimal(), STYLE_TOTAL_MONEY)
                    } else {
                        XCell.Num(fallback.toRupeesBigDecimal(), STYLE_TOTAL_MONEY)
                    }

                    add(
                        listOf(
                            XCell.Str("", STYLE_TOTAL_TEXT),
                            XCell.Str("", STYLE_TOTAL_TEXT),
                            XCell.Str(
                                if (sch.scheduleId == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
                                    t("Total (Payable Closing)", "மொத்தம் (கொடுபட வேண்டிய இறுதி)", lang)
                                } else {
                                    t("Total", "மொத்தம்", lang)
                                },
                                STYLE_TOTAL_TEXT,
                            ),
                            sumOrZero("D", sch.totalA),
                            sumOrZero("E", sch.totalB),
                            sumOrZero("F", sch.totalAPlusB),
                            sumOrZero("G", sch.totalC),
                            sumOrZero("H", sch.totalClosingOrTotal),
                        ),
                    )
                    if (sch.scheduleId == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
                        val totRow = size
                        add(
                            listOf(
                                XCell.Str(""), XCell.Str(""),
                                XCell.Str(t("Retained Heads Transferred (→ Schedule 7)", "தக்கவைத்த நிதி மாற்றம் (→ அட்டவணை 7)", lang)),
                                XCell.Str(""), XCell.Str(""), XCell.Str(""), XCell.Str(""),
                                XCell.Num(sch.sch6RetainedTransferred.toRupeesBigDecimal()),
                            ),
                        )
                        add(
                            listOf(
                                XCell.Str("", STYLE_TOTAL_TEXT), XCell.Str("", STYLE_TOTAL_TEXT),
                                XCell.Str(t("Reconciled Net (A + B - C)", "சமன்படுத்தப்பட்ட நிகரம் (A + B - C)", lang), STYLE_TOTAL_TEXT),
                                XCell.Str("", STYLE_TOTAL_TEXT), XCell.Str("", STYLE_TOTAL_TEXT), XCell.Str("", STYLE_TOTAL_TEXT), XCell.Str("", STYLE_TOTAL_TEXT),
                                XCell.Formula("F$totRow-G$totRow", sch.sch6ReconciledNet.toRupeesBigDecimal(), STYLE_TOTAL_MONEY),
                            ),
                        )
                    }
                    add(listOf(XCell.Str("")))
                }
            }
            return SheetDef(
                name = sheetName,
                freezeRows = if (schedules.size > 1) 3 else 4,
                colWidths = listOf(8, 10, 38, 18, 18, 18, 18, 20),
                rows = schRows,
            )
        }

        return when (doc.scope) {
            ExportScope.FullBundle -> listOfNotNull(
                sheet1,
                sheet2,
                rcSheet,
                tradingPlSheet,
                bsSheet,
                buildSchedulesSheet("Schedules_1_9", t("Schedules 1 to 9", "அட்டவணைகள் 1 முதல் 9", lang), doc.schedules),
                bankSheet,
            )
            ExportScope.UnionSheet -> listOf(sheet2)
            ExportScope.ReceiptsAndCharges -> listOf(rcSheet)
            ExportScope.TradingAccount -> listOf(
                buildStatementSheet("Trading", doc, listOf(doc.tradingStatement), lang),
            )
            ExportScope.ProfitAndLoss -> listOf(
                buildStatementSheet("Profit_and_Loss", doc, listOf(doc.plStatement), lang),
            )
            ExportScope.BalanceSheet -> listOf(bsSheet)
            is ExportScope.Schedule -> {
                val target = doc.schedules.first { it.scheduleId == doc.scope.scheduleId }
                listOf(buildSchedulesSheet("Schedule_${doc.scope.scheduleId.scheduleNumber()}", target.title, listOf(target)))
            }
        }
    }

    private fun buildStatementSheet(
        sheetName: String,
        doc: AuditReportDocument,
        statements: List<ReportComparativeStatement>,
        lang: AppLanguage,
    ): SheetDef {
        val bannerStyle = if (doc.mode == ExportMode.DRAFT) STYLE_BANNER_DRAFT else STYLE_BANNER_FINAL
        val rows = buildList {
            add(listOf(XCell.Str("${doc.societyCode} – ${doc.societyName.replace('\n', ' ')} (${doc.yearLabel})", STYLE_TITLE)))
            add(listOf(XCell.Str(statements.joinToString(" & ") { it.title } + " | ${doc.periodLabel}", STYLE_SUBTITLE)))
            add(listOf(XCell.Str(doc.bannerText, bannerStyle)))
            add(
                listOf(
                    XCell.Str(t("Section", "பிரிவு", lang), STYLE_HEADER_BLUE),
                    XCell.Str(t("Particulars", "விவரம்", lang), STYLE_HEADER_BLUE),
                    XCell.Str(t("Current Year", "நடப்பு ஆண்டு", lang), STYLE_HEADER_BLUE),
                    XCell.Str(t("Last Year", "முந்தைய ஆண்டு", lang), STYLE_HEADER_BLUE),
                ),
            )

            fun appendSide(sideTitle: String, sideRows: List<ReportStatementRow>, total: Money, priorTotal: Money) {
                add(listOf(XCell.Str(sideTitle, STYLE_SUBTITLE), XCell.Str(""), XCell.Str(""), XCell.Str("")))
                val startExcel = size + 1
                sideRows.forEach { r ->
                    add(
                        listOf(
                            XCell.Str(sideTitle, STYLE_DEFAULT),
                            XCell.Str(r.label),
                            XCell.Num(r.currentAmount.toRupeesBigDecimal()),
                            XCell.Num(r.priorAmount.toRupeesBigDecimal()),
                        ),
                    )
                }
                val endExcel = size
                val curFormula = if (endExcel >= startExcel) {
                    XCell.Formula("SUM(C$startExcel:C$endExcel)", total.toRupeesBigDecimal(), STYLE_TOTAL_MONEY)
                } else {
                    XCell.Num(total.toRupeesBigDecimal(), STYLE_TOTAL_MONEY)
                }
                val priorFormula = if (endExcel >= startExcel) {
                    XCell.Formula("SUM(D$startExcel:D$endExcel)", priorTotal.toRupeesBigDecimal(), STYLE_TOTAL_MONEY)
                } else {
                    XCell.Num(priorTotal.toRupeesBigDecimal(), STYLE_TOTAL_MONEY)
                }
                add(
                    listOf(
                        XCell.Str("", STYLE_TOTAL_TEXT),
                        XCell.Str("${t("Total", "மொத்தம்", lang)} – $sideTitle", STYLE_TOTAL_TEXT),
                        curFormula,
                        priorFormula,
                    ),
                )
            }

            statements.forEach { st ->
                appendSide(st.leftTitle, st.leftRows, st.leftTotal, st.leftPriorTotal)
                appendSide(st.rightTitle, st.rightRows, st.rightTotal, st.rightPriorTotal)
                if (st.highlightLabel != null && st.highlightAmount != null) {
                    add(
                        listOf(
                            XCell.Str(st.title, STYLE_TOTAL_TEXT),
                            XCell.Str(st.highlightLabel, STYLE_TOTAL_TEXT),
                            XCell.Num(st.highlightAmount.toRupeesBigDecimal(), STYLE_TOTAL_MONEY),
                            XCell.Str(""),
                        ),
                    )
                }
                add(listOf(XCell.Str("")))
            }
        }
        return SheetDef(sheetName, freezeRows = 4, colWidths = listOf(22, 42, 20, 20), rows = rows)
    }

    private fun t(en: String, ta: String, lang: AppLanguage): String =
        AuditReportDocumentBuilder.label(en, ta, lang, singleLine = true)

    private fun Money.toRupeesBigDecimal(): BigDecimal =
        BigDecimal.valueOf(paise).movePointLeft(2)

    private fun writeEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    private fun workbookXml(sheets: List<SheetDef>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheets.forEachIndexed { idx, sheet ->
            append("""<sheet name="${escapeXml(sheet.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("""</sheets>""")
        append("""<definedNames>""")
        sheets.forEachIndexed { idx, sheet ->
            val safeName = sheet.name.replace("'", "''")
            append("""<definedName name="_xlnm.Print_Titles" localSheetId="$idx">'$safeName'!$1:$${sheet.printTitleRowEnd}</definedName>""")
        }
        append("""</definedNames>""")
        append("""</workbook>""")
    }

    private fun stylesXml(currencyStyle: CurrencyStyle): String {
        val indianMoneyFmt = when (currencyStyle) {
            CurrencyStyle.SYMBOL -> """[&gt;=10000000]&quot;₹&quot;##\,##\,##\,##0.00;[&gt;=100000]&quot;₹&quot;##\,##\,##0.00;&quot;₹&quot;#,##0.00"""
            CurrencyStyle.TEXT -> """[&gt;=10000000]&quot;Rs. &quot;##\,##\,##\,##0.00;[&gt;=100000]&quot;Rs. &quot;##\,##\,##0.00;&quot;Rs. &quot;#,##0.00"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="$indianMoneyFmt"/>
    <numFmt numFmtId="165" formatCode="#,##0"/>
  </numFmts>
  <fonts count="5">
    <font><sz val="11"/><color rgb="FF0F172A"/><name val="Noto Sans Tamil"/></font>
    <font><b/><sz val="13"/><color rgb="FF0D3B66"/><name val="Noto Sans Tamil"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Noto Sans Tamil"/></font>
    <font><b/><sz val="11"/><color rgb="FF0F172A"/><name val="Noto Sans Tamil"/></font>
    <font><b/><sz val="11"/><color rgb="FFB91C1C"/><name val="Noto Sans Tamil"/></font>
  </fonts>
  <fills count="5">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0D3B66"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE2E8F0"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFEE2E2"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border><top style="thin"><color rgb="FF334155"/></top><bottom style="double"><color rgb="FF334155"/></bottom></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="11">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="4" fillId="4" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="3" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="2" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment wrapText="1" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment wrapText="1" vertical="top"/></xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment horizontal="right"/></xf>
    <xf numFmtId="0" fontId="3" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment wrapText="1"/></xf>
    <xf numFmtId="164" fontId="3" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right"/></xf>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment horizontal="right"/></xf>
  </cellXfs>
  <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>"""
    }

    private fun sheetXml(sheet: SheetDef): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("""<sheetViews><sheetView workbookViewId="0">""")
        if (sheet.freezeRows > 0) {
            append("""<pane ySplit="${sheet.freezeRows}" topLeftCell="A${sheet.freezeRows + 1}" activePane="bottomLeft" state="frozen"/>""")
        }
        append("""</sheetView></sheetViews>""")
        if (sheet.colWidths.isNotEmpty()) {
            append("""<cols>""")
            sheet.colWidths.forEachIndexed { idx, w ->
                append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
            }
            append("""</cols>""")
        }
        append("""<sheetData>""")
        sheet.rows.forEachIndexed { rIdx, rowCells ->
            val rNum = rIdx + 1
            append("""<row r="$rNum">""")
            rowCells.forEachIndexed { cIdx, cell ->
                val ref = "${colLetter(cIdx)}$rNum"
                when (cell) {
                    is XCell.Str -> {
                        append("""<c r="$ref" t="inlineStr" s="${cell.style}"><is><t xml:space="preserve">${escapeXml(cell.text)}</t></is></c>""")
                    }
                    is XCell.Num -> {
                        append("""<c r="$ref" s="${cell.style}"><v>${cell.value.toPlainString()}</v></c>""")
                    }
                    is XCell.Formula -> {
                        append("""<c r="$ref" s="${cell.style}"><f>${escapeXml(cell.formula)}</f><v>${cell.cachedValue.toPlainString()}</v></c>""")
                    }
                }
            }
            append("""</row>""")
        }
        append("""</sheetData>""")
        append("""</worksheet>""")
    }

    private fun colLetter(zeroBasedIndex: Int): String {
        var n = zeroBasedIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch == '\n' || ch == '\r' || ch == '\t' || ch.code >= 0x20) append(ch)
            }
        }
    }
}

