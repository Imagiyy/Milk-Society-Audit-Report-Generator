package com.mpcs.audit.core.export.desktop

import com.mpcs.audit.core.export.*
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Money
import org.apache.fop.apps.FOUserAgent
import org.apache.fop.apps.FopFactory
import org.apache.fop.apps.MimeConstants
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.text.BreakIterator
import java.util.Locale
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.sax.SAXResult

/**
 * Production Desktop PDF & XLSX exporter powered by Apache FOP 2.10 (vector PDF with embedded
 * Noto Sans Tamil + Noto Sans fonts) and [XlsxAuditReportWriter] (formula-live OOXML `.xlsx`).
 */
object DesktopPdfReportExporter {

    private data class CachedFopContext(
        val fontDir: File,
        val fopFactory: FopFactory,
    )

    private val fopContext: CachedFopContext by lazy {
        val fontDir = Files.createTempDirectory("mpcs_desktop_fop_fonts").toFile()
        Runtime.getRuntime().addShutdownHook(Thread { runCatching { fontDir.deleteRecursively() } })

        fun stageFont(name: String): String {
            val dest = File(fontDir, name)
            dest.writeBytes(loadFontBytes(name))
            return dest.toURI().toString()
        }

        val tamilRegUri = stageFont("noto_sans_tamil_regular.ttf")
        val tamilBoldUri = stageFont("noto_sans_tamil_bold.ttf")
        val latinRegUri = stageFont("noto_sans_regular.ttf")
        val latinBoldUri = stageFont("noto_sans_bold.ttf")

        val fopConfXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <fop version="1.0">
              <strict-configuration>true</strict-configuration>
              <complex-scripts disabled="false"/>
              <renderers>
                <renderer mime="application/pdf">
                  <fonts>
                    <font embed-url="$tamilRegUri" embedding-mode="subset">
                      <font-triplet name="MpcsTamil" style="normal" weight="normal"/>
                    </font>
                    <font embed-url="$tamilBoldUri" embedding-mode="subset">
                      <font-triplet name="MpcsTamil" style="normal" weight="bold"/>
                    </font>
                    <font embed-url="$latinRegUri" embedding-mode="subset">
                      <font-triplet name="MpcsLatin" style="normal" weight="normal"/>
                    </font>
                    <font embed-url="$latinBoldUri" embedding-mode="subset">
                      <font-triplet name="MpcsLatin" style="normal" weight="bold"/>
                    </font>
                  </fonts>
                </renderer>
              </renderers>
            </fop>
        """.trimIndent().trim()

        val factory = FopFactory.newInstance(
            fontDir.toURI(),
            ByteArrayInputStream(fopConfXml.toByteArray(Charsets.UTF_8)),
        )
        CachedFopContext(fontDir = fontDir, fopFactory = factory)
    }

    private fun loadFontBytes(name: String): ByteArray {
        val cl = DesktopPdfReportExporter::class.java.classLoader
        return cl.getResourceAsStream(name)?.use { it.readBytes() }
            ?: error("Bundled font resource not found on classpath: $name")
    }

    private fun escapeXml(raw: String): String = buildString(raw.length + 16) {
        raw.replace("→", "->").forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun softWrapHints(raw: String): String {
        val out = StringBuilder(raw.length + 16)
        raw.split('\n').forEachIndexed { lineIdx, line ->
            if (lineIdx > 0) out.append('\n')
            var i = 0
            while (i < line.length) {
                if (line[i].isWhitespace()) {
                    out.append(line[i])
                    i++
                    continue
                }
                var j = i
                while (j < line.length && !line[j].isWhitespace()) j++
                val token = line.substring(i, j)
                // Insert zero-width spaces after breakable punctuation while keeping short
                // slash abbreviations (O/B, C/B, b/d, c/d) and negative signs (-500) intact.
                val punctuated = buildString(token.length + 4) {
                    for (k in token.indices) {
                        val c = token[k]
                        append(c)
                        val next = token.getOrNull(k + 1)
                        val shouldHint = when (c) {
                            '_', '–', ',', ':', ';' -> next != null
                            '/' -> token.length > 3 && next != null
                            '-' -> next != null && next.isLetter()
                            else -> false
                        }
                        if (shouldHint) append('\u200B')
                    }
                }
                // Split ultra-long unspaced runs at Unicode grapheme cluster boundaries so Tamil
                // vowel signs / virama ligatures never break across lines.
                punctuated.split('\u200B').forEachIndexed { segIdx, seg ->
                    if (segIdx > 0) out.append('\u200B')
                    if (seg.length <= 16) {
                        out.append(seg)
                    } else {
                        val bi = BreakIterator.getCharacterInstance(Locale.forLanguageTag("ta-IN"))
                        bi.setText(seg)
                        var start = bi.first()
                        var end = bi.next()
                        var clusters = 0
                        while (end != BreakIterator.DONE) {
                            out.append(seg, start, end)
                            clusters++
                            if (clusters >= 14 && end < seg.length) {
                                out.append('\u200B')
                                clusters = 0
                            }
                            start = end
                            end = bi.next()
                        }
                    }
                }
                i = j
            }
        }
        return out.toString()
    }

    private fun foBlocks(raw: String, wrap: Boolean = true, extraAttrs: String = ""): String {
        val lines = raw.split('\n')
        val wrapAttr = if (wrap) """ wrap-option="wrap" line-height="1.22"""" else ""
        val attrs = "$wrapAttr${if (extraAttrs.isNotBlank()) " $extraAttrs" else ""}"
        return lines.joinToString("") { line ->
            "<fo:block$attrs>${escapeXml(if (wrap) softWrapHints(line) else line)}</fo:block>"
        }
    }

    private fun fontFamilyFor(lang: AppLanguage): String = when (lang) {
        AppLanguage.TA, AppLanguage.BILINGUAL -> "MpcsTamil, MpcsLatin, sans-serif"
        AppLanguage.EN -> "MpcsLatin, MpcsTamil, sans-serif"
    }

    fun exportPdf(request: ReportExportRequest, outputPdf: File): File {
        val doc = AuditReportDocumentBuilder.build(request)
        return exportPdf(doc, outputPdf)
    }

    fun exportXlsx(request: ReportExportRequest, outputXlsx: File): File {
        outputXlsx.parentFile?.mkdirs()
        XlsxAuditReportWriter.export(request, outputXlsx)
        return outputXlsx
    }

    fun exportPdf(
        doc: AuditReportDocument,
        outputPdf: File,
        configureUserAgent: ((FOUserAgent) -> Unit)? = null,
    ): File {
        outputPdf.parentFile?.mkdirs()
        val fopFactory = fopContext.fopFactory
        val foXml = buildXslFoDocument(doc)
        val userAgent = fopFactory.newFOUserAgent().apply {
            producer = "MPCS Audit Desktop (Apache FOP 2.10)"
            title = "${doc.societyCode} - ${doc.societyName.replace("\n", " · ")} (${doc.yearLabel})"
            configureUserAgent?.invoke(this)
        }

        val dbf = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            isXIncludeAware = false
            isExpandEntityReferences = false
        }
        val foDocument = dbf.newDocumentBuilder().parse(ByteArrayInputStream(foXml.toByteArray(Charsets.UTF_8)))

        val pdfBytes = ByteArrayOutputStream().use { out ->
            val fop = fopFactory.newFop(MimeConstants.MIME_PDF, userAgent, out)
            val tf = TransformerFactory.newInstance().apply {
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "") }
                runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalStylesheet", "") }
            }
            tf.newTransformer().transform(DOMSource(foDocument), SAXResult(fop.defaultHandler))
            out.toByteArray()
        }
        outputPdf.writeBytes(pdfBytes)
        return outputPdf
    }

    private fun buildXslFoDocument(doc: AuditReportDocument): String {
        val ff = fontFamilyFor(doc.language)
        val cleanSocietyName = doc.societyName.replace("\n", " · ")
        val bannerLine = escapeXml(softWrapHints("${doc.societyCode} – $cleanSocietyName (${doc.yearLabel})"))
        val statusBadge = if (doc.mode == ExportMode.DRAFT) "DRAFT" else "FINAL"
        val bannerSub = escapeXml("${doc.periodLabel} · ${doc.yearStatusLabel} · [$statusBadge]")

        val statusBannerBlock = run {
            val isDraft = doc.mode == ExportMode.DRAFT
            val bg = if (isDraft) "#FEE2E2" else "#DCFCE7"
            val fg = if (isDraft) "#B91C1C" else "#15803D"
            val border = if (isDraft) "#FCA5A5" else "#86EFAC"
            val cleanBanner = doc.bannerText.replace("\n", " / ")
            """
            <fo:block background-color="$bg" color="$fg" border="0.6pt solid $border" padding="1.6mm 2.4mm"
              margin-bottom="2.5mm" font-size="8pt" font-weight="bold" wrap-option="wrap" line-height="1.25">
              ${escapeXml(softWrapHints(cleanBanner))}
            </fo:block>
            """.trimIndent()
        }

        fun watermarkSvg(leftMm: Int, topMm: Int, widthMm: Int, heightMm: Int): String {
            if (doc.mode != ExportMode.DRAFT) return ""
            val rawWm = doc.draftWatermarkText.ifBlank { "DRAFT" }
            val parts = rawWm.split(" / ").map { it.trim() }.filter { it.isNotEmpty() }
            val textXml = if (parts.size >= 2) {
                val p1 = escapeXml(parts[0])
                val p2 = escapeXml(parts.drop(1).joinToString(" / "))
                """
                <text x="0" y="-12" text-anchor="middle" font-family="$ff" font-size="40" font-weight="bold" fill="#C62828" fill-opacity="0.14">$p1</text>
                <text x="0" y="38" text-anchor="middle" font-family="$ff" font-size="38" font-weight="bold" fill="#C62828" fill-opacity="0.14">$p2</text>
                """.trimIndent()
            } else {
                val wm = escapeXml(rawWm)
                val fs = if (rawWm.length > 20) 44 else 72
                """<text x="0" y="18" text-anchor="middle" font-family="$ff" font-size="$fs" font-weight="bold" fill="#C62828" fill-opacity="0.14">$wm</text>"""
            }
            return """
            <fo:block-container position="fixed" top="${topMm}mm" left="${leftMm}mm" width="${widthMm}mm" height="${heightMm}mm">
              <fo:block text-align="center">
                <fo:instream-foreign-object content-width="${widthMm - 2}mm" content-height="${heightMm - 2}mm">
                  <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 700 300">
                    <g transform="translate(350 150) rotate(-28)">
                      $textXml
                    </g>
                  </svg>
                </fo:instream-foreign-object>
              </fo:block>
            </fo:block-container>
            """.trimIndent()
        }

        val portraitBody = when (doc.scope) {
            ExportScope.FullBundle -> statusBannerBlock + renderChecksSection(doc, ff) + renderUnionSection(doc, ff) + renderBankAccountsSection(doc, ff)
            ExportScope.UnionSheet -> statusBannerBlock + renderUnionSection(doc, ff)
            else -> ""
        }

        val landscapePrefix = if (portraitBody.isBlank()) statusBannerBlock else ""
        val landscapeBody = when (doc.scope) {
            ExportScope.FullBundle -> buildString {
                append(renderComparativeSection(doc, doc.rcStatement, ff))
                append(renderComparativeSection(doc, doc.tradingStatement, ff, breakBefore = true))
                append(renderComparativeSection(doc, doc.plStatement, ff, breakBefore = true))
                append(renderComparativeSection(doc, doc.balanceSheet, ff, breakBefore = true))
                doc.schedules.forEach { sch ->
                    append(renderScheduleSection(doc, sch, ff, breakBefore = true))
                }
            }
            ExportScope.ReceiptsAndCharges -> landscapePrefix + renderComparativeSection(doc, doc.rcStatement, ff)
            ExportScope.TradingAccount -> landscapePrefix + renderComparativeSection(doc, doc.tradingStatement, ff)
            ExportScope.ProfitAndLoss -> landscapePrefix + renderComparativeSection(doc, doc.plStatement, ff)
            ExportScope.BalanceSheet -> landscapePrefix + renderComparativeSection(doc, doc.balanceSheet, ff)
            ExportScope.UnionSheet -> ""
            is ExportScope.Schedule -> {
                val target = doc.schedules.firstOrNull { it.scheduleId == doc.scope.scheduleId }
                if (target != null) landscapePrefix + renderScheduleSection(doc, target, ff) else ""
            }
        }

        val hasPortrait = portraitBody.isNotBlank()
        val hasLandscape = landscapeBody.isNotBlank()

        fun pageSequence(
            masterName: String,
            bodyXml: String,
            isLastSequence: Boolean,
            watermarkXml: String,
        ): String = """
          <fo:page-sequence master-reference="$masterName">
            <fo:static-content flow-name="xsl-region-before" font-family="$ff">
              $watermarkXml
              <fo:block-container max-height="24mm" overflow="hidden">
                <fo:block background-color="#0D3B66" color="#FFFFFF" padding="2mm 3mm" wrap-option="wrap">
                  <fo:block font-size="8.6pt" font-weight="bold" line-height="1.18">$bannerLine</fo:block>
                  <fo:block font-size="7.2pt" color="#DCE8F5" space-before="0.6mm" line-height="1.18">$bannerSub</fo:block>
                </fo:block>
              </fo:block-container>
            </fo:static-content>

            <fo:static-content flow-name="xsl-region-after" font-family="$ff">
              <fo:block border-top="0.5pt solid #B0BEC5" padding-top="1.2mm" font-size="7.5pt" color="#455A64" text-align="right">
                Page <fo:page-number/> of <fo:page-number-citation ref-id="last-page"/>
              </fo:block>
            </fo:static-content>

            <fo:flow flow-name="xsl-region-body" wrap-option="wrap">
              $bodyXml
              ${if (isLastSequence) """<fo:block id="last-page"/>""" else ""}
            </fo:flow>
          </fo:page-sequence>
        """.trimIndent()

        val sequences = buildString {
            if (hasPortrait) {
                append(
                    pageSequence(
                        masterName = "a4-portrait",
                        bodyXml = portraitBody,
                        isLastSequence = !hasLandscape,
                        watermarkXml = watermarkSvg(20, 102, 170, 78),
                    ),
                )
            }
            if (hasLandscape) {
                append(
                    pageSequence(
                        masterName = "a4-landscape",
                        bodyXml = landscapeBody,
                        isLastSequence = true,
                        watermarkXml = watermarkSvg(40, 66, 217, 74),
                    ),
                )
            }
        }

        // Strict non-overlapping region extents: header sits inside top 25mm (clipped at 24mm),
        // body starts at 28mm leaving >=3mm clearance; footer sits in bottom 9mm.
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <fo:root xmlns:fo="http://www.w3.org/1999/XSL/Format" font-family="$ff" font-size="8pt">
              <fo:layout-master-set>
                <fo:simple-page-master master-name="a4-portrait" page-width="210mm" page-height="297mm"
                  margin-top="10mm" margin-bottom="10mm" margin-left="11mm" margin-right="11mm">
                  <fo:region-body margin-top="28mm" margin-bottom="12mm"/>
                  <fo:region-before extent="25mm"/>
                  <fo:region-after extent="9mm"/>
                </fo:simple-page-master>
                <fo:simple-page-master master-name="a4-landscape" page-width="297mm" page-height="210mm"
                  margin-top="10mm" margin-bottom="10mm" margin-left="11mm" margin-right="11mm">
                  <fo:region-body margin-top="28mm" margin-bottom="12mm"/>
                  <fo:region-before extent="25mm"/>
                  <fo:region-after extent="9mm"/>
                </fo:simple-page-master>
              </fo:layout-master-set>
              $sequences
            </fo:root>
        """.trimIndent().trim()
    }

