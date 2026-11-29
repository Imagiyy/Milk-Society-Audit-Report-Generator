package com.mpcs.audit.desktop.poc

import org.jetbrains.skia.Color
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Typeface
import org.jetbrains.skia.paragraph.Alignment
import org.jetbrains.skia.paragraph.FontCollection
import org.jetbrains.skia.paragraph.ParagraphBuilder
import org.jetbrains.skia.paragraph.ParagraphStyle
import org.jetbrains.skia.paragraph.TextStyle
import org.jetbrains.skia.paragraph.TypefaceFontProvider
import org.jetbrains.skia.shaper.Shaper
import java.io.File

data class ShapedRunSummary(
    val inputCodePoints: Int,
    val shapedGlyphCount: Int,
    val widthPx: Float,
)

data class SkikoPageRenderResult(
    val pngFile: File,
    val unresolvedGlyphCount: Int,
    val totalParagraphs: Int,
)

/**
 * Isolated 7B.0 Desktop Proof-of-Concept exercising Skiko's font loading, HarfBuzz Tamil shaping,
 * and probing whether Skiko AWT exposes a native vector PDF writer (`SkDocument`).
 */
object SkikoTamilPocRenderer {

    private const val TAMIL_FAMILY = "MPCS Noto Tamil"
    private const val LATIN_FAMILY = "MPCS Noto Sans"
    private const val HEADER_DARK_BLUE = 0xFF1F3A5F.toInt()
    private const val TABLE_ALT_GRAY = 0xFFF4F6FA.toInt()
    private const val BORDER_GRAY = 0xFFD0D7E2.toInt()
    private const val DRAFT_WATERMARK = 0x22C62828

    fun isSkikoNativePdfAvailable(): Boolean {
        val candidateClasses = listOf(
            "org.jetbrains.skia.Document",
            "org.jetbrains.skia.SkDocument",
            "org.jetbrains.skia.pdf.Document",
        )
        return candidateClasses.any { fqcn ->
            runCatching { Class.forName(fqcn) }.isSuccess
        }
    }

    private fun loadTypeface(resourceName: String): Typeface {
        val bytes = checkNotNull(
            Thread.currentThread().contextClassLoader.getResourceAsStream(resourceName)?.readBytes(),
        ) { "Missing bundled font resource: $resourceName" }
        return checkNotNull(FontMgr.default.makeFromData(Data.makeFromBytes(bytes))) {
            "Failed to parse Typeface from resource: $resourceName"
        }
    }

    private fun buildFontContext(): Pair<TypefaceFontProvider, FontCollection> {
        val tamilRegular = loadTypeface("noto_sans_tamil_regular.ttf")
        val tamilBold = loadTypeface("noto_sans_tamil_bold.ttf")
        val latinRegular = loadTypeface("noto_sans_regular.ttf")
        val latinBold = loadTypeface("noto_sans_bold.ttf")

        val provider = TypefaceFontProvider()
        provider.registerTypeface(tamilRegular, TAMIL_FAMILY)
        provider.registerTypeface(tamilBold, TAMIL_FAMILY)
        provider.registerTypeface(latinRegular, LATIN_FAMILY)
        provider.registerTypeface(latinBold, LATIN_FAMILY)

        val collection = FontCollection()
            .setAssetFontManager(provider)
            .setDefaultFontManager(FontMgr.default)
        return provider to collection
    }

    fun shapeTamilTextWithHarfBuzz(text: String): ShapedRunSummary {
        val (provider, _) = buildFontContext()
        val tamilTf = loadTypeface("noto_sans_tamil_regular.ttf")
        val font = Font(tamilTf, 18f)
        val line = Shaper.makeShapeThenWrap(provider).use { shaper ->
            shaper.shapeLine(text, font)
        }
        return line.use {
            ShapedRunSummary(
                inputCodePoints = text.codePointCount(0, text.length),
                shapedGlyphCount = it.glyphs.size,
                widthPx = it.width,
            )
        }
    }

