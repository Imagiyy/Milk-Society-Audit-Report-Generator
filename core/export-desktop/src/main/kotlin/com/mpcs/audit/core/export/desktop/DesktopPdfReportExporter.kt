package com.mpcs.audit.core.export.desktop

import com.mpcs.audit.core.export.*
import com.mpcs.audit.core.model.bilingual.AppLanguage
import org.apache.fop.apps.FopFactory
import org.apache.fop.apps.MimeConstants
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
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
        raw.forEach { ch ->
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

    fun exportPdf(doc: AuditReportDocument, outputPdf: File): File {
        outputPdf.parentFile?.mkdirs()
        val fopFactory = fopContext.fopFactory
        val foXml = buildXslFoDocument(doc)
        val userAgent = fopFactory.newFOUserAgent().apply {
            producer = "MPCS Audit Desktop (Apache FOP 2.10)"
            title = "${doc.societyCode} - ${doc.societyName} (${doc.yearLabel})"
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
        val bannerLine = escapeXml("${doc.societyCode} – ${doc.societyName} (${doc.yearLabel})")
        val bannerSub = escapeXml("${doc.periodLabel} · ${doc.bannerText} · ${doc.yearStatusLabel}")

        val watermarkBlock = if (doc.mode == ExportMode.DRAFT) {
            val wm = escapeXml(doc.draftWatermarkText.ifBlank { "DRAFT" })
            """
            <fo:block-container position="fixed" top="105mm" left="12mm" width="186mm" height="82mm">
              <fo:block text-align="center">
                <fo:instream-foreign-object content-width="184mm" content-height="80mm">
                  <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 700 300">
                    <g transform="translate(350 150) rotate(-32)">
                      <text x="0" y="20" text-anchor="middle" font-family="sans-serif" font-size="96" font-weight="bold" fill="#C62828" fill-opacity="0.14">$wm</text>
                    </g>
                  </svg>
                </fo:instream-foreign-object>
              </fo:block>
            </fo:block-container>
            """.trimIndent()
        } else ""

        val sections = buildString {
            when (doc.scope) {
                ExportScope.FullBundle -> {
                    append(renderChecksSection(doc, ff))
                    append(renderUnionSection(doc, ff))
                    append(renderComparativeSection(doc, doc.rcStatement, ff))
                    append(renderComparativeSection(doc, doc.tradingStatement, ff))
                    append(renderComparativeSection(doc, doc.plStatement, ff))
                    append(renderComparativeSection(doc, doc.balanceSheet, ff))
                    doc.schedules.forEach { sch -> append(renderScheduleSection(doc, sch, ff)) }
                }
                ExportScope.ReceiptsAndCharges -> append(renderComparativeSection(doc, doc.rcStatement, ff))
                ExportScope.TradingAccount -> append(renderComparativeSection(doc, doc.tradingStatement, ff))
                ExportScope.ProfitAndLoss -> append(renderComparativeSection(doc, doc.plStatement, ff))
                ExportScope.BalanceSheet -> append(renderComparativeSection(doc, doc.balanceSheet, ff))
                ExportScope.UnionSheet -> append(renderUnionSection(doc, ff))
                is ExportScope.Schedule -> {
                    val target = doc.schedules.firstOrNull { it.scheduleId == doc.scope.scheduleId }
                    if (target != null) append(renderScheduleSection(doc, target, ff))
                }
            }
        }

        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <fo:root xmlns:fo="http://www.w3.org/1999/XSL/Format" font-family="$ff" font-size="8.5pt">
              <fo:layout-master-set>
                <fo:simple-page-master master-name="a4" page-width="210mm" page-height="297mm"
                  margin-top="22mm" margin-bottom="16mm" margin-left="12mm" margin-right="12mm">
                  <fo:region-body margin-top="2mm" margin-bottom="4mm"/>
                  <fo:region-before extent="18mm"/>
                  <fo:region-after extent="10mm"/>
                </fo:simple-page-master>
              </fo:layout-master-set>

              <fo:page-sequence master-reference="a4">
                <fo:static-content flow-name="xsl-region-before">
                  $watermarkBlock
                  <fo:block background-color="#0D3B66" color="#FFFFFF" padding="2.5mm 3mm">
                    <fo:block font-size="10pt" font-weight="bold">$bannerLine</fo:block>
                    <fo:block font-size="7.5pt" color="#DCE8F5" space-before="0.8mm">$bannerSub</fo:block>
                  </fo:block>
                </fo:static-content>

                <fo:static-content flow-name="xsl-region-after">
                  <fo:block border-top="0.5pt solid #B0BEC5" padding-top="1.5mm" font-size="7.5pt" color="#455A64" text-align="right">
                    Page <fo:page-number/> of <fo:page-number-citation ref-id="last-page"/>
                  </fo:block>
                </fo:static-content>

                <fo:flow flow-name="xsl-region-body">
                  $sections
                  <fo:block id="last-page"/>
                </fo:flow>
              </fo:page-sequence>
            </fo:root>
        """.trimIndent().trim()
    }

    private fun sectionTitle(title: String, ff: String): String = """
        <fo:block font-family="$ff" font-size="10.5pt" font-weight="bold" color="#0D3B66"
          space-before="4mm" space-after="2mm" keep-with-next="always"
          border-bottom="1pt solid #0D3B66" padding-bottom="1mm">${escapeXml(title)}</fo:block>
    """.trimIndent()

    private fun renderChecksSection(doc: AuditReportDocument, ff: String): String {
        val rows = doc.checkRows.joinToString("\n") { r ->
            val color = when (r.status.name) {
                "PASS" -> "#1B5E20"
                "FAIL" -> "#B71C1C"
                else -> "#E65100"
            }
            """
            <fo:table-row keep-together="always">
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block>${escapeXml(r.checkId)}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block>${escapeXml(r.title)}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block font-weight="bold" color="$color">${escapeXml(r.status.name)}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.difference))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block>${escapeXml(r.message)}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent()
        }
        return sectionTitle("Audit Validation Checks / தணிக்கை சரிபார்ப்பு", ff) + """
            <fo:table table-layout="fixed" width="100%" border-collapse="collapse" space-after="3mm">
              <fo:table-column column-width="18mm"/>
              <fo:table-column column-width="46mm"/>
              <fo:table-column column-width="18mm"/>
              <fo:table-column column-width="26mm"/>
              <fo:table-column column-width="78mm"/>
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
            "Last Year Net Receivable (A)" to u.netLastYearReceivableA,
            "Current Year Union Sales" to u.currentYearUnionSales,
            "Current Year Net Receivable (B)" to u.netCurrentYearReceivableB,
            "Pending Due Net (C)" to u.netPendingDueC,
            "Calculated Union Receipt (A+B-C)" to u.calculatedUnionReceipt,
            "Bank Entered Union Receipt" to u.bankEnteredUnionReceipt,
            "Receipt Difference" to u.receiptDifference,
        ).joinToString("\n") { (label, amt) ->
            """
            <fo:table-row keep-together="always">
              <fo:table-cell padding="1.3mm" border="0.3pt solid #CFD8DC"><fo:block>${escapeXml(label)}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block font-weight="bold">${escapeXml(doc.fmt(amt))}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent()
        }
        return sectionTitle(u.title, ff) + """
            <fo:table table-layout="fixed" width="100%" border-collapse="collapse" space-after="3mm">
              <fo:table-column column-width="136mm"/>
              <fo:table-column column-width="50mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.5mm"><fo:block>Union Summary / ஒன்றிய சுருக்கம்</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Amount (₹)</fo:block></fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$summaryRows</fo:table-body>
            </fo:table>
        """.trimIndent()
    }

    private fun renderComparativeSection(doc: AuditReportDocument, stmt: ReportComparativeStatement, ff: String): String {
        val maxRows = maxOf(stmt.leftRows.size, stmt.rightRows.size)
        val rowsXml = buildString {
            for (i in 0 until maxRows) {
                val l = stmt.leftRows.getOrNull(i)
                val r = stmt.rightRows.getOrNull(i)
                append("""
                <fo:table-row keep-together="always">
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block>${escapeXml(l?.label.orEmpty())}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${l?.let { escapeXml(doc.fmt(it.priorAmount)) }.orEmpty()}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${l?.let { escapeXml(doc.fmt(it.currentAmount)) }.orEmpty()}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC"><fo:block>${escapeXml(r?.label.orEmpty())}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${r?.let { escapeXml(doc.fmt(it.priorAmount)) }.orEmpty()}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${r?.let { escapeXml(doc.fmt(it.currentAmount)) }.orEmpty()}</fo:block></fo:table-cell>
                </fo:table-row>
                """.trimIndent())
            }
            append("""
            <fo:table-row background-color="#E3F2FD" font-weight="bold">
              <fo:table-cell padding="1.5mm" border="0.4pt solid #0D3B66"><fo:block>Total (${escapeXml(stmt.leftTitle)})</fo:block></fo:table-cell>
              <fo:table-cell padding="1.5mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(stmt.leftPriorTotal))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.5mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(stmt.leftTotal))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.5mm" border="0.4pt solid #0D3B66"><fo:block>Total (${escapeXml(stmt.rightTitle)})</fo:block></fo:table-cell>
              <fo:table-cell padding="1.5mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(stmt.rightPriorTotal))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.5mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(stmt.rightTotal))}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent())
        }
        return sectionTitle(stmt.title, ff) + """
            <fo:table table-layout="fixed" width="100%" border-collapse="collapse" space-after="3mm">
              <fo:table-column column-width="45mm"/>
              <fo:table-column column-width="24mm"/>
              <fo:table-column column-width="24mm"/>
              <fo:table-column column-width="45mm"/>
              <fo:table-column column-width="24mm"/>
              <fo:table-column column-width="24mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.5mm"><fo:block>${escapeXml(stmt.leftTitle)}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Prior</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Current</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm"><fo:block>${escapeXml(stmt.rightTitle)}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Prior</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.5mm" text-align="right"><fo:block>Current</fo:block></fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$rowsXml</fo:table-body>
            </fo:table>
        """.trimIndent()
    }

    private fun renderScheduleSection(doc: AuditReportDocument, sch: ReportScheduleSection, ff: String): String {
        val rowsXml = sch.rows.joinToString("\n") { r ->
            """
            <fo:table-row keep-together="always">
              <fo:table-cell padding="1.1mm" border="0.3pt solid #CFD8DC" text-align="center"><fo:block>${r.slNo}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm" border="0.3pt solid #CFD8DC"><fo:block>${escapeXml(r.lfNumber)}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm" border="0.3pt solid #CFD8DC"><fo:block>${escapeXml(r.headLabel)}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.colA))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.colB))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.colAPlusB))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block>${escapeXml(doc.fmt(r.colC))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.1mm" border="0.3pt solid #CFD8DC" text-align="right"><fo:block font-weight="bold">${escapeXml(doc.fmt(r.closingOrTotal))}</fo:block></fo:table-cell>
            </fo:table-row>
            """.trimIndent()
        }
        val totalRow = """
            <fo:table-row background-color="#E3F2FD" font-weight="bold">
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" number-columns-spanned="3"><fo:block>Total</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalA))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalB))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalAPlusB))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalC))}</fo:block></fo:table-cell>
              <fo:table-cell padding="1.3mm" border="0.4pt solid #0D3B66" text-align="right"><fo:block>${escapeXml(doc.fmt(sch.totalClosingOrTotal))}</fo:block></fo:table-cell>
            </fo:table-row>
        """.trimIndent()
        return sectionTitle(sch.title, ff) + """
            <fo:table table-layout="fixed" width="100%" border-collapse="collapse" space-after="3mm">
              <fo:table-column column-width="9mm"/>
              <fo:table-column column-width="11mm"/>
              <fo:table-column column-width="56mm"/>
              <fo:table-column column-width="22mm"/>
              <fo:table-column column-width="22mm"/>
              <fo:table-column column-width="22mm"/>
              <fo:table-column column-width="22mm"/>
              <fo:table-column column-width="22mm"/>
              <fo:table-header>
                <fo:table-row background-color="#0D3B66" color="#FFFFFF" font-weight="bold">
                  <fo:table-cell padding="1.2mm"><fo:block>#</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm"><fo:block>LF</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm"><fo:block>Head</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right"><fo:block>${escapeXml(sch.colATitle)}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right"><fo:block>${escapeXml(sch.colBTitle)}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right"><fo:block>${escapeXml(sch.colAPlusBTitle)}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right"><fo:block>${escapeXml(sch.colCTitle)}</fo:block></fo:table-cell>
                  <fo:table-cell padding="1.2mm" text-align="right"><fo:block>${escapeXml(sch.closingTitle)}</fo:block></fo:table-cell>
                </fo:table-row>
              </fo:table-header>
              <fo:table-body>$rowsXml$totalRow</fo:table-body>
            </fo:table>
        """.trimIndent()
    }
}
