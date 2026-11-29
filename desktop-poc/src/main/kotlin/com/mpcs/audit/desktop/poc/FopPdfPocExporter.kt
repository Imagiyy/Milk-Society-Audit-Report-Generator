package com.mpcs.audit.desktop.poc

import com.mpcs.audit.core.export.AuditReportDocument
import org.apache.fop.apps.FopFactory
import org.apache.fop.apps.MimeConstants
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.sax.SAXResult

/**
 * Candidate 1 (Stage A): Apache FOP 2.10 XSL-FO -> Vector PDF exporter with embedded subset
 * Noto Sans Tamil & Noto Sans fonts (`<complex-scripts disabled="false"/>`), dark-blue repeating
 * table headers across 2+ pages, `Page X of Y`, and diagonal `DRAFT` SVG watermark.
 */
object FopPdfPocExporter {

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

    fun export(
        doc: AuditReportDocument,
        rows: List<StageAPocSampleFixture.BilingualSampleRow>,
        outputPdf: File,
    ): File {
        outputPdf.parentFile?.mkdirs()
        val fontDir = Files.createTempDirectory("mpcs_fop_fonts").toFile()
        try {
            fun stageFont(name: String): String {
                val dest = File(fontDir, name)
                dest.writeBytes(StageAPocSampleFixture.loadFontBytes(name))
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

            val foXml = buildXslFoDocument(doc, rows)
            val fopFactory = FopFactory.newInstance(
                fontDir.toURI(),
                ByteArrayInputStream(fopConfXml.toByteArray(Charsets.UTF_8)),
            )
            val userAgent = fopFactory.newFOUserAgent().apply {
                producer = "MPCS Audit Desktop PoC (Apache FOP 2.10)"
                title = "${doc.societyCode} - ${doc.societyName}"
            }

            val foDocument = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
            }.newDocumentBuilder().parse(ByteArrayInputStream(foXml.toByteArray(Charsets.UTF_8)))

            val pdfBytes = ByteArrayOutputStream().use { out ->
                val fop = fopFactory.newFop(MimeConstants.MIME_PDF, userAgent, out)
                val transformer = TransformerFactory.newInstance().newTransformer()
                val src = DOMSource(foDocument)
                val res = SAXResult(fop.defaultHandler)
                transformer.transform(src, res)
                out.toByteArray()
            }
            outputPdf.writeBytes(pdfBytes)
            return outputPdf
        } finally {
            fontDir.deleteRecursively()
        }
    }