    fun renderBilingualSamplePageToPng(outputPng: File): SkikoPageRenderResult {
        outputPng.parentFile?.mkdirs()
        val (_, fontCollection) = buildFontContext()
        val width = 1190
        val height = 1684
        var totalUnresolved = 0
        var builtCount = 0

        fun drawParagraph(
            canvas: org.jetbrains.skia.Canvas,
            text: String,
            x: Float,
            y: Float,
            maxWidth: Float,
            fontSize: Float,
            bold: Boolean = false,
            color: Int = Color.BLACK,
            align: Alignment = Alignment.LEFT,
        ): Float {
            val style = ParagraphStyle().apply { alignment = align }
            val ts = TextStyle().apply {
                setFontFamilies(arrayOf(TAMIL_FAMILY, LATIN_FAMILY))
                setFontSize(fontSize)
                setColor(color)
                setFontStyle(if (bold) FontStyle.BOLD else FontStyle.NORMAL)
                setHeight(1.38f)
            }
            val paragraph = ParagraphBuilder(style, fontCollection).use { pb ->
                pb.pushStyle(ts)
                pb.addText(text)
                pb.popStyle()
                pb.build()
            }
            return paragraph.use { p ->
                p.layout(maxWidth)
                totalUnresolved += p.unresolvedGlyphsCount
                builtCount++
                p.paint(canvas, x, y)
                p.height
            }
        }

        Surface.makeRasterN32Premul(width, height).use { surface ->
            val canvas = surface.canvas
            canvas.clear(Color.WHITE)

            // Dark-blue repeating audit report banner
            Paint().use { p ->
                p.color = HEADER_DARK_BLUE
                canvas.drawRect(Rect.makeXYWH(48f, 48f, width - 96f, 112f), p)
            }
            drawParagraph(
                canvas = canvas,
                text = "DEMO 000 – ஸ்ரீவில்லிபுத்தூர் மாதிரி பால் சங்கம் (Fake Demo Data Only)",
                x = 68f,
                y = 66f,
                maxWidth = width - 136f,
                fontSize = 24f,
                bold = true,
                color = Color.WHITE,
            )
            drawParagraph(
                canvas = canvas,
                text = "Milk Producers Co-op Society Audit · 2024–25 · Skiko HarfBuzz PoC (PNG Raster Only)",
                x = 68f,
                y = 110f,
                maxWidth = width - 136f,
                fontSize = 16f,
                bold = false,
                color = 0xFFDDE7F5.toInt(),
            )

            // Column header bar
            val tableTop = 200f
            Paint().use { p ->
                p.color = HEADER_DARK_BLUE
                canvas.drawRect(Rect.makeXYWH(48f, tableTop, width - 96f, 48f), p)
            }
            drawParagraph(canvas, "தலைப்பு / Ledger Head (Tamil & Bilingual Conjuncts)", 64f, tableTop + 12f, 700f, 16f, bold = true, color = Color.WHITE)
            drawParagraph(canvas, "நடப்பு / Current (₹)", 780f, tableTop + 12f, 340f, 16f, bold = true, color = Color.WHITE, align = Alignment.RIGHT)

            val sampleRows = listOf(
                "ஸ்ரீவில்லிபுத்தூர் க்ஷேம நிதி – கொள / Sree & Ksha Conjuncts" to "₹12,34,567.00",
                "கூட்டுறவு பால் கொள்முதல் (பசு / எருமை – கூ, பூ, சீ, மூ, கை)" to "₹8,40,000.00",
                "உயிரெழுத்து / உயிர்மெய்: கு, கூ, கெ, கே, கை, கொ, கோ, கௌ" to "₹1,23,456.78",
                "நிரந்தர வைப்புத் தொகை – காப்புநிதி (25.00% Reserved)" to "₹2,50,000.00",
                "அண்ணா நிதி பிரிவு (10/11 உறுப்பினர் + 1/11 சங்கம் – பிடித்தம்)" to "₹11,000.00",
                "இறுதி இருப்பு – கைரொக்கம் (Closing Cash Balance)" to "₹20,000.00",
            )

            var rowY = tableTop + 52f
            sampleRows.forEachIndexed { idx, (label, amt) ->
                val rowH = 66f
                if (idx % 2 == 1) {
                    Paint().use { p ->
                        p.color = TABLE_ALT_GRAY
                        canvas.drawRect(Rect.makeXYWH(48f, rowY, width - 96f, rowH), p)
                    }
                }
                Paint().use { p ->
                    p.mode = PaintMode.STROKE
                    p.strokeWidth = 1f
                    p.color = BORDER_GRAY
                    canvas.drawRect(Rect.makeXYWH(48f, rowY, width - 96f, rowH), p)
                }
                drawParagraph(canvas, label, 64f, rowY + 14f, 700f, 17f, bold = false)
                drawParagraph(canvas, amt, 780f, rowY + 14f, 340f, 17f, bold = true, align = Alignment.RIGHT)
                rowY += rowH
            }

            // Diagonal DRAFT watermark preview
            canvas.save()
            canvas.translate(width / 2f, height / 2f + 120f)
            canvas.rotate(-32f)
            drawParagraph(
                canvas = canvas,
                text = "DRAFT · SKIKO SHAPING POC",
                x = -340f,
                y = -32f,
                maxWidth = 680f,
                fontSize = 42f,
                bold = true,
                color = DRAFT_WATERMARK,
                align = Alignment.CENTER,
            )
            canvas.restore()

            // Page number footer
            drawParagraph(
                canvas = canvas,
                text = "Page 1 of 1 · பக்கம் 1 / 1",
                x = 48f,
                y = height - 72f,
                maxWidth = width - 96f,
                fontSize = 15f,
                color = 0xFF475569.toInt(),
                align = Alignment.RIGHT,
            )

            val image = surface.makeImageSnapshot()
            val encoded = image.use { it.encodeToData(EncodedImageFormat.PNG, 100) }
                ?: error("Failed to encode Skiko surface to PNG")
            encoded.use { data ->
                outputPng.writeBytes(data.bytes)
            }
        }

        return SkikoPageRenderResult(
            pngFile = outputPng,
            unresolvedGlyphCount = totalUnresolved,
            totalParagraphs = builtCount,
        )
    }
}
