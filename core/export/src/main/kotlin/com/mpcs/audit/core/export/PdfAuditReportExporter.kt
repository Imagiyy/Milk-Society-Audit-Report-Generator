package com.mpcs.audit.core.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.ui.R as UiR
import java.io.File
import java.io.FileOutputStream

/**
 * Multi-page A4 Android [PdfDocument] report renderer with:
 * - Embedded bundled Noto Sans Tamil + Noto Sans fonts (SIL OFL 1.1)
 * - Dark-blue (`#0D3B66`) white-text headers that repeat automatically across page breaks
 * - Page numbering (`Page X of Y` / `பக்கம் X / Y`)
 * - Rotated translucent `DRAFT` watermark on every page when validation checks fail
 * - Tamil, English, and Bilingual layouts with Indian number grouping
 */
object PdfAuditReportExporter {

    const val DARK_BLUE_HEADER_HEX = 0xFF0D3B66.toInt()
    private const val ZEBRA_BG = 0xFFF1F5F9.toInt()
    private const val TOTAL_BG = 0xFFE2E8F0.toInt()
    private const val DRAFT_BANNER_BG = 0xFFFEE2E2.toInt()
    private const val DRAFT_BANNER_TEXT = 0xFFB91C1C.toInt()
    private const val FINAL_BANNER_BG = 0xFFDCFCE7.toInt()
    private const val FINAL_BANNER_TEXT = 0xFF15803D.toInt()
    private const val BORDER_GRAY = 0xFFCBD5E1.toInt()
    private const val TEXT_PRIMARY = 0xFF0F172A.toInt()
    private const val TEXT_MUTED = 0xFF475569.toInt()
    private const val WATERMARK_COLOR = 0x26B91C1C

    private const val PORTRAIT_W = 595
    private const val PORTRAIT_H = 842
    private const val LANDSCAPE_W = 842
    private const val LANDSCAPE_H = 595
    private const val MARGIN = 28f
    private const val FOOTER_H = 22f

    private data class Fonts(
        val regular: Typeface,
        val bold: Typeface,
    )

    private sealed class DrawElement(val height: Float) {
        data class Banner(
            val text: String,
            val bgColor: Int,
            val textColor: Int,
            val h: Float,
        ) : DrawElement(h)

        data class SectionHeading(
            val text: String,
            val h: Float,
        ) : DrawElement(h)

        data class TableHeaderRow(
            val cells: List<String>,
            val colWidths: List<Float>,
            val alignments: List<Layout.Alignment>,
            val fontSize: Float,
            val h: Float,
        ) : DrawElement(h)

        data class TableDataRow(
            val cells: List<String>,
            val colWidths: List<Float>,
            val alignments: List<Layout.Alignment>,
            val bgColor: Int,
            val bold: Boolean,
            val fontSize: Float,
            val h: Float,
        ) : DrawElement(h)

        data class Spacer(val h: Float) : DrawElement(h)
    }

    private data class PlannedPage(
        val pageNumber: Int,
        val width: Int,
        val height: Int,
        val sectionHeader: String,
        val headerBarHeight: Float,
        val footerHeight: Float,
        val elements: MutableList<DrawElement> = mutableListOf(),
    )

    private class TextLayoutHelper(
        private val fonts: Fonts,
    ) {
        fun buildLayout(
            text: String,
            width: Float,
            textSizeSp: Float,
            bold: Boolean,
            color: Int,
            alignment: Layout.Alignment,
        ): StaticLayout {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = if (bold) fonts.bold else fonts.regular
                textSize = textSizeSp
                this.color = color
            }
            val safeWidth = width.toInt().coerceAtLeast(12)
            return StaticLayout.Builder
                .obtain(text, 0, text.length, tp, safeWidth)
                .setAlignment(alignment)
                .setLineSpacing(1.5f, 1.15f)
                .setIncludePad(true)
                .build()
        }

