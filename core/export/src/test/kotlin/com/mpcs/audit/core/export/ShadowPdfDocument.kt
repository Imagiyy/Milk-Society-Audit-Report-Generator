package com.mpcs.audit.core.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import java.io.OutputStream

/**
 * Robolectric 4.17 does not ship a framework shadow for `android.graphics.pdf.PdfDocument`
 * (causing `PdfDocument.startPage` to throw `document is closed!` on JVM because native Skia PDF is absent).
 *
 * This test shadow backs each page with a real [Bitmap] + [Canvas] (so drawing calls, `#0D3B66`
 * rects, and `StaticLayout` execute) and emits a valid multi-page PDF via PDFBox on [writeTo].
 */
@Implements(PdfDocument::class)
class ShadowPdfDocument {
    private val finishedPages = mutableListOf<PdfDocument.PageInfo>()
    private val bitmaps = mutableListOf<Bitmap>()
    private var closed = false

    @Implementation
    fun __constructor__() {
        lastBitmaps.clear()
    }

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        check(!closed) { "document is closed!" }
        val bmp = Bitmap.createBitmap(pageInfo.pageWidth, pageInfo.pageHeight, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val canvas = Canvas(bmp)
        val page = Shadow.newInstanceOf(PdfDocument.Page::class.java)
        val shadowPage = Shadow.extract<ShadowPdfPage>(page)
        shadowPage.pageInfo = pageInfo
        shadowPage.pageCanvas = canvas
        shadowPage.bitmap = bmp
        return page
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        val sp = Shadow.extract<ShadowPdfPage>(page)
        sp.pageInfo?.let { finishedPages.add(it) }
        sp.bitmap?.let {
            bitmaps.add(it)
            lastBitmaps.add(it)
        }
    }

    @Implementation
    fun getPages(): List<PdfDocument.PageInfo> = finishedPages.toList()

    @Implementation
    fun writeTo(out: OutputStream) {
        PDDocument().use { pd ->
            finishedPages.forEachIndexed { idx, info ->
                val pdPage = PDPage(PDRectangle(info.pageWidth.toFloat(), info.pageHeight.toFloat()))
                pd.addPage(pdPage)
                // Keep valid PDF content stream per page so PDFBox / PDF viewers open every page cleanly
                PDPageContentStream(pd, pdPage).use { stream ->
                    stream.beginText()
                    stream.setFont(org.apache.pdfbox.pdmodel.font.PDType1Font.HELVETICA, 8f)
                    stream.newLineAtOffset(28f, 20f)
                    stream.showText("MPCS Audit Page ${idx + 1} of ${finishedPages.size}")
                    stream.endText()
                }
            }
            pd.save(out)
        }
    }

    @Implementation
    fun close() {
        closed = true
    }

    companion object {
        val lastBitmaps: MutableList<Bitmap> = mutableListOf()
    }
}

@Implements(PdfDocument.Page::class)
class ShadowPdfPage {
    var pageInfo: PdfDocument.PageInfo? = null
    var pageCanvas: Canvas? = null
    var bitmap: Bitmap? = null

    @Implementation
    fun getCanvas(): Canvas = checkNotNull(pageCanvas)

    @Implementation
    fun getInfo(): PdfDocument.PageInfo = checkNotNull(pageInfo)
}

