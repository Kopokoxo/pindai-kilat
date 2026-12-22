package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.ScanRecord
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class PdfExportOptions(
    val title: String = "Laporan Riwayat Pemindaian",
    val includeNotes: Boolean = true,
    val includeSummary: Boolean = true,
)

object PdfExporter {
    // Standard A4 dimensions at 72 dpi
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 36f
    private const val MARGIN_TOP = 36f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2)

    private val TEAL_PRIMARY = Color.rgb(0, 106, 106)
    private val TEAL_SOFT = Color.rgb(225, 244, 244)
    private val ROW_ALT = Color.rgb(246, 250, 250)
    private val BORDER_COLOR = Color.rgb(206, 218, 218)
    private val TEXT_DARK = Color.rgb(22, 29, 29)
    private val TEXT_MUTED = Color.rgb(86, 98, 98)

    fun estimatePdfSizeKb(recordsCount: Int): Int {
        val rawKb = 4 + (recordsCount * 0.7).toInt()
        return max(4, rawKb)
    }

    fun exportToUri(
        context: Context,
        uri: Uri,
        records: List<ScanRecord>,
        options: PdfExportOptions,
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            writePdf(records, options, stream)
        } ?: error("Tidak dapat membuka lokasi penyimpanan PDF.")
    }

    fun exportToCacheForShare(
        context: Context,
        records: List<ScanRecord>,
        options: PdfExportOptions,
    ): Result<Uri> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Clean previous temporary PDFs to keep cache minimal
        exportDir.listFiles()?.forEach { it.delete() }
        val fileName = suggestedFileName()
        val file = File(exportDir, fileName)
        FileOutputStream(file).use { stream ->
            writePdf(records, options, stream)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        return "PindaiKilat_$stamp.pdf"
    }

    private fun writePdf(
        records: List<ScanRecord>,
        options: PdfExportOptions,
        outputStream: OutputStream,
    ) {
        val document = PdfDocument()
        try {
            val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
            val shortDateFmt = SimpleDateFormat("dd/MM/yy\nHH:mm", Locale("id", "ID"))
            val exportTime = dateFmt.format(Date())

            // Paints
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(205, 240, 240)
                textSize = 9.5f
            }
            val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_DARK
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val statValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEAL_PRIMARY
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 8.5f
            }
            val tableHeaderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val cellMonoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_DARK
                textSize = 8.5f
                typeface = Typeface.MONOSPACE
            }
            val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_DARK
                textSize = 8.5f
            }
            val cellMutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 8f
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.6f
                color = BORDER_COLOR
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 8f
            }

            // Column widths (sum == CONTENT_WIDTH = 523)
            val colNo = 26f
            val colFormat = 76f
            val colTime = 64f
            val colNote = if (options.includeNotes) 105f else 0f
            val colPayload = CONTENT_WIDTH - colNo - colFormat - colTime - colNote

            val xNo = MARGIN_H
            val xFormat = xNo + colNo
            val xPayload = xFormat + colFormat
            val xNote = xPayload + colPayload
            val xTime = xNote + colNote

            fun drawPageHeader(canvas: Canvas, isFirstPage: Boolean): Float {
                var y = MARGIN_TOP
                if (isFirstPage) {
                    val headerRect = RectF(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 66f)
                    fillPaint.color = TEAL_PRIMARY
                    canvas.drawRoundRect(headerRect, 8f, 8f, fillPaint)
                    canvas.drawText(options.title.ifBlank { "Laporan Riwayat Pemindaian" }, MARGIN_H + 16f, y + 29f, brandPaint)
                    canvas.drawText("PindaiKilat • Diekspor $exportTime • 100% Offline", MARGIN_H + 16f, y + 48f, subHeaderPaint)
                    y += 78f

                    if (options.includeSummary) {
                        val uniqueFormats = records.map { it.format }.distinct().size
                        val favoriteCount = records.count { it.isFavorite }
                        val topFormat = records.groupingBy { it.format }.eachCount()
                            .maxByOrNull { it.value }?.key?.let { BarcodeHelper.formatLabel(it) } ?: "—"

                        val cardGap = 8f
                        val cardWidth = (CONTENT_WIDTH - cardGap * 3) / 4f
                        val cardHeight = 46f
                        val metrics = listOf(
                            "Total Pindai" to records.size.toString(),
                            "Format Unik" to uniqueFormats.toString(),
                            "Favorit" to favoriteCount.toString(),
                            "Terbanyak" to topFormat,
                        )
                        metrics.forEachIndexed { idx, (label, value) ->
                            val cx = MARGIN_H + idx * (cardWidth + cardGap)
                            val rect = RectF(cx, y, cx + cardWidth, y + cardHeight)
                            fillPaint.color = TEAL_SOFT
                            canvas.drawRoundRect(rect, 6f, 6f, fillPaint)
                            canvas.drawRoundRect(rect, 6f, 6f, strokePaint)
                            canvas.drawText(label, cx + 10f, y + 17f, statLabelPaint)
                            val valueDraw = if (value.length > 10) value.take(10) + "…" else value
                            canvas.drawText(valueDraw, cx + 10f, y + 35f, statValuePaint)
                        }
                        y += cardHeight + 14f
                    }
                    canvas.drawText("Daftar Pemindaian (${records.size} item)", MARGIN_H, y + 10f, sectionTitlePaint)
                    y += 18f
                } else {
                    canvas.drawText("${options.title} (lanjutan)", MARGIN_H, y + 12f, sectionTitlePaint)
                    y += 22f
                }

                // Table header bar
                fillPaint.color = TEAL_PRIMARY
                canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 22f, fillPaint)
                canvas.drawText("No", xNo + 6f, y + 14f, tableHeaderTextPaint)
                canvas.drawText("Format", xFormat + 6f, y + 14f, tableHeaderTextPaint)
                canvas.drawText("Isi Barcode / Kode", xPayload + 6f, y + 14f, tableHeaderTextPaint)
                if (options.includeNotes) {
                    canvas.drawText("Catatan", xNote + 6f, y + 14f, tableHeaderTextPaint)
                }
                canvas.drawText("Waktu", xTime + 6f, y + 14f, tableHeaderTextPaint)
                return y + 22f
            }

            fun drawFooter(canvas: Canvas, pageNum: Int) {
                val fy = PAGE_HEIGHT - 22f
                canvas.drawLine(MARGIN_H, fy - 12f, MARGIN_H + CONTENT_WIDTH, fy - 12f, strokePaint)
                canvas.drawText("Dibuat secara lokal oleh PindaiKilat", MARGIN_H, fy, footerPaint)
                val pageLabel = "Halaman $pageNum"
                val lw = footerPaint.measureText(pageLabel)
                canvas.drawText(pageLabel, MARGIN_H + CONTENT_WIDTH - lw, fy, footerPaint)
            }

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas
            var cursorY = drawPageHeader(canvas, isFirstPage = true)
            val maxContentY = PAGE_HEIGHT - MARGIN_BOTTOM

            if (records.isEmpty()) {
                val emptyText = "Tidak ada data pemindaian."
                canvas.drawText(emptyText, MARGIN_H + 10f, cursorY + 24f, cellMutedPaint)
                drawFooter(canvas, pageNumber)
                document.finishPage(page)
            } else {
                records.forEachIndexed { index, record ->
                    val payloadLayout = buildStaticLayout(
                        text = record.rawValue.take(400),
                        paint = cellMonoPaint,
                        width = (colPayload - 12f).toInt(),
                    )
                    val noteLayout = if (options.includeNotes) {
                        buildStaticLayout(
                            text = record.note.ifBlank { "—" }.take(180),
                            paint = cellMutedPaint,
                            width = (colNote - 12f).toInt(),
                        )
                    } else null
                    val timeLayout = buildStaticLayout(
                        text = shortDateFmt.format(Date(record.timestamp)),
                        paint = cellMutedPaint,
                        width = (colTime - 10f).toInt(),
                    )
                    val formatText = "${BarcodeHelper.formatLabel(record.format)}\n${record.category}"
                    val formatLayout = buildStaticLayout(
                        text = formatText,
                        paint = cellTextPaint,
                        width = (colFormat - 10f).toInt(),
                    )

                    val contentHeight = maxOf(
                        payloadLayout.height,
                        noteLayout?.height ?: 0,
                        timeLayout.height,
                        formatLayout.height,
                    )
                    val rowHeight = max(28f, contentHeight + 12f)

                    if (cursorY + rowHeight > maxContentY) {
                        drawFooter(canvas, pageNumber)
                        document.finishPage(page)
                        pageNumber++
                        pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                        page = document.startPage(pageInfo)
                        canvas = page.canvas
                        cursorY = drawPageHeader(canvas, isFirstPage = false)
                    }

                    if (index % 2 == 1) {
                        fillPaint.color = ROW_ALT
                        canvas.drawRect(MARGIN_H, cursorY, MARGIN_H + CONTENT_WIDTH, cursorY + rowHeight, fillPaint)
                    }
                    canvas.drawRect(MARGIN_H, cursorY, MARGIN_H + CONTENT_WIDTH, cursorY + rowHeight, strokePaint)

                    // Row index
                    canvas.drawText("${index + 1}", xNo + 6f, cursorY + 15f, cellTextPaint)

                    // Format
                    drawLayout(canvas, formatLayout, xFormat + 5f, cursorY + 6f)

                    // Payload
                    drawLayout(canvas, payloadLayout, xPayload + 6f, cursorY + 6f)

                    // Note
                    if (noteLayout != null) {
                        drawLayout(canvas, noteLayout, xNote + 6f, cursorY + 6f)
                    }

                    // Time
                    drawLayout(canvas, timeLayout, xTime + 5f, cursorY + 6f)

                    cursorY += rowHeight
                }
                drawFooter(canvas, pageNumber)
                document.finishPage(page)
            }

            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        val safeWidth = max(16, width)
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1.0f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