        fun measureRowHeight(
            cells: List<String>,
            colWidths: List<Float>,
            alignments: List<Layout.Alignment>,
            textSizeSp: Float,
            bold: Boolean,
            vPad: Float = 5f,
        ): Float {
            var maxH = 16f
            cells.forEachIndexed { idx, txt ->
                val layout = buildLayout(
                    text = txt,
                    width = (colWidths[idx] - 8f).coerceAtLeast(10f),
                    textSizeSp = textSizeSp,
                    bold = bold,
                    color = TEXT_PRIMARY,
                    alignment = alignments[idx],
                )
                maxH = maxOf(maxH, layout.height.toFloat() + vPad * 2f)
            }
            return maxH
        }
    }

    fun export(
        context: Context,
        request: ReportExportRequest,
        outputFile: File,
    ): ExportedReportFile {
        val doc = AuditReportDocumentBuilder.build(request)
        val fonts = loadEmbeddedFonts(context)
        val helper = TextLayoutHelper(fonts)
        val pages = paginate(doc, helper)

        outputFile.parentFile?.mkdirs()
        val pdf = PdfDocument()
        val snapshots = mutableListOf<RenderedPdfPageSnapshot>()

        try {
            val totalPages = pages.size
            pages.forEach { page ->
                val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, page.pageNumber).create()
                val pdfPage = pdf.startPage(pageInfo)
                val canvas = pdfPage.canvas
                val capturedLines = renderPage(
                    canvas = canvas,
                    doc = doc,
                    page = page,
                    totalPages = totalPages,
                    fonts = fonts,
                    helper = helper,
                )
                pdf.finishPage(pdfPage)
                snapshots.add(
                    RenderedPdfPageSnapshot(
                        pageNumber = page.pageNumber,
                        repeatedHeaderCount = page.elements.count { it is DrawElement.TableHeaderRow },
                        hasWatermark = doc.mode == ExportMode.DRAFT,
                        lines = capturedLines,
                    ),
                )
            }

            FileOutputStream(outputFile).use { out ->
                pdf.writeTo(out)
            }
        } finally {
            pdf.close()
        }

        return ExportedReportFile(
            file = outputFile,
            format = ExportFormat.PDF,
            mode = doc.mode,
            language = doc.language,
            pageCount = pages.size,
            sizeBytes = outputFile.length(),
            pdfPages = snapshots,
        )
    }

    private fun loadEmbeddedFonts(context: Context): Fonts {
        val regular = buildCombinedTypeface(
            context = context,
            tamilRes = UiR.font.noto_sans_tamil_regular,
            latinRes = UiR.font.noto_sans_regular,
            fallbackWeightBold = false,
        )
        val bold = buildCombinedTypeface(
            context = context,
            tamilRes = UiR.font.noto_sans_tamil_bold,
            latinRes = UiR.font.noto_sans_bold,
            fallbackWeightBold = true,
        )
        return Fonts(regular = regular, bold = bold)
    }

    private fun buildCombinedTypeface(
        context: Context,
        tamilRes: Int,
        latinRes: Int,
        fallbackWeightBold: Boolean,
    ): Typeface {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val res = context.resources
                val tamilFont = Font.Builder(res, tamilRes).build()
                val latinFont = Font.Builder(res, latinRes).build()
                val tamilFamily = FontFamily.Builder(tamilFont).build()
                val latinFamily = FontFamily.Builder(latinFont).build()
                return Typeface.CustomFallbackBuilder(tamilFamily)
                    .addCustomFallback(latinFamily)
                    .build()
            }
        }
        return runCatching { ResourcesCompat.getFont(context, tamilRes) }.getOrNull()
            ?: runCatching { ResourcesCompat.getFont(context, latinRes) }.getOrNull()
            ?: if (fallbackWeightBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun paginate(doc: AuditReportDocument, helper: TextLayoutHelper): List<PlannedPage> {
        val pages = mutableListOf<PlannedPage>()
        var currentPage: PlannedPage? = null
        var yCursor = 0f

        val topLeftTitle = "${doc.societyCode} – ${doc.societyName.replace("\n", " · ")} (${doc.yearLabel})"
        val footerPageSample = when (doc.language) {
            AppLanguage.TA -> "பக்கம் 999 / 999"
            AppLanguage.EN -> "Page 999 of 999"
            AppLanguage.BILINGUAL -> "பக்கம் 999 / 999  |  Page 999 of 999"
        }

        fun measureHeaderBarHeight(width: Int, sectionTitle: String): Float {
            val contentW = width - MARGIN * 2f
            val topRightTitle = "${sectionTitle.replace("\n", " / ")}  [${if (doc.mode == ExportMode.DRAFT) "DRAFT" else "FINAL"}]"
            val leftH = helper.buildLayout(topLeftTitle, (contentW * 0.62f - 10f).coerceAtLeast(40f), 9.5f, bold = true, color = Color.WHITE, alignment = Layout.Alignment.ALIGN_NORMAL).height.toFloat()
            val rightH = helper.buildLayout(topRightTitle, (contentW * 0.35f - 8f).coerceAtLeast(40f), 8.5f, bold = false, color = Color.WHITE, alignment = Layout.Alignment.ALIGN_OPPOSITE).height.toFloat()
            return maxOf(34f, maxOf(leftH, rightH) + 14f)
        }

        fun measureFooterHeight(width: Int): Float {
            val contentW = width - MARGIN * 2f
            val leftH = helper.buildLayout(doc.periodLabel, (contentW * 0.48f).coerceAtLeast(40f), 8f, bold = false, color = TEXT_MUTED, alignment = Layout.Alignment.ALIGN_NORMAL).height.toFloat()
            val rightH = helper.buildLayout(footerPageSample, (contentW * 0.50f).coerceAtLeast(40f), 8f, bold = true, color = TEXT_MUTED, alignment = Layout.Alignment.ALIGN_OPPOSITE).height.toFloat()
            return maxOf(FOOTER_H, maxOf(leftH, rightH) + 8f)
        }

        fun startPage(width: Int, height: Int, sectionTitle: String): PlannedPage {
            val headerH = measureHeaderBarHeight(width, sectionTitle)
            val footerH = measureFooterHeight(width)
            val next = PlannedPage(
                pageNumber = pages.size + 1,
                width = width,
                height = height,
                sectionHeader = sectionTitle.replace("\n", " / "),
                headerBarHeight = headerH,
                footerHeight = footerH,
            )
            pages.add(next)
            currentPage = next
            yCursor = MARGIN + headerH + 8f
            return next
        }

        fun maxY(p: PlannedPage) = p.height - MARGIN - p.footerHeight

        fun ensureSpace(
            needed: Float,
            width: Int,
            height: Int,
            sectionTitle: String,
            repeatHeader: DrawElement.TableHeaderRow? = null,
        ): PlannedPage {
            val existing = currentPage
            if (existing != null && existing.width == width && existing.height == height &&
                yCursor + needed <= maxY(existing)
            ) {
                return existing
            }
            val newPage = startPage(width, height, sectionTitle)
            if (repeatHeader != null) {
                newPage.elements.add(repeatHeader)
                yCursor += repeatHeader.h
            }
            return newPage
        }

        fun emitTable(
            sectionTitle: String,
            subTitle: String?,
            headerCells: List<String>,
            colWidths: List<Float>,
            alignments: List<Layout.Alignment>,
            rows: List<Pair<List<String>, Boolean>>, // cells to isTotalOrHighlight
            pageW: Int = PORTRAIT_W,
            pageH: Int = PORTRAIT_H,
            fontSize: Float = 8.5f,
            headerFontSize: Float = fontSize,
        ) {
            val headerH = helper.measureRowHeight(headerCells, colWidths, alignments, headerFontSize, bold = true, vPad = 8f)
            val headerElem = DrawElement.TableHeaderRow(headerCells, colWidths, alignments, headerFontSize, headerH)
            val firstRowH = rows.firstOrNull()?.let { (cells, isTotal) ->
                helper.measureRowHeight(cells, colWidths, alignments, fontSize, bold = isTotal, vPad = 6f)
            } ?: 0f

            if (subTitle != null) {
                val contentW = pageW - MARGIN * 2f
                val subLayout = helper.buildLayout(subTitle, contentW, 10.5f, bold = true, color = DARK_BLUE_HEADER_HEX, alignment = Layout.Alignment.ALIGN_NORMAL)
                val headElem = DrawElement.SectionHeading(subTitle, maxOf(22f, subLayout.height.toFloat() + 8f))
                val p = ensureSpace(headElem.h + headerH + firstRowH, pageW, pageH, sectionTitle)
                p.elements.add(headElem)
                yCursor += headElem.h
                p.elements.add(headerElem)
                yCursor += headerH
            } else {
                val p = ensureSpace(headerH + firstRowH, pageW, pageH, sectionTitle)
                p.elements.add(headerElem)
                yCursor += headerH
            }

            rows.forEachIndexed { idx, (cells, isTotal) ->
                val rowH = helper.measureRowHeight(cells, colWidths, alignments, fontSize, bold = isTotal, vPad = 6f)
                val p = ensureSpace(rowH, pageW, pageH, sectionTitle, repeatHeader = headerElem)
                val bg = when {
                    isTotal -> TOTAL_BG
                    idx % 2 == 1 -> ZEBRA_BG
                    else -> Color.WHITE
                }
                p.elements.add(
                    DrawElement.TableDataRow(
                        cells = cells,
                        colWidths = colWidths,
                        alignments = alignments,
                        bgColor = bg,
                        bold = isTotal,
                        fontSize = fontSize,
                        h = rowH,
                    ),
                )
                yCursor += rowH
            }
            val pAfter = currentPage
            if (pAfter != null && yCursor + 10f <= maxY(pAfter)) {
                pAfter.elements.add(DrawElement.Spacer(10f))
                yCursor += 10f
            }
        }

        val lang = doc.language
        val portraitContentW = PORTRAIT_W - MARGIN * 2f
        val bannerBg = if (doc.mode == ExportMode.DRAFT) DRAFT_BANNER_BG else FINAL_BANNER_BG
        val bannerFg = if (doc.mode == ExportMode.DRAFT) DRAFT_BANNER_TEXT else FINAL_BANNER_TEXT

        fun addBannerToCurrentPage() {
            val page = currentPage ?: return
            val contentW = page.width - MARGIN * 2f
            val bannerLayout = helper.buildLayout(doc.bannerText, (contentW - 12f).coerceAtLeast(40f), 9f, bold = true, color = bannerFg, alignment = Layout.Alignment.ALIGN_NORMAL)
            val bannerH = maxOf(26f, bannerLayout.height.toFloat() + 10f)
            val bannerElem = DrawElement.Banner(doc.bannerText, bannerBg, bannerFg, bannerH)
            page.elements.add(bannerElem)
            yCursor += bannerElem.h + 6f
        }

        fun emitChecksSummary() {
            val checksTitle = AuditReportDocumentBuilder.label("Validation Summary", "சரிபார்ப்புச் சுருக்கம்", lang, singleLine = true)
            startPage(PORTRAIT_W, PORTRAIT_H, checksTitle)
            addBannerToCurrentPage()
            emitTable(
                sectionTitle = checksTitle,
                subTitle = null,
                headerCells = listOf(
                    AuditReportDocumentBuilder.label("Check", "சரிபார்ப்பு", lang, singleLine = true),
                    AuditReportDocumentBuilder.label("Status", "நிலை", lang, singleLine = true),
                    AuditReportDocumentBuilder.label("Difference", "வேறுபாடு", lang, singleLine = true),
                    AuditReportDocumentBuilder.label("Message", "விவரம்", lang, singleLine = true),
                ),
                colWidths = listOf(portraitContentW * 0.28f, portraitContentW * 0.14f, portraitContentW * 0.20f, portraitContentW * 0.38f),
                alignments = listOf(Layout.Alignment.ALIGN_NORMAL, Layout.Alignment.ALIGN_CENTER, Layout.Alignment.ALIGN_OPPOSITE, Layout.Alignment.ALIGN_NORMAL),
                rows = doc.checkRows.map {
                    listOf(it.title, it.status.name, doc.fmt(it.difference), it.message) to false
                },
            )
        }

        fun emitUnionSheet(includeBanner: Boolean) {
            val u = doc.unionSummary
            val uTitle = u.title
            startPage(PORTRAIT_W, PORTRAIT_H, uTitle)
            if (includeBanner) addBannerToCurrentPage()
            val unionCols = listOf(portraitContentW * 0.24f, portraitContentW * 0.52f, portraitContentW * 0.24f)
            val unionAlign = listOf(Layout.Alignment.ALIGN_NORMAL, Layout.Alignment.ALIGN_NORMAL, Layout.Alignment.ALIGN_OPPOSITE)
            val unionTableRows = buildList {
                add(listOf(AuditReportDocumentBuilder.label("Last Year", "முந்தைய ஆண்டு", lang, true), AuditReportDocumentBuilder.label("Last-Year O/B", "முந்தைய ஆண்டு தொடக்க இருப்பு", lang, true), doc.fmt(u.lastYearOb)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Last Year", "முந்தைய ஆண்டு", lang, true), AuditReportDocumentBuilder.label("Less: Deductions", "கழி: பிடித்தங்கள்", lang, true), doc.fmt(u.lastYearDeductions)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Last Year", "முந்தைய ஆண்டு", lang, true), AuditReportDocumentBuilder.label("Add: Additions", "கூட்டு: கூடுதல்கள்", lang, true), doc.fmt(u.lastYearAdditions)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Last Year", "முந்தைய ஆண்டு", lang, true), AuditReportDocumentBuilder.label("Net Last-Year Receivable (A)", "நிகர முந்தைய ஆண்டு (A)", lang, true), doc.fmt(u.netLastYearReceivableA)) to true)

                add(listOf(AuditReportDocumentBuilder.label("Current Year", "நடப்பு ஆண்டு", lang, true), AuditReportDocumentBuilder.label("Union Milk Sales", "ஒன்றிய பால் விற்பனை", lang, true), doc.fmt(u.currentYearUnionSales)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Current Year", "நடப்பு ஆண்டு", lang, true), AuditReportDocumentBuilder.label("Less: Deductions", "கழி: பிடித்தங்கள்", lang, true), doc.fmt(u.currentYearDeductions)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Current Year", "நடப்பு ஆண்டு", lang, true), AuditReportDocumentBuilder.label("Add: Additions", "கூட்டு: கூடுதல்கள்", lang, true), doc.fmt(u.currentYearAdditions)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Current Year", "நடப்பு ஆண்டு", lang, true), AuditReportDocumentBuilder.label("Net Current-Year Receivable (B)", "நிகர நடப்பு ஆண்டு (B)", lang, true), doc.fmt(u.netCurrentYearReceivableB)) to true)

                add(listOf(AuditReportDocumentBuilder.label("Pending", "நிலுவை", lang, true), AuditReportDocumentBuilder.label("Pending Union Due (Gross)", "நிலுவை ஒன்றிய வரவு (மொத்தம்)", lang, true), doc.fmt(u.pendingDueGross)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Pending", "நிலுவை", lang, true), AuditReportDocumentBuilder.label("Less: Pending Deductions", "கழி: நிலுவை பிடித்தங்கள்", lang, true), doc.fmt(u.pendingDeductions)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Pending", "நிலுவை", lang, true), AuditReportDocumentBuilder.label("Add: Pending Additions", "கூட்டு: நிலுவை கூடுதல்கள்", lang, true), doc.fmt(u.pendingAdditions)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Pending", "நிலுவை", lang, true), AuditReportDocumentBuilder.label("Net Pending Due (C)", "நிகர நிலுவை (C)", lang, true), doc.fmt(u.netPendingDueC)) to true)

                add(listOf(AuditReportDocumentBuilder.label("Summary", "சுருக்கம்", lang, true), AuditReportDocumentBuilder.label("Calculated Union Receipt (A + B - C)", "கணக்கிடப்பட்ட ஒன்றிய வரவு (A + B - C)", lang, true), doc.fmt(u.calculatedUnionReceipt)) to true)
                add(listOf(AuditReportDocumentBuilder.label("Summary", "சுருக்கம்", lang, true), AuditReportDocumentBuilder.label("Bank-Entered Union Receipt", "வங்கி ஒன்றிய வரவு", lang, true), doc.fmt(u.bankEnteredUnionReceipt)) to false)
                add(listOf(AuditReportDocumentBuilder.label("Summary", "சுருக்கம்", lang, true), AuditReportDocumentBuilder.label("Receipt Difference", "வேறுபாடு", lang, true), doc.fmt(u.receiptDifference)) to true)
                if (!doc.unionPaymentDifferencePosted.isZero) {
                    add(
                        listOf(
                            AuditReportDocumentBuilder.label("Summary", "சுருக்கம்", lang, true),
                            AuditReportDocumentBuilder.label("Trade Expense: Union payment difference", "வியாபாரச் செலவு: ஒன்றிய பில் வேறுபாடு", lang, true),
                            doc.fmt(doc.unionPaymentDifferencePosted),
                        ) to false,
                    )
                }
            }
            emitTable(
                sectionTitle = uTitle,
                subTitle = AuditReportDocumentBuilder.label("Reconciliation (A + B - C)", "ஒப்பீடு (A + B - C)", lang, true),
                headerCells = listOf(
                    AuditReportDocumentBuilder.label("Section", "பிரிவு", lang, true),
                    AuditReportDocumentBuilder.label("Particulars", "விவரம்", lang, true),
                    AuditReportDocumentBuilder.label("Amount", "தொகை", lang, true),
                ),
                colWidths = unionCols,
                alignments = unionAlign,
                rows = unionTableRows,
            )

            if (u.rows.isNotEmpty()) {
                emitTable(
                    sectionTitle = uTitle,
                    subTitle = AuditReportDocumentBuilder.label("Entered Union Deductions & Additions", "பதிந்த ஒன்றிய பிடித்தங்கள் & கூடுதல்கள்", lang, true),
                    headerCells = listOf(
                        AuditReportDocumentBuilder.label("Section", "பிரிவு", lang, true),
                        AuditReportDocumentBuilder.label("Head", "தலைப்பு", lang, true),
                        AuditReportDocumentBuilder.label("Amount", "தொகை", lang, true),
                    ),
                    colWidths = unionCols,
                    alignments = unionAlign,
                    rows = u.rows.map { r ->
                        val sName = when (r.section) {
                            UnionSection.LAST_YEAR -> AuditReportDocumentBuilder.label("Last Year", "முந்தைய ஆண்டு", lang, true)
                            UnionSection.CURRENT_YEAR -> AuditReportDocumentBuilder.label("Current Year", "நடப்பு ஆண்டு", lang, true)
                            UnionSection.PENDING -> AuditReportDocumentBuilder.label("Pending", "நிலுவை", lang, true)
                        }
                        listOf(sName, "${r.headLabel} (${r.directionLabel})", doc.fmt(r.amount)) to false
                    },
                )
            }
        }

        val stmtCols = listOf(portraitContentW * 0.56f, portraitContentW * 0.22f, portraitContentW * 0.22f)
        val stmtAlign = listOf(Layout.Alignment.ALIGN_NORMAL, Layout.Alignment.ALIGN_OPPOSITE, Layout.Alignment.ALIGN_OPPOSITE)
        val stmtHeader = listOf(
            AuditReportDocumentBuilder.label("Particulars", "விவரம்", lang, singleLine = true),
            AuditReportDocumentBuilder.label("Current Year", "நடப்பு ஆண்டு", lang, singleLine = true),
            AuditReportDocumentBuilder.label("Last Year", "முந்தைய ஆண்டு", lang, singleLine = true),
        )
        val totalLbl = AuditReportDocumentBuilder.label("Total", "மொத்தம்", lang, singleLine = true)

        fun emitComparativeStatement(st: ReportComparativeStatement, includeBanner: Boolean = false) {
            startPage(PORTRAIT_W, PORTRAIT_H, st.title)
            if (includeBanner) addBannerToCurrentPage()
            val leftTableRows = st.leftRows.map { listOf(it.label, doc.fmt(it.currentAmount), doc.fmt(it.priorAmount)) to false } +
                (listOf("$totalLbl – ${st.leftTitle}", doc.fmt(st.leftTotal), doc.fmt(st.leftPriorTotal)) to true)
            emitTable(st.title, st.leftTitle, stmtHeader, stmtCols, stmtAlign, leftTableRows)

            val rightTableRows = st.rightRows.map { listOf(it.label, doc.fmt(it.currentAmount), doc.fmt(it.priorAmount)) to false } +
                (listOf("$totalLbl – ${st.rightTitle}", doc.fmt(st.rightTotal), doc.fmt(st.rightPriorTotal)) to true)
            emitTable(st.title, st.rightTitle, stmtHeader, stmtCols, stmtAlign, rightTableRows)
        }

        fun emitSchedules(targetSchedules: List<ReportScheduleSection>, sectionHeader: String, includeBanner: Boolean = false) {
            startPage(LANDSCAPE_W, LANDSCAPE_H, sectionHeader)
            if (includeBanner) addBannerToCurrentPage()
            val landW = LANDSCAPE_W - MARGIN * 2f
            val schCols = listOf(
                landW * 0.038f,
                landW * 0.055f,
                landW * 0.282f,
                landW * 0.125f,
                landW * 0.125f,
                landW * 0.125f,
                landW * 0.125f,
                landW * 0.125f,
            )
            val schAlign = listOf(
                Layout.Alignment.ALIGN_OPPOSITE,
                Layout.Alignment.ALIGN_CENTER,
                Layout.Alignment.ALIGN_NORMAL,
                Layout.Alignment.ALIGN_OPPOSITE,
                Layout.Alignment.ALIGN_OPPOSITE,
                Layout.Alignment.ALIGN_OPPOSITE,
                Layout.Alignment.ALIGN_OPPOSITE,
                Layout.Alignment.ALIGN_OPPOSITE,
            )

            targetSchedules.forEach { sch ->
                val headers = listOf(
                    AuditReportDocumentBuilder.label("Sl", "வ.எ", lang, true),
                    AuditReportDocumentBuilder.label("LF", "பே.எ", lang, true),
                    AuditReportDocumentBuilder.label("Particulars", "விவரம்", lang, true),
                    sch.colATitle,
                    sch.colBTitle,
                    sch.colAPlusBTitle,
                    sch.colCTitle,
                    sch.closingTitle,
                )
                val dataRows = buildList {
                    sch.rows.forEach { r ->
                        val closeDisplay = if (sch.scheduleId == ScheduleId.SCH_6_NET_PROFIT_SHARE &&
                            r.sch6HeadType == Sch6HeadType.RETAINED
                        ) {
                            "${doc.fmt(r.colB)}\n(→ Sch 7)"
                        } else {
                            doc.fmt(r.closingOrTotal)
                        }
                        add(
                            listOf(
                                r.slNo.toString(),
                                r.lfNumber,
                                r.headLabel,
                                doc.fmt(r.colA),
                                doc.fmt(r.colB),
                                doc.fmt(r.colAPlusB),
                                doc.fmt(r.colC),
                                closeDisplay,
                            ) to false,
                        )
                    }
                    add(
                        listOf(
                            "", "",
                            if (sch.scheduleId == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
                                AuditReportDocumentBuilder.label("Total (Payable Closing)", "மொத்தம் (கொடுபட வேண்டிய இறுதி)", lang, true)
                            } else {
                                totalLbl
                            },
                            doc.fmt(sch.totalA),
                            doc.fmt(sch.totalB),
                            doc.fmt(sch.totalAPlusB),
                            doc.fmt(sch.totalC),
                            doc.fmt(sch.totalClosingOrTotal),
                        ) to true,
                    )
                    if (sch.scheduleId == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
                        add(
                            listOf(
                                "", "",
                                AuditReportDocumentBuilder.label("Retained Heads Transferred (→ Schedule 7)", "தக்கவைத்த நிதி மாற்றம் (→ அட்டவணை 7)", lang, true),
                                "", "", "", "",
                                doc.fmt(sch.sch6RetainedTransferred),
                            ) to false,
                        )
                        add(
                            listOf(
                                "", "",
                                AuditReportDocumentBuilder.label("Reconciled Net (A + B - C)", "சமன்படுத்தப்பட்ட நிகரம் (A + B - C)", lang, true),
                                "", "", "", "",
                                doc.fmt(sch.sch6ReconciledNet),
                            ) to true,
                        )
                    }
                }

                emitTable(
                    sectionTitle = sectionHeader,
                    subTitle = if (targetSchedules.size > 1) sch.title else null,
                    headerCells = headers,
                    colWidths = schCols,
                    alignments = schAlign,
                    rows = dataRows,
                    pageW = LANDSCAPE_W,
                    pageH = LANDSCAPE_H,
                    fontSize = 8f,
                    headerFontSize = 7.4f,
                )
            }
        }

        fun emitBankStatements() {
            if (doc.bankAccounts.isEmpty()) return
            val title = AuditReportDocumentBuilder.label("Bank Accounts Statement", "வங்கி கணக்குகள் விவரம்", lang, singleLine = true)
            startPage(PORTRAIT_W, PORTRAIT_H, title)
            val bankCols = listOf(
                portraitContentW * 0.32f,
                portraitContentW * 0.17f,
                portraitContentW * 0.17f,
                portraitContentW * 0.17f,
                portraitContentW * 0.17f,
            )
            val bankAlign = listOf(
                Layout.Alignment.ALIGN_NORMAL,
                Layout.Alignment.ALIGN_OPPOSITE,
                Layout.Alignment.ALIGN_OPPOSITE,
                Layout.Alignment.ALIGN_OPPOSITE,
                Layout.Alignment.ALIGN_OPPOSITE,
            )
            val totalOb = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.openingBalance }
            val totalCr = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.creditsTotal }
            val totalDr = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.debitsTotal }
            val totalCb = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.closingBalance }
            val rows = doc.bankAccounts.map { b ->
                listOf(b.bankLabel, doc.fmt(b.openingBalance), doc.fmt(b.creditsTotal), doc.fmt(b.debitsTotal), doc.fmt(b.closingBalance)) to false
            } + (listOf(totalLbl, doc.fmt(totalOb), doc.fmt(totalCr), doc.fmt(totalDr), doc.fmt(totalCb)) to true)
            emitTable(
                sectionTitle = title,
                subTitle = AuditReportDocumentBuilder.label("Bank-wise Opening, Credits, Debits & Closing Balance", "வங்கி வாரியான தொடக்க, வரவு, பற்று மற்றும் இறுதி இருப்பு", lang, true),
                headerCells = listOf(
                    AuditReportDocumentBuilder.label("Bank Account", "வங்கி கணக்கு", lang, true),
                    AuditReportDocumentBuilder.label("Opening", "தொடக்கம்", lang, true),
                    AuditReportDocumentBuilder.label("Credits (+)", "வரவு (+)", lang, true),
                    AuditReportDocumentBuilder.label("Debits (-)", "பற்று (-)", lang, true),
                    AuditReportDocumentBuilder.label("Closing", "இறுதி இருப்பு", lang, true),
                ),
                colWidths = bankCols,
                alignments = bankAlign,
                rows = rows,
            )
        }

        when (doc.scope) {
            ExportScope.FullBundle -> {
                emitChecksSummary()
                emitUnionSheet(includeBanner = false)
                emitBankStatements()
                emitComparativeStatement(doc.rcStatement)
                emitComparativeStatement(doc.tradingStatement)
                emitComparativeStatement(doc.plStatement)
                emitComparativeStatement(doc.balanceSheet)
                val schTitle = AuditReportDocumentBuilder.label("Schedules 1 to 9", "அட்டவணைகள் 1 முதல் 9", lang, singleLine = true)
                emitSchedules(doc.schedules, schTitle, includeBanner = false)
            }
            ExportScope.UnionSheet -> emitUnionSheet(includeBanner = true)
            ExportScope.ReceiptsAndCharges -> emitComparativeStatement(doc.rcStatement, includeBanner = true)
            ExportScope.TradingAccount -> emitComparativeStatement(doc.tradingStatement, includeBanner = true)
            ExportScope.ProfitAndLoss -> emitComparativeStatement(doc.plStatement, includeBanner = true)
            ExportScope.BalanceSheet -> emitComparativeStatement(doc.balanceSheet, includeBanner = true)
            is ExportScope.Schedule -> {
                val target = doc.schedules.first { it.scheduleId == doc.scope.scheduleId }
                emitSchedules(listOf(target), target.title, includeBanner = true)
            }
        }

        return pages
    }

    private fun renderPage(
        canvas: Canvas,
        doc: AuditReportDocument,
        page: PlannedPage,
        totalPages: Int,
        fonts: Fonts,
        helper: TextLayoutHelper,
    ): List<String> {
        val captured = mutableListOf<String>()
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER_GRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }

        // Top Dark-Blue Report Header Bar on every page (dynamically sized to prevent vertical overflow)
        val contentW = page.width - MARGIN * 2f
        fillPaint.color = DARK_BLUE_HEADER_HEX
        canvas.drawRect(MARGIN, MARGIN, page.width - MARGIN, MARGIN + page.headerBarHeight, fillPaint)

        val topLeftTitle = "${doc.societyCode} – ${doc.societyName.replace("\n", " · ")} (${doc.yearLabel})"
        val topRightTitle = "${page.sectionHeader}  [${if (doc.mode == ExportMode.DRAFT) "DRAFT" else "FINAL"}]"
        captured.add(topLeftTitle)
        captured.add(topRightTitle)

        val leftLayout = helper.buildLayout(topLeftTitle, (contentW * 0.62f - 10f).coerceAtLeast(40f), 9.5f, bold = true, color = Color.WHITE, alignment = Layout.Alignment.ALIGN_NORMAL)
        drawTextInCanvas(
            canvas,
            leftLayout,
            MARGIN + 8f,
            MARGIN + ((page.headerBarHeight - leftLayout.height) / 2f).coerceAtLeast(4f),
        )
        val rightLayout = helper.buildLayout(topRightTitle, (contentW * 0.35f - 8f).coerceAtLeast(40f), 8.5f, bold = false, color = Color.WHITE, alignment = Layout.Alignment.ALIGN_OPPOSITE)
        drawTextInCanvas(
            canvas,
            rightLayout,
            MARGIN + contentW * 0.63f,
            MARGIN + ((page.headerBarHeight - rightLayout.height) / 2f).coerceAtLeast(4f),
        )

        var y = MARGIN + page.headerBarHeight + 8f
        for (elem in page.elements) {
            when (elem) {
                is DrawElement.Banner -> {
                    fillPaint.color = elem.bgColor
                    canvas.drawRoundRect(RectF(MARGIN, y, page.width - MARGIN, y + elem.h), 4f, 4f, fillPaint)
                    val bLayout = helper.buildLayout(elem.text, (contentW - 12f).coerceAtLeast(40f), 9f, bold = true, color = elem.textColor, alignment = Layout.Alignment.ALIGN_NORMAL)
                    drawTextInCanvas(
                        canvas,
                        bLayout,
                        MARGIN + 6f,
                        y + ((elem.h - bLayout.height) / 2f).coerceAtLeast(3f),
                    )
                    captured.add(elem.text)
                    y += elem.h + 6f
                }

                is DrawElement.SectionHeading -> {
                    val sLayout = helper.buildLayout(elem.text, contentW, 10.5f, bold = true, color = DARK_BLUE_HEADER_HEX, alignment = Layout.Alignment.ALIGN_NORMAL)
                    drawTextInCanvas(
                        canvas,
                        sLayout,
                        MARGIN,
                        y + 2f,
                    )
                    captured.add(elem.text)
                    y += elem.h
                }

                is DrawElement.TableHeaderRow -> {
                    fillPaint.color = DARK_BLUE_HEADER_HEX
                    canvas.drawRect(MARGIN, y, page.width - MARGIN, y + elem.h, fillPaint)
                    var x = MARGIN
                    elem.cells.forEachIndexed { idx, txt ->
                        val w = elem.colWidths[idx]
                        val layout = helper.buildLayout(txt, (w - 8f).coerceAtLeast(10f), elem.fontSize, bold = true, color = Color.WHITE, alignment = elem.alignments[idx])
                        canvas.save()
                        canvas.clipRect(x + 1f, y + 0.5f, x + w - 1f, y + elem.h - 0.5f)
                        drawTextInCanvas(canvas, layout, x + 4f, y + ((elem.h - layout.height) / 2f).coerceAtLeast(2f))
                        canvas.restore()
                        x += w
                    }
                    captured.add(elem.cells.joinToString(" | "))
                    y += elem.h
                }

                is DrawElement.TableDataRow -> {
                    fillPaint.color = elem.bgColor
                    canvas.drawRect(MARGIN, y, page.width - MARGIN, y + elem.h, fillPaint)
                    canvas.drawRect(MARGIN, y, page.width - MARGIN, y + elem.h, borderPaint)
                    var x = MARGIN
                    elem.cells.forEachIndexed { idx, txt ->
                        val w = elem.colWidths[idx]
                        if (idx > 0) {
                            canvas.drawLine(x, y, x, y + elem.h, borderPaint)
                        }
                        val layout = helper.buildLayout(txt, (w - 8f).coerceAtLeast(10f), elem.fontSize, bold = elem.bold, color = TEXT_PRIMARY, alignment = elem.alignments[idx])
                        canvas.save()
                        canvas.clipRect(x + 1f, y + 0.5f, x + w - 1f, y + elem.h - 0.5f)
                        drawTextInCanvas(canvas, layout, x + 4f, y + ((elem.h - layout.height) / 2f).coerceAtLeast(2f))
                        canvas.restore()
                        x += w
                    }
                    captured.add(elem.cells.joinToString(" | "))
                    y += elem.h
                }

                is DrawElement.Spacer -> {
                    y += elem.h
                }
            }
        }

        // Diagonal DRAFT Watermark clipped inside page body bounds so it never collides with header/footer
        if (doc.mode == ExportMode.DRAFT) {
            val bodyTop = MARGIN + page.headerBarHeight + 2f
            val bodyBottom = page.height - MARGIN - page.footerHeight - 2f
            val bodyW = (page.width - MARGIN * 2f).coerceAtLeast(100f)
            val bodyH = (bodyBottom - bodyTop).coerceAtLeast(100f)
            val midX = page.width / 2f
            val midY = (bodyTop + bodyBottom) / 2f
            val parts = doc.draftWatermarkText.split(" / ").map { it.trim() }.filter { it.isNotEmpty() }
            val wmLines = if (parts.size >= 2) listOf(parts[0], parts.drop(1).joinToString(" / ")) else listOf(doc.draftWatermarkText)
            val maxWmWidth = bodyW * 0.88f
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.bold
                color = WATERMARK_COLOR
                textAlign = Paint.Align.CENTER
                textSize = 28f
            }
            while (wmPaint.textSize > 14f && wmLines.maxOf { wmPaint.measureText(it) } > maxWmWidth) {
                wmPaint.textSize -= 2f
            }
            val lineGap = wmPaint.textSize * 1.25f
            canvas.save()
            canvas.clipRect(MARGIN, bodyTop, page.width - MARGIN, bodyBottom)
            canvas.rotate(-28f, midX, midY)
            if (wmLines.size == 1) {
                canvas.drawText(wmLines[0], midX, midY + wmPaint.textSize * 0.35f, wmPaint)
            } else {
                val startY = midY - ((wmLines.size - 1) * lineGap) / 2f + wmPaint.textSize * 0.3f
                wmLines.forEachIndexed { idx, line ->
                    canvas.drawText(line, midX, startY + idx * lineGap, wmPaint)
                }
            }
            canvas.restore()
            captured.add("WATERMARK: ${doc.draftWatermarkText}")
        }

        // Page number footer ("Page X of Y" / "பக்கம் X / Y")
        val pageLabel = when (doc.language) {
            AppLanguage.TA -> "பக்கம் ${page.pageNumber} / $totalPages"
            AppLanguage.EN -> "Page ${page.pageNumber} of $totalPages"
            AppLanguage.BILINGUAL -> "பக்கம் ${page.pageNumber} / $totalPages  |  Page ${page.pageNumber} of $totalPages"
        }
        val footerY = page.height - MARGIN - page.footerHeight + 4f
        drawTextInCanvas(
            canvas,
            helper.buildLayout(doc.periodLabel, (contentW * 0.48f).coerceAtLeast(40f), 8f, bold = false, color = TEXT_MUTED, alignment = Layout.Alignment.ALIGN_NORMAL),
            MARGIN,
            footerY,
        )
        drawTextInCanvas(
            canvas,
            helper.buildLayout(pageLabel, (contentW * 0.50f).coerceAtLeast(40f), 8f, bold = true, color = TEXT_MUTED, alignment = Layout.Alignment.ALIGN_OPPOSITE),
            MARGIN + contentW * 0.5f,
            footerY,
        )
        captured.add(pageLabel)

        return captured
    }

    private fun drawTextInCanvas(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
