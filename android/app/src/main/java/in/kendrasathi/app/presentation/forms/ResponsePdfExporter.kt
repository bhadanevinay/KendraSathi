package `in`.kendrasathi.app.presentation.forms

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import `in`.kendrasathi.app.R
import java.io.OutputStream
import kotlin.math.max

object ResponsePdfExporter {
    private const val PAGE_W = 842
    private const val PAGE_H = 595
    private const val MARGIN = 24f
    private const val CONTENT_W = PAGE_W - MARGIN * 2f
    private const val BODY_BOTTOM = PAGE_H - MARGIN - 16f
    private const val PAD_X = 5f
    private const val PAD_Y = 5f

    private sealed interface PrintableItem {
        data class Data(val cells: List<String>, val submitted: Boolean, val zebra: Boolean) : PrintableItem
        data class Banner(val title: String) : PrintableItem
    }

    fun write(context: Context, sheet: ResponseSheet, out: OutputStream) {
        val baseTf = ResourcesCompat.getFont(context, R.font.noto_devanagari) ?: Typeface.DEFAULT
        val titlePaint = textPaint(baseTf, 13f, 0xFF302D2C.toInt(), bold = true)
        val subPaint = textPaint(baseTf, 8.5f, 0xFF6B6561.toInt(), bold = false)
        val headerPaint = textPaint(baseTf, 8.5f, 0xFFFFFFFF.toInt(), bold = true)
        val cellPaint = textPaint(baseTf, 8.2f, 0xFF302D2C.toInt(), bold = false)
        val statusSubPaint = textPaint(baseTf, 8.2f, 0xFF4C8067.toInt(), bold = true)
        val statusPendPaint = textPaint(baseTf, 8.2f, 0xFFEF784A.toInt(), bold = true)
        val bannerPaint = textPaint(baseTf, 9f, 0xFF9A421D.toInt(), bold = true)
        val footerPaint = textPaint(baseTf, 8f, 0xFF89837F.toInt(), bold = false)

        val bgHeader = Paint().apply { color = 0xFF302D2C.toInt() }
        val bgZebra = Paint().apply { color = 0xFFFCFAF7.toInt() }
        val bgWhite = Paint().apply { color = 0xFFFFFFFF.toInt() }
        val bgPeach = Paint().apply { color = 0xFFFFE2CB.toInt() }
        val bgPendingRow = Paint().apply { color = 0xFFFFF6EE.toInt() }
        val stroke = Paint().apply { color = 0xFFD6CFC9.toInt(); strokeWidth = 0.7f; style = Paint.Style.STROKE }

        val items = buildList {
            sheet.submittedRows.forEachIndexed { i, r -> add(PrintableItem.Data(rowCells(i + 1, r, sheet.isEnglish), true, i % 2 == 1)) }
            add(PrintableItem.Banner(sheet.pendingTitle))
            sheet.pendingRows.forEachIndexed { i, r -> add(PrintableItem.Data(rowCells(i + 1, r, sheet.isEnglish), false, false)) }
        }
        val bands = buildBands(sheet)
        val doc = PdfDocument()
        try {
            var pageNum = 0
            bands.forEachIndexed { bandIdx, band ->
                val colWidths = fitWidths(band, sheet)
                val bandTag = if (bands.size > 1) " (${bandIdx + 1}/${bands.size})" else ""
                var page: PdfDocument.Page? = null
                var y = MARGIN

                fun startPage(compact: Boolean) {
                    page?.let { drawFooter(it.canvas, pageNum, sheet.isEnglish, footerPaint); doc.finishPage(it) }
                    pageNum++
                    val newPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                    page = newPage
                    val c = newPage.canvas
                    val titleLay = layout(sheet.title + bandTag, titlePaint, CONTENT_W, 2)
                    titleLay.drawAt(c, MARGIN, MARGIN)
                    y = MARGIN + titleLay.height + 3f
                    if (!compact) {
                        val subLay = layout(sheet.subtitle, subPaint, CONTENT_W, 2)
                        subLay.drawAt(c, MARGIN, y)
                        y += subLay.height + 8f
                    } else y += 4f

                    val hdrCells = band.map { sheet.headers[it] }
                    val hdrLayouts = hdrCells.mapIndexed { i, txt -> layout(txt, headerPaint, colWidths[i] - PAD_X * 2f, 3) }
                    val hdrH = max(22f, (hdrLayouts.maxOfOrNull { it.height } ?: 12) + PAD_Y * 2f)
                    drawRowCells(c, y, hdrH, colWidths, hdrLayouts, bgHeader, stroke)
                    y += hdrH
                }

                startPage(compact = false)
                for (item in items) {
                    when (item) {
                        is PrintableItem.Banner -> {
                            val bLay = layout(item.title, bannerPaint, CONTENT_W - PAD_X * 2f, 2)
                            val h = max(20f, bLay.height + PAD_Y * 2f)
                            if (y + h > BODY_BOTTOM) startPage(compact = true)
                            val c = page!!.canvas
                            c.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + h, bgPeach)
                            c.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + h, stroke)
                            bLay.drawAt(c, MARGIN + PAD_X, y + (h - bLay.height) / 2f)
                            y += h
                        }
                        is PrintableItem.Data -> {
                            val lays = band.mapIndexed { i, colIdx ->
                                val p = if (colIdx == 3) (if (item.submitted) statusSubPaint else statusPendPaint) else cellPaint
                                layout(item.cells[colIdx], p, colWidths[i] - PAD_X * 2f, 5)
                            }
                            val h = max(18f, (lays.maxOfOrNull { it.height } ?: 12) + PAD_Y * 2f)
                            if (y + h > BODY_BOTTOM) startPage(compact = true)
                            val bg = when {
                                !item.submitted -> bgPendingRow
                                item.zebra -> bgZebra
                                else -> bgWhite
                            }
                            drawRowCells(page!!.canvas, y, h, colWidths, lays, bg, stroke)
                            y += h
                        }
                    }
                }
                page?.let { drawFooter(it.canvas, pageNum, sheet.isEnglish, footerPaint); doc.finishPage(it) }
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun rowCells(serial: Int, row: ResponseRow, en: Boolean): List<String> {
        val status = if (row.submitted) (if (en) "Submitted" else "सादर") else (if (en) "Pending" else "प्रलंबित")
        return listOf(serial.toString(), row.schoolName, row.udiseCode, status, row.submittedByName, row.submittedByRole, row.submittedAt) + row.answers
    }

    private fun buildBands(sheet: ResponseSheet): List<List<Int>> {
        val rawW = sheet.columnWidthsDp.mapIndexed { i, dp ->
            when (i) {
                0 -> 26f
                1 -> 132f
                else -> (dp * 0.62f).coerceIn(58f, 145f)
            }
        }
        val anchors = if (sheet.headers.size >= 2) listOf(0, 1) else listOf(0)
        val anchorW = anchors.sumOf { rawW[it].toDouble() }.toFloat()
        if (sheet.headers.size <= anchors.size) return listOf(anchors)
        val bands = mutableListOf<List<Int>>()
        var cur = anchors.toMutableList()
        var curW = anchorW
        for (idx in anchors.size until sheet.headers.size) {
            val w = rawW[idx]
            if (cur.size > anchors.size && curW + w > CONTENT_W) {
                bands += cur
                cur = anchors.toMutableList()
                curW = anchorW
            }
            cur += idx
            curW += w
        }
        if (cur.isNotEmpty()) bands += cur
        return bands
    }

    private fun fitWidths(band: List<Int>, sheet: ResponseSheet): List<Float> {
        val raw = band.map { col ->
            when (col) {
                0 -> 26f
                1 -> 132f
                else -> (sheet.columnWidthsDp[col] * 0.62f).coerceIn(58f, 145f)
            }
        }
        val fixed = if (band.firstOrNull() == 0) 26f else 0f
        val flexSum = raw.sum() - fixed
        val scale = if (flexSum > 0f) (CONTENT_W - fixed) / flexSum else 1f
        return raw.mapIndexed { i, w -> if (band[i] == 0) w else w * scale }
    }

    private fun drawRowCells(c: Canvas, top: Float, h: Float, widths: List<Float>, layouts: List<StaticLayout>, bg: Paint, stroke: Paint) {
        c.drawRect(MARGIN, top, MARGIN + CONTENT_W, top + h, bg)
        var x = MARGIN
        widths.forEachIndexed { i, w ->
            c.drawRect(x, top, x + w, top + h, stroke)
            layouts[i].drawAt(c, x + PAD_X, top + PAD_Y)
            x += w
        }
    }

    private fun drawFooter(c: Canvas, pageNum: Int, en: Boolean, paint: TextPaint) {
        val label = if (en) "KendraSathi  •  Page $pageNum" else "केंद्रसाथी  •  पृष्ठ $pageNum"
        c.drawText(label, MARGIN, PAGE_H - MARGIN + 4f, paint)
    }

    private fun textPaint(tf: Typeface, size: Float, colorInt: Int, bold: Boolean) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = if (bold) Typeface.create(tf, Typeface.BOLD) else tf
        isFakeBoldText = bold
        textSize = size
        color = colorInt
    }

    private fun layout(text: String, paint: TextPaint, width: Float, maxLines: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(10))
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

    private fun StaticLayout.drawAt(c: Canvas, x: Float, y: Float) {
        c.save(); c.translate(x, y); draw(c); c.restore()
    }
}
