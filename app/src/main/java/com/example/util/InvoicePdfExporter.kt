package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.Invoice
import com.example.data.formatCurrency
import com.example.data.formatQuantity
import com.example.data.formatTaxRate
import com.example.data.sanitizeDocId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object InvoicePdfExporter {
    private const val PAGE_WIDTH = 595 // A4 width in PostScript points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in PostScript points (72 dpi)
    private const val MARGIN = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private const val COLOR_NAVY = 0xFF1E3A8A.toInt()
    private const val COLOR_ROYAL = 0xFF2563EB.toInt()
    private const val COLOR_ICE_BLUE = 0xFFEFF6FF.toInt()
    private const val COLOR_TEXT_MAIN = 0xFF0F172A.toInt()
    private const val COLOR_TEXT_MUTED = 0xFF64748B.toInt()
    private const val COLOR_TEXT_LIGHT = 0xFF94A3B8.toInt()
    private const val COLOR_BORDER = 0xFFE2E8F0.toInt()

    fun generatePdfBytes(invoice: Invoice): ByteArray {
        val pdfDocument = PdfDocument()
        try {
            val totals = invoice.computeTotals()
            val currency = invoice.invCurrency.ifBlank { "$" }
            val logoBitmap = LogoImageHelper.decodeBase64ToBitmap(invoice.logo)

            var pageNumber = 1
            var page = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = page.canvas

            var y = drawHeaderAndBilling(canvas, invoice, logoBitmap, currency, totals.grandTotal)

            // Draw table header
            y = drawTableHeader(canvas, y)

            val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_TEXT_MAIN
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val itemBoldPaint = Paint(itemPaint).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                strokeWidth = 0.8f
            }

            if (invoice.items.isEmpty()) {
                val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_TEXT_LIGHT
                    textSize = 9.5f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                }
                canvas.drawText(
                    "No line items added",
                    PAGE_WIDTH / 2f,
                    y + 24f,
                    emptyPaint,
                )
                y += 42f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, borderPaint)
                y += 16f
            } else {
                val colDescWidth = CONTENT_WIDTH * 0.44f
                val colQtyRight = MARGIN + CONTENT_WIDTH * 0.54f
                val colRateRight = MARGIN + CONTENT_WIDTH * 0.69f
                val colTaxRight = MARGIN + CONTENT_WIDTH * 0.81f
                val colAmtRight = MARGIN + CONTENT_WIDTH - 8f

                invoice.items.forEach { item ->
                    val descLines = wrapText(item.description.ifBlank { "Item" }, itemBoldPaint, colDescWidth - 10f)
                    val rowHeight = (descLines.size * 12.5f + 14f).coerceAtLeast(28f)

                    if (y + rowHeight > PAGE_HEIGHT - 160f) {
                        pdfDocument.finishPage(page)
                        pageNumber += 1
                        page = pdfDocument.startPage(
                            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                        )
                        canvas = page.canvas
                        y = drawAccentStripAndResetY(canvas)
                        y = drawTableHeader(canvas, y)
                    }

                    var lineY = y + 15f
                    descLines.forEach { line ->
                        canvas.drawText(line, MARGIN + 8f, lineY, itemBoldPaint)
                        lineY += 12.5f
                    }

                    itemPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(formatQuantity(item.quantity), colQtyRight, y + 15f, itemPaint)
                    canvas.drawText(formatCurrency(item.price, currency), colRateRight, y + 15f, itemPaint)
                    canvas.drawText(formatTaxRate(item.tax), colTaxRight, y + 15f, itemPaint)
                    canvas.drawText(formatCurrency(item.lineSubtotal, currency), colAmtRight, y + 15f, itemPaint)
                    itemPaint.textAlign = Paint.Align.LEFT

                    y += rowHeight
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, borderPaint)
                }
            }

            // Summary & Terms Footer
            val footerNeeded = 155f
            if (y + footerNeeded > PAGE_HEIGHT - MARGIN) {
                pdfDocument.finishPage(page)
                pageNumber += 1
                page = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                canvas = page.canvas
                y = drawAccentStripAndResetY(canvas)
            } else {
                y = maxOf(y + 24f, PAGE_HEIGHT - 200f)
            }

            drawSummaryAndTerms(canvas, invoice, totals, currency, y)

            // Bottom thank you bar
            val bottomY = PAGE_HEIGHT - 44f
            canvas.drawLine(MARGIN, bottomY - 14f, PAGE_WIDTH - MARGIN, bottomY - 14f, borderPaint)
            val thankYouPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_TEXT_LIGHT
                textSize = 9f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Thank you for your business!", PAGE_WIDTH / 2f, bottomY, thankYouPaint)

            pdfDocument.finishPage(page)

            val outputStream = ByteArrayOutputStream()
            pdfDocument.writeTo(outputStream)
            logoBitmap?.recycle()
            return outputStream.toByteArray()
        } finally {
            pdfDocument.close()
        }
    }

    private fun drawAccentStripAndResetY(canvas: Canvas): Float {
        val stripPaint = Paint().apply { color = COLOR_NAVY }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 8f, stripPaint)
        return MARGIN
    }

    private fun drawHeaderAndBilling(
        canvas: Canvas,
        invoice: Invoice,
        logoBitmap: Bitmap?,
        currency: String,
        grandTotal: Double,
    ): Float {
        val stripPaint = Paint().apply { color = COLOR_NAVY }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 8f, stripPaint)

        val navyHeading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val invoiceTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 24f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subDetail = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9f
        }
        val metaLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9f
            textAlign = Paint.Align.RIGHT
        }
        val metaValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MAIN
            textSize = 9f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Left: Logo + Company info
        var leftY = MARGIN + 10f
        if (logoBitmap != null) {
            val maxLogoW = 130f
            val maxLogoH = 44f
            val ratio = minOf(maxLogoW / logoBitmap.width.toFloat(), maxLogoH / logoBitmap.height.toFloat(), 1f)
            val w = logoBitmap.width * ratio
            val h = logoBitmap.height * ratio
            canvas.drawBitmap(logoBitmap, null, RectF(MARGIN, leftY - 12f, MARGIN + w, leftY - 12f + h), null)
            leftY += h + 12f
        }

        canvas.drawText(invoice.bizName.ifBlank { "Your Company Name" }, MARGIN, leftY + 8f, navyHeading)
        leftY += 22f
        val bizEmail = invoice.bizEmail.ifBlank { "email@company.com" }
        val bizPhone = invoice.bizPhone.ifBlank { "+1 (555) 000-1234" }
        canvas.drawText(bizEmail, MARGIN, leftY, subDetail)
        leftY += 12f
        canvas.drawText(bizPhone, MARGIN, leftY, subDetail)
        leftY += 12f
        val bizAddrLines = wrapText(
            invoice.bizAddress.ifBlank { "123 Street Address, City, State" },
            subDetail,
            CONTENT_WIDTH * 0.52f,
        )
        bizAddrLines.forEach { line ->
            canvas.drawText(line, MARGIN, leftY, subDetail)
            leftY += 12f
        }

        // Right: INVOICE + metadata grid
        var rightY = MARGIN + 18f
        canvas.drawText("INVOICE", PAGE_WIDTH - MARGIN, rightY, invoiceTitle)
        rightY += 22f

        val labelRightX = PAGE_WIDTH - MARGIN - 96f
        val valueRightX = PAGE_WIDTH - MARGIN

        canvas.drawText("Invoice No:", labelRightX, rightY, metaLabel)
        canvas.drawText(invoice.invNumber.ifBlank { "INV-00000" }, valueRightX, rightY, metaValue)
        rightY += 14f

        canvas.drawText("Date:", labelRightX, rightY, metaLabel)
        canvas.drawText(invoice.invDate.ifBlank { "YYYY-MM-DD" }, valueRightX, rightY, metaValue)
        rightY += 14f

        canvas.drawText("Due Date:", labelRightX, rightY, metaLabel)
        canvas.drawText(invoice.invDue.ifBlank { "YYYY-MM-DD" }, valueRightX, rightY, metaValue)
        rightY += 18f

        val balanceLabelPaint = Paint(metaLabel).apply {
            color = COLOR_NAVY
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val balanceValuePaint = Paint(metaValue).apply {
            color = COLOR_ROYAL
            textSize = 12.5f
        }
        canvas.drawText("Balance Due:", labelRightX, rightY, balanceLabelPaint)
        canvas.drawText(formatCurrency(grandTotal, currency), valueRightX, rightY, balanceValuePaint)

        val dividerY = maxOf(leftY, rightY) + 18f
        val borderPaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 0.9f
        }
        canvas.drawLine(MARGIN, dividerY, PAGE_WIDTH - MARGIN, dividerY, borderPaint)

        // Bill To section
        var billY = dividerY + 20f
        val sectionLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_LIGHT
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val clientCompanyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MAIN
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val clientContactPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MAIN
            textSize = 9.5f
        }

        canvas.drawText("BILL TO:", MARGIN, billY, sectionLabelPaint)
        billY += 16f
        canvas.drawText(invoice.clientCompany.ifBlank { "Client Company Name" }, MARGIN, billY, clientCompanyPaint)
        billY += 14f
        canvas.drawText(invoice.clientName.ifBlank { "Contact Name" }, MARGIN, billY, clientContactPaint)
        billY += 12f
        canvas.drawText(invoice.clientEmail.ifBlank { "client@email.com" }, MARGIN, billY, subDetail)
        billY += 12f
        canvas.drawText(invoice.clientPhone.ifBlank { "+1 (555) 000-0000" }, MARGIN, billY, subDetail)
        billY += 12f
        wrapText(
            invoice.clientAddress.ifBlank { "Billing Address, City, State" },
            subDetail,
            CONTENT_WIDTH * 0.65f,
        ).forEach { line ->
            canvas.drawText(line, MARGIN, billY, subDetail)
            billY += 12f
        }

        return billY + 14f
    }

    private fun drawTableHeader(canvas: Canvas, startY: Float): Float {
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ICE_BLUE }
        val rect = RectF(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + 24f)
        canvas.drawRoundRect(rect, 3f, 3f, headerBg)

        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textY = startY + 15f
        canvas.drawText("ITEM DESCRIPTION", MARGIN + 8f, textY, headerText)

        headerText.textAlign = Paint.Align.RIGHT
        canvas.drawText("QTY", MARGIN + CONTENT_WIDTH * 0.54f, textY, headerText)
        canvas.drawText("RATE", MARGIN + CONTENT_WIDTH * 0.69f, textY, headerText)
        canvas.drawText("TAX", MARGIN + CONTENT_WIDTH * 0.81f, textY, headerText)
        canvas.drawText("AMOUNT", MARGIN + CONTENT_WIDTH - 8f, textY, headerText)

        return startY + 26f
    }

    private fun drawSummaryAndTerms(
        canvas: Canvas,
        invoice: Invoice,
        totals: com.example.data.InvoiceTotals,
        currency: String,
        startY: Float,
    ) {
        // Left: Notes & Terms
        val sectionLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_LIGHT
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val notesPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 8.5f
        }

        var notesY = startY
        canvas.drawText("NOTES & PAYMENT TERMS", MARGIN, notesY, sectionLabel)
        notesY += 13f
        val notesText = invoice.notes.ifBlank { "Payment is due upon receipt unless specified. Thank you!" }
        wrapText(notesText, notesPaint, CONTENT_WIDTH * 0.52f).take(10).forEach { line ->
            canvas.drawText(line, MARGIN, notesY, notesPaint)
            notesY += 11.5f
        }

        // Right: Totals Breakdown
        val sumXLeft = PAGE_WIDTH - MARGIN - 190f
        val sumXRight = PAGE_WIDTH - MARGIN
        val rowLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9.5f
        }
        val rowVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MAIN
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        var sumY = startY + 2f
        canvas.drawText("Subtotal", sumXLeft, sumY, rowLabel)
        canvas.drawText(formatCurrency(totals.subtotal, currency), sumXRight, sumY, rowVal)
        sumY += 16f

        canvas.drawText("Tax Total", sumXLeft, sumY, rowLabel)
        canvas.drawText(formatCurrency(totals.taxTotal, currency), sumXRight, sumY, rowVal)
        sumY += 16f

        if (totals.discount > 0.0) {
            canvas.drawText("Discount", sumXLeft, sumY, rowLabel)
            canvas.drawText("-${formatCurrency(totals.discount, currency)}", sumXRight, sumY, rowVal)
            sumY += 16f
        }

        if (totals.shipping > 0.0) {
            canvas.drawText("Shipping", sumXLeft, sumY, rowLabel)
            canvas.drawText("+${formatCurrency(totals.shipping, currency)}", sumXRight, sumY, rowVal)
            sumY += 16f
        }

        val navyLine = Paint().apply {
            color = COLOR_NAVY
            strokeWidth = 1.6f
        }
        canvas.drawLine(sumXLeft, sumY - 4f, sumXRight, sumY - 4f, navyLine)
        sumY += 14f

        val grandLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val grandValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ROYAL
            textSize = 14f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Total Amount", sumXLeft, sumY, grandLabel)
        canvas.drawText(formatCurrency(totals.grandTotal, currency), sumXRight, sumY, grandValue)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split("\n").forEach { paragraph ->
            if (paragraph.isBlank()) {
                result.add("")
                return@forEach
            }
            val words = paragraph.split(" ")
            var current = ""
            words.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) result.add(current)
                    current = word
                }
            }
            if (current.isNotEmpty()) result.add(current)
        }
        return result.ifEmpty { listOf("") }
    }

    suspend fun writePdfToUri(context: Context, uri: Uri, invoice: Invoice): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val bytes = generatePdfBytes(invoice)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: return@withContext Result.failure(IllegalStateException("Could not open destination file."))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun sharePdf(context: Context, invoice: Invoice): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val bytes = generatePdfBytes(invoice)
                val safeName = sanitizeDocId(invoice.invNumber).ifBlank { "INVOICE" }
                val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
                val outFile = File(pdfDir, "$safeName.pdf")
                FileOutputStream(outFile).use { it.write(bytes) }

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile,
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Invoice ${invoice.invNumber.ifBlank { safeName }}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share Invoice PDF").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(chooser)
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun printInvoice(context: Context, invoice: Invoice) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val safeName = sanitizeDocId(invoice.invNumber).ifBlank { "INVOICE" }
        val adapter = object : PrintDocumentAdapter() {
            private var pdfBytes: ByteArray? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                pdfBytes = generatePdfBytes(invoice)
                val info = PrintDocumentInfo.Builder("$safeName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                try {
                    val bytes = pdfBytes ?: generatePdfBytes(invoice)
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(
            "InvoiceMaker_$safeName",
            adapter,
            PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build(),
        )
    }
}