    private fun sectionTitle(title: String, ff: String, breakBefore: Boolean = false): String {
        val clean = title.replace("\n", " / ")
        val breakAttr = if (breakBefore) """ break-before="page"""" else ""
        return """
        <fo:block font-family="$ff" font-size="10pt" font-weight="bold" color="#0D3B66"$breakAttr
          space-before="2.5mm" space-after="2mm" keep-with-next="always" wrap-option="wrap"
          border-bottom="1pt solid #0D3B66" padding-bottom="1mm">${escapeXml(clean)}</fo:block>
        """.trimIndent()
    }

    private fun renderChecksSection(doc: AuditReportDocument, ff: String): String {
        val rows = doc.checkRows.joinToString("\n") { r ->
            val color = when (r.status.name) {
                "PASS" -> "#1B5E20"
                "FAIL" -> "#B71C1C"
                else -> "#E65100"
            }
            """
            <fo:table-row keep-together.within-page="always">
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block wrap-option="wrap" line-height="1.2">${escapeXml(softWrapHints(r.checkId))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block wrap-option="wrap" line-height="1.2">${escapeXml(softWrapHints(r.title))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block font-weight="bold" color="$color">${escapeXml(r.status.name)}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.difference))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block wrap-option="wrap" line-height="1.2">${escapeXml(softWrapHints(r.message))}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent()
        }
        return sectionTitle("Audit Validation Checks / தணிக்கை சரிபார்ப்பு", ff) + """
            <fo:table table-layout="fixed" width="188mm" border-collapse="collapse" space-after="4mm" font-size="8pt">
              <fo:table-column column-width="27mm"/>
              <fo:table-column column-width="44mm"/>
              <fo:table-column column-width="18mm"/>
              <fo:table-column column-width="33mm"/>
              <fo:table-column column-width="66mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.5mm"><fo:block>ID</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm"><fo:block>Check</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm"><fo:block>Status</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Diff</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm"><fo:block>Details</fo:block></fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$rows</fo:table-body>
            </fo:table>
        """.trimIndent()
    }

    private fun renderUnionSection(doc: AuditReportDocument, ff: String): String {
        val u = doc.unionSummary
        val summaryRows = listOf(
            "Last-Year O/B" to u.lastYearOb,
            "Less: Last-Year Deductions" to u.lastYearDeductions,
            "Add: Last-Year Additions" to u.lastYearAdditions,
            "Net Last-Year Receivable (A)" to u.netLastYearReceivableA,
            "Current-Year Union Milk Sales" to u.currentYearUnionSales,
            "Less: Current-Year Deductions" to u.currentYearDeductions,
            "Add: Current-Year Additions" to u.currentYearAdditions,
            "Net Current-Year Receivable (B)" to u.netCurrentYearReceivableB,
            "Pending Union Due (Gross C)" to u.pendingDueGross,
            "Less: Pending Deductions" to u.pendingDeductions,
            "Add: Pending Additions" to u.pendingAdditions,
            "Net Pending Due (C)" to u.netPendingDueC,
            "Calculated Union Receipt (A + B - C)" to u.calculatedUnionReceipt,
            "Bank-Entered Union Receipt" to u.bankEnteredUnionReceipt,
            "Receipt Difference" to u.receiptDifference,
        ).let { base ->
            if (!doc.unionPaymentDifferencePosted.isZero) {
                base + ("Trade Expense: Union payment difference" to doc.unionPaymentDifferencePosted)
            } else base
        }.joinToString("\n") { (label, amt) ->
            """
            <fo:table-row keep-together.within-page="always">
              <fo:table-cell padding="1.3mm" border="0.3pt solid #CFD8DC"><fo:block wrap-option="wrap" line-height="1.2">${escapeXml(label)}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block font-weight="bold">${escapeXml(doc.fmt(amt))}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent()
        }
        val linesTable = if (u.rows.isEmpty()) "" else {
            val lineRows = u.rows.joinToString("\n") { r ->
                val sec = when (r.section) {
                    UnionSection.LAST_YEAR -> "Last Year"
                    UnionSection.CURRENT_YEAR -> "Current Year"
                    UnionSection.PENDING -> "Pending"
                }
                """
                <fo:table-row keep-together.within-page="always">
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block>$sec</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block wrap-option="wrap" line-height="1.2">${escapeXml(softWrapHints("${r.headLabel} (${r.directionLabel})"))}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.amount))}</fo:block></fo:table-cell>
                </fo:table-row>
                """.trimIndent()
            }
            """
            <fo:table table-layout="fixed" width="188mm" border-collapse="collapse" space-after="3mm" font-size="8pt">
              <fo:table-column column-width="34mm"/>
              <fo:table-column column-width="112mm"/>
              <fo:table-column column-width="42mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.5mm"><fo:block>Section</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm"><fo:block>Deduction / Addition Head</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Amount</fo:block></fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$lineRows</fo:table-body>
            </fo:table>
            """.trimIndent()
        }
        return sectionTitle(u.title, ff) + """
            <fo:table table-layout="fixed" width="188mm" border-collapse="collapse" space-after="4mm" font-size="8pt">
              <fo:table-column column-width="136mm"/>
              <fo:table-column column-width="52mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.5mm"><fo:block>Union Summary / ஒன்றிய சுருக்கம்</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Amount</fo:block></fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$summaryRows</fo:table-body>
            </fo:table>
        """.trimIndent() + linesTable
    }