    private fun buildXslFoDocument(
        doc: AuditReportDocument,
        rows: List<StageAPocSampleFixture.BilingualSampleRow>,
    ): String {
        val bannerLine = escapeXml("${doc.societyCode} – ${doc.societyName} (${doc.yearLabel})")
        val bannerSub = escapeXml("${doc.periodLabel} · ${doc.bannerText} · Apache FOP 2.10 Vector PDF PoC")
        val watermarkBlock = if (doc.mode.name == "DRAFT") {
            """
            <fo:block-container position="fixed" top="105mm" left="12mm" width="186mm" height="82mm">
              <fo:block text-align="center">
                <fo:instream-foreign-object content-width="184mm" content-height="80mm">
                  <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 700 300">
                    <text x="350" y="155" text-anchor="middle" transform="rotate(-24 350 150)"
                          fill="#DC2626" fill-opacity="0.18" font-family="MpcsTamil, MpcsLatin" font-weight="bold" font-size="17">${escapeXml(doc.draftWatermarkText)}</text>
                  </svg>
                </fo:instream-foreign-object>
              </fo:block>
            </fo:block-container>
            """.trimIndent()
        } else {
            ""
        }

        val rowsXml = buildString {
            rows.forEachIndexed { idx, row ->
                val bg = when {
                    row.isTotal -> "#E2E8F0"
                    idx % 2 == 1 -> "#F4F6FA"
                    else -> "#FFFFFF"
                }
                val weight = if (row.isTotal) "bold" else "normal"
                val labelCell = if (row.labelTa.isNotBlank() && row.labelTa != row.labelEn) {
                    """
                    <fo:block font-weight="$weight">${escapeXml(row.labelTa)}</fo:block>
                    <fo:block font-size="8.5pt" color="#334155" font-weight="$weight">${escapeXml(row.labelEn)}</fo:block>
                    """.trimIndent()
                } else {
                    """<fo:block font-weight="$weight">${escapeXml(row.labelEn)}</fo:block>"""
                }
                appendLine(
                    """
                    <fo:table-row background-color="$bg" keep-together.within-page="always">
                      <fo:table-cell padding="4pt 6pt" border="0.5pt solid #CBD5E1">
                        <fo:block font-size="8pt" color="#475569">${escapeXml(row.code)}</fo:block>
                      </fo:table-cell>
                      <fo:table-cell padding="4pt 6pt" border="0.5pt solid #CBD5E1">
                        $labelCell
                      </fo:table-cell>
                      <fo:table-cell padding="4pt 6pt" border="0.5pt solid #CBD5E1" text-align="right">
                        <fo:block font-weight="$weight">${escapeXml(row.priorText)}</fo:block>
                      </fo:table-cell>
                      <fo:table-cell padding="4pt 6pt" border="0.5pt solid #CBD5E1" text-align="right">
                        <fo:block font-weight="bold">${escapeXml(row.currentText)}</fo:block>
                      </fo:table-cell>
                    </fo:table-row>
                    """.trimIndent(),
                )
            }
        }

        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <fo:root xmlns:fo="http://www.w3.org/1999/XSL/Format"
                     font-family="MpcsTamil, MpcsLatin"
                     font-selection-strategy="character-by-character"
                     font-size="9.5pt"
                     line-height="1.38">
              <fo:layout-master-set>
                <fo:simple-page-master master-name="a4-portrait" page-width="210mm" page-height="297mm"
                                       margin-top="12mm" margin-bottom="14mm" margin-left="12mm" margin-right="12mm">
                  <fo:region-body margin-top="34mm" margin-bottom="11mm"/>
                  <fo:region-before extent="32mm"/>
                  <fo:region-after extent="10mm"/>
                </fo:simple-page-master>
              </fo:layout-master-set>

              <fo:page-sequence master-reference="a4-portrait">
                <fo:static-content flow-name="xsl-region-before">
                  <fo:block background-color="#1F3A5F" color="#FFFFFF" padding="6pt 8pt">
                    <fo:block font-size="11.5pt" font-weight="bold">$bannerLine</fo:block>
                    <fo:block font-size="8.5pt" color="#DDE7F5">$bannerSub</fo:block>
                  </fo:block>
                </fo:static-content>

                <fo:static-content flow-name="xsl-region-after">
                  $watermarkBlock
                  <fo:block font-size="8.5pt" color="#475569" text-align="right" border-top="0.5pt solid #CBD5E1" padding-top="3pt">
                    Page <fo:page-number/> of <fo:page-number-citation-last ref-id="doc-end"/> · பக்கம் <fo:page-number/> / <fo:page-number-citation-last ref-id="doc-end"/>
                  </fo:block>
                </fo:static-content>

                <fo:flow flow-name="xsl-region-body">
                  <fo:table table-layout="fixed" width="100%" border-collapse="collapse">
                    <fo:table-column column-width="24mm"/>
                    <fo:table-column column-width="96mm"/>
                    <fo:table-column column-width="33mm"/>
                    <fo:table-column column-width="33mm"/>
                    <fo:table-header>
                      <fo:table-row background-color="#1F3A5F" color="#FFFFFF" font-weight="bold">
                        <fo:table-cell padding="5pt 6pt" border="0.5pt solid #1F3A5F">
                          <fo:block font-size="8.5pt">Ref</fo:block>
                        </fo:table-cell>
                        <fo:table-cell padding="5pt 6pt" border="0.5pt solid #1F3A5F">
                          <fo:block font-size="8.5pt">தலைப்பு / Audit Line Item</fo:block>
                        </fo:table-cell>
                        <fo:table-cell padding="5pt 6pt" border="0.5pt solid #1F3A5F" text-align="right">
                          <fo:block font-size="8.5pt">முந்தைய / Col A</fo:block>
                        </fo:table-cell>
                        <fo:table-cell padding="5pt 6pt" border="0.5pt solid #1F3A5F" text-align="right">
                          <fo:block font-size="8.5pt">நடப்பு / Current (₹)</fo:block>
                        </fo:table-cell>
                      </fo:table-row>
                    </fo:table-header>
                    <fo:table-body>
                      $rowsXml
                    </fo:table-body>
                  </fo:table>
                  <fo:block id="doc-end"/>
                </fo:flow>
              </fo:page-sequence>
            </fo:root>
        """.trimIndent().trim()
    }
}
