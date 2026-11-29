package com.mpcs.audit.desktop.poc

import com.mpcs.audit.core.export.AuditReportDocument
import java.io.File
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Candidate 2 (Stage A): Zero-JS HTML + CSS (`@font-face` base64 Noto Sans Tamil + Noto Sans)
 * generated solely from [AuditReportDocument] strings and printed via headless Chromium / MS Edge
 * (`--headless --print-to-pdf --no-pdf-header-footer`).
 */
object EdgeHtmlPdfPocExporter {

    private fun escapeHtml(raw: String): String = buildString(raw.length + 16) {
        raw.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    fun buildSelfContainedHtml(
        doc: AuditReportDocument,
        rows: List<StageAPocSampleFixture.BilingualSampleRow>,
    ): String {
        val tamilRegB64 = Base64.getEncoder().encodeToString(StageAPocSampleFixture.loadFontBytes("noto_sans_tamil_regular.ttf"))
        val tamilBoldB64 = Base64.getEncoder().encodeToString(StageAPocSampleFixture.loadFontBytes("noto_sans_tamil_bold.ttf"))
        val latinRegB64 = Base64.getEncoder().encodeToString(StageAPocSampleFixture.loadFontBytes("noto_sans_regular.ttf"))
        val latinBoldB64 = Base64.getEncoder().encodeToString(StageAPocSampleFixture.loadFontBytes("noto_sans_bold.ttf"))

        val rowsHtml = buildString {
            rows.forEachIndexed { idx, r ->
                val cls = when {
                    r.isTotal -> "total-row"
                    idx % 2 == 1 -> "alt-row"
                    else -> ""
                }
                val labelHtml = if (r.labelTa.isNotBlank() && r.labelTa != r.labelEn) {
                    """<div class="ta">${escapeHtml(r.labelTa)}</div><div class="en-sub">${escapeHtml(r.labelEn)}</div>"""
                } else {
                    """<div>${escapeHtml(r.labelEn)}</div>"""
                }
                appendLine(
                    """
                    <tr class="$cls">
                      <td class="ref">${escapeHtml(r.code)}</td>
                      <td>$labelHtml</td>
                      <td class="num">${escapeHtml(r.priorText)}</td>
                      <td class="num strong">${escapeHtml(r.currentText)}</td>
                    </tr>
                    """.trimIndent(),
                )
            }
        }

        val watermarkHtml = if (doc.mode.name == "DRAFT") {
            """<div class="watermark">${escapeHtml(doc.draftWatermarkText)}</div>"""
        } else {
            ""
        }

        return """
            <!DOCTYPE html>
            <html lang="ta">
            <head>
              <meta charset="UTF-8" />
              <title>${escapeHtml(doc.societyCode)} - ${escapeHtml(doc.societyName)}</title>
              <style>
                @font-face {
                  font-family: 'MPCS Noto Tamil';
                  font-weight: 400;
                  src: url(data:font/ttf;base64,$tamilRegB64) format('truetype');
                }
                @font-face {
                  font-family: 'MPCS Noto Tamil';
                  font-weight: 700;
                  src: url(data:font/ttf;base64,$tamilBoldB64) format('truetype');
                }
                @font-face {
                  font-family: 'MPCS Noto Sans';
                  font-weight: 400;
                  src: url(data:font/ttf;base64,$latinRegB64) format('truetype');
                }
                @font-face {
                  font-family: 'MPCS Noto Sans';
                  font-weight: 700;
                  src: url(data:font/ttf;base64,$latinBoldB64) format('truetype');
                }
                @page {
                  size: A4 portrait;
                  margin: 12mm 12mm 15mm 12mm;
                  @bottom-right {
                    content: "Page " counter(page) " of " counter(pages);
                    font-family: 'MPCS Noto Sans', 'MPCS Noto Tamil', sans-serif;
                    font-size: 8.5pt;
                    color: #475569;
                  }
                }
                * { box-sizing: border-box; }
                body {
                  margin: 0;
                  font-family: 'MPCS Noto Tamil', 'MPCS Noto Sans', sans-serif;
                  font-size: 9.5pt;
                  line-height: 1.38;
                  color: #0F172A;
                  -webkit-print-color-adjust: exact;
                  print-color-adjust: exact;
                }
                .watermark {
                  position: fixed;
                  top: 42%;
                  left: 10%;
                  width: 80%;
                  text-align: center;
                  font-size: 46pt;
                  font-weight: 700;
                  color: rgba(198, 40, 40, 0.16);
                  transform: rotate(-28deg);
                  pointer-events: none;
                  z-index: 9999;
                }
                table.report {
                  width: 100%;
                  border-collapse: collapse;
                }
                thead { display: table-header-group; }
                tr { break-inside: avoid; page-break-inside: avoid; }
                th, td {
                  border: 0.5pt solid #CBD5E1;
                  padding: 4pt 6pt;
                  vertical-align: top;
                }
                .banner-cell {
                  background-color: #1F3A5F;
                  color: #FFFFFF;
                  text-align: left;
                  padding: 7pt 8pt;
                  border-color: #1F3A5F;
                }
                .banner-title { font-size: 11.5pt; font-weight: 700; }
                .banner-sub { font-size: 8.5pt; color: #DDE7F5; margin-top: 2pt; }
                .col-hdr th {
                  background-color: #1F3A5F;
                  color: #FFFFFF;
                  font-size: 8.5pt;
                  font-weight: 700;
                  border-color: #1F3A5F;
                }
                .alt-row td { background-color: #F4F6FA; }
                .total-row td { background-color: #E2E8F0; font-weight: 700; }
                .ref { width: 17mm; font-size: 8pt; color: #475569; }
                .num { width: 32mm; text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
                .strong { font-weight: 700; }
                .en-sub { font-size: 8.5pt; color: #334155; }
              </style>
            </head>
            <body>
              $watermarkHtml
              <table class="report">
                <thead>
                  <tr>
                    <th colspan="4" class="banner-cell">
                      <div class="banner-title">${escapeHtml("${doc.societyCode} – ${doc.societyName} (${doc.yearLabel})")}</div>
                      <div class="banner-sub">${escapeHtml("${doc.periodLabel} · ${doc.bannerText} · HTML+CSS Chromium/Edge Print PoC")}</div>
                    </th>
                  </tr>
                  <tr class="col-hdr">
                    <th>Ref</th>
                    <th>தலைப்பு / Audit Line Item</th>
                    <th style="text-align:right">முந்தைய / Col A</th>
                    <th style="text-align:right">நடப்பு / Current (₹)</th>
                  </tr>
                </thead>
                <tbody>
                  $rowsHtml
                </tbody>
              </table>
            </body>
            </html>
        """.trimIndent()
    }

    fun writeHtmlAndPrintPdfIfBrowserAvailable(
        doc: AuditReportDocument,
        rows: List<StageAPocSampleFixture.BilingualSampleRow>,
        outputHtml: File,
        outputPdf: File,
    ): File? {
        outputHtml.parentFile?.mkdirs()
        outputPdf.parentFile?.mkdirs()
        outputHtml.writeText(buildSelfContainedHtml(doc, rows), Charsets.UTF_8)

        val browser = findHeadlessBrowserExecutable() ?: return null
        val userDataDir = java.nio.file.Files.createTempDirectory("mpcs_edge_profile").toFile()
        return try {
            val cmd = listOf(
                browser,
                "--headless=new",
                "--disable-gpu",
                "--no-sandbox",
                "--no-pdf-header-footer",
                "--user-data-dir=${userDataDir.absolutePath}",
                "--print-to-pdf=${outputPdf.absolutePath}",
                outputHtml.toURI().toString(),
            )
            val proc = ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start()
            val finished = proc.waitFor(45L, TimeUnit.SECONDS)
            val log = proc.inputStream.bufferedReader().readText()
            check(finished && proc.exitValue() == 0 && outputPdf.exists() && outputPdf.length() > 1_000L) {
                "Headless PDF print failed (exit=${if (finished) proc.exitValue() else -1}): $log"
            }
            outputPdf
        } finally {
            userDataDir.deleteRecursively()
        }
    }

    fun findHeadlessBrowserExecutable(): String? {
        val candidates = listOf(
            "msedge",
            "microsoft-edge",
            "google-chrome",
            "chromium",
            "chromium-browser",
            "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe",
            "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe",
        )
        for (c in candidates) {
            if (c.contains("\\") || c.contains("/")) {
                if (File(c).exists()) return c
            } else {
                val which = runCatching {
                    val p = ProcessBuilder("which", c).start()
                    if (p.waitFor(3, TimeUnit.SECONDS) && p.exitValue() == 0) {
                        p.inputStream.bufferedReader().readText().trim().takeIf { it.isNotEmpty() }
                    } else null
                }.getOrNull()
                if (which != null) return which
            }
        }
        return null
    }
}