    private fun renderBankAccountsSection(doc: AuditReportDocument, ff: String): String {
        if (doc.bankAccounts.isEmpty()) return ""
        val totalOb = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.openingBalance }
        val totalCr = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.creditsTotal }
        val totalDr = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.debitsTotal }
        val totalCb = doc.bankAccounts.fold(Money.ZERO) { a, b -> a + b.closingBalance }
        val rowsXml = doc.bankAccounts.joinToString("\n") { b ->
            """
            <fo:table-row keep-together.within-page="always">
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC">${foBlocks(b.bankLabel)}</fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(b.openingBalance))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(b.creditsTotal))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(b.debitsTotal))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block font-weight="bold">${escapeXml(doc.fmt(b.closingBalance))}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent()
        }
        val totalXml = """
            <fo:table-row background-color="#E3F2FD" font-weight="bold" keep-together.within-page="always">
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66"><fo:block>Total</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(totalOb))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(totalCr))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(totalDr))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(totalCb))}</fo:block></fo:table-cell>
            </fo:table-row>
        """.trimIndent()
        val title = AuditReportDocumentBuilder.label("Bank Accounts Statement", "வங்கி கணக்குகள் விவரம்", doc.language, singleLine = true)
        return sectionTitle(title, ff) + """
            <fo:table table-layout="fixed" width="188mm" border-collapse="collapse" space-after="4mm" font-size="8pt">
              <fo:table-column column-width="64mm"/>
              <fo:table-column column-width="31mm"/>
              <fo:table-column column-width="31mm"/>
              <fo:table-column column-width="31mm"/>
              <fo:table-column column-width="31mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.4mm"><fo:block>Bank Account / வங்கி கணக்கு</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.4mm" text-align="right"><fo:block>Opening</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.4mm" text-align="right"><fo:block>Credits (+)</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.4mm" text-align="right"><fo:block>Debits (-)</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.4mm" text-align="right"><fo:block>Closing</fo:block></fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$rowsXml$totalXml</fo:table-body>
            </fo:table>
        """.trimIndent()
    }

    private fun renderComparativeSection(
        doc: AuditReportDocument,
        stmt: ReportComparativeStatement,
        ff: String,
        breakBefore: Boolean = false,
    ): String {
        val maxRows = maxOf(stmt.leftRows.size, stmt.rightRows.size)
        val rowsXml = buildString {
            for (i in 0 until maxRows) {
                val l = stmt.leftRows.getOrNull(i)
                val r = stmt.rightRows.getOrNull(i)
                append("""
                <fo:table-row keep-together.within-page="always">
                  <fo:table-cell padding="1.2mm 1.5mm" border="0.3pt solid #CFD8DC">${l?.let { foBlocks(it.label) } ?: "<fo:block/>"}</fo:table-cell>
                  <fo:table-cell padding="1.2mm 1.5mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${l?.let { escapeXml(doc.fmt(it.priorAmount)) }.orEmpty()}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm 1.5mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${l?.let { escapeXml(doc.fmt(it.currentAmount)) }.orEmpty()}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm 1.5mm" border="0.3pt solid #CFD8DC">${r?.let { foBlocks(it.label) } ?: "<fo:block/>"}</fo:table-cell>
                  <fo:table-cell padding="1.2mm 1.5mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${r?.let { escapeXml(doc.fmt(it.priorAmount)) }.orEmpty()}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm 1.5mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${r?.let { escapeXml(doc.fmt(it.currentAmount)) }.orEmpty()}</fo:block></fo:table-cell>
                </fo:table-row>
                """.trimIndent())
            }
            append("""
            <fo:table-row background-color="#E3F2FD" font-weight="bold" keep-together.within-page="always">
              <fo:table-cell padding="1.4mm 1.5mm" border="0.4pt solid #0D3B66"><fo:block wrap-option="wrap" line-height="1.2">Total (${escapeXml(softWrapHints(stmt.leftTitle))})</fo:block></fo:table-cell>
              <fo:table-cell padding="1.4mm 1.5mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(stmt.leftPriorTotal))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.4mm 1.5mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(stmt.leftTotal))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.4mm 1.5mm" border="0.4pt solid #0D3B66"><fo:block wrap-option="wrap" line-height="1.2">Total (${escapeXml(softWrapHints(stmt.rightTitle))})</fo:block></fo:table-cell>
              <fo:table-cell padding="1.4mm 1.5mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(stmt.rightPriorTotal))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.4mm 1.5mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(stmt.rightTotal))}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent())
        }
        val highlight = if (stmt.highlightLabel != null && stmt.highlightAmount != null) {
            """
            <fo:block background-color="#E8F5E9" border="0.5pt solid #2E7D32" padding="1.5mm 2mm" margin-bottom="2mm" font-weight="bold" font-size="8.5pt" color="#1B5E20" wrap-option="wrap">
              ${escapeXml(softWrapHints(stmt.highlightLabel))}: ${escapeXml(doc.fmt(stmt.highlightAmount))}
            </fo:block>
            """.trimIndent()
        } else ""
        return sectionTitle(stmt.title, ff, breakBefore = breakBefore) + highlight + """
            <fo:table table-layout="fixed" width="275mm" border-collapse="collapse" space-after="3mm" font-size="8pt">
              <fo:table-column column-width="73mm"/>
              <fo:table-column column-width="32mm"/>
              <fo:table-column column-width="32.5mm"/>
              <fo:table-column column-width="73mm"/>
              <fo:table-column column-width="32mm"/>
              <fo:table-column column-width="32.5mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.5mm"><fo:block wrap-option="wrap">${escapeXml(softWrapHints(stmt.leftTitle))}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Prior Year</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Current Year</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm"><fo:block wrap-option="wrap">${escapeXml(softWrapHints(stmt.rightTitle))}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Prior Year</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Current Year</fo:block></fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$rowsXml</fo:table-body>
            </fo:table>
        """.trimIndent()
    }

    private fun renderScheduleSection(
        doc: AuditReportDocument,
        sch: ReportScheduleSection,
        ff: String,
        breakBefore: Boolean = false,
    ): String {
        val rowsXml = sch.rows.joinToString("\n") { r ->
            val closeDisplay = if (sch.scheduleId == ScheduleId.SCH_6_NET_PROFIT_SHARE &&
                r.sch6HeadType == Sch6HeadType.RETAINED
            ) {
                "${doc.fmt(r.colB)} (→ Sch 7)"
            } else {
                doc.fmt(r.closingOrTotal)
            }
            """
            <fo:table-row keep-together.within-page="always">
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="center"><fo:block>${r.slNo}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC">${foBlocks(r.lfNumber)}</fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC">${foBlocks(r.headLabel)}</fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.colA))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.colB))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.colAPlusB))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.colC))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right">${foBlocks(closeDisplay, extraAttrs = """font-weight="bold"""")}</fo:table-cell>
            </fo:table-row>
            """.trimIndent()
        }
        val sch6Extras = if (sch.scheduleId == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
            """
            <fo:table-row keep-together.within-page="always">
              <fo:table-cell padding="1.1mm 1.2mm" border="0.3pt solid #CFD8DC" number-columns-spanned="7"><fo:block wrap-option="wrap">Retained Heads Transferred (-> Schedule 7)</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm 1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.sch6RetainedTransferred))}</fo:block></fo:table-cell>
            </fo:table-row>
            <fo:table-row background-color="#E3F2FD" font-weight="bold" keep-together.within-page="always">
              <fo:table-cell padding="1.1mm 1.2mm" border="0.4pt solid #0D3B66" number-columns-spanned="7"><fo:block wrap-option="wrap">Reconciled Net (A + B - C)</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm 1.2mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.sch6ReconciledNet))}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent()
        } else ""
        val totalRow = """
            <fo:table-row background-color="#E3F2FD" font-weight="bold" keep-together.within-page="always">
              <fo:table-cell padding="1.2mm" border="0.4pt solid #0D3B66" number-columns-spanned="3"><fo:block>Total</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalA))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalB))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalAPlusB))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalC))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalClosingOrTotal))}</fo:block></fo:table-cell>
            </fo:table-row>
        """.trimIndent() + sch6Extras
        return sectionTitle(sch.title, ff, breakBefore = breakBefore) + """
            <fo:table table-layout="fixed" width="275mm" border-collapse="collapse" space-after="3mm" font-size="7.6pt">
              <fo:table-column column-width="10mm"/>
              <fo:table-column column-width="16mm"/>
              <fo:table-column column-width="84mm"/>
              <fo:table-column column-width="33mm"/>
              <fo:table-column column-width="33mm"/>
              <fo:table-column column-width="33mm"/>
              <fo:table-column column-width="33mm"/>
              <fo:table-column column-width="33mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.2mm" text-align="center"><fo:block>#</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm"><fo:block>LF</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm"><fo:block>Particulars / விவரம்</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right">${foBlocks(sch.colATitle)}</fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right">${foBlocks(sch.colBTitle)}</fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right">${foBlocks(sch.colAPlusBTitle)}</fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right">${foBlocks(sch.colCTitle)}</fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right">${foBlocks(sch.closingTitle)}</fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$rowsXml$totalRow</fo:table-body>
            </fo:table>
        """.trimIndent()
    }
}
