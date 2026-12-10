package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.LetterArchive
import com.example.data.LetterTemplate
import java.io.FileOutputStream

object LetterPdfPrinter {

    fun printLetter(context: Context, letter: LetterArchive, template: LetterTemplate?) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "Surat_${letter.letterNumber.replace('/', '_')}"

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val doc = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 72dpi
                val page = doc.startPage(pageInfo)
                drawLetterPage(page.canvas, letter, template)
                doc.finishPage(page)

                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage)
                } finally {
                    doc.close()
                }
            }
        }

        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    private fun drawLetterPage(canvas: Canvas, letter: LetterArchive, template: LetterTemplate?) {
        canvas.drawColor(Color.WHITE)
        val marginX = 48f
        val pageWidth = 595f
        val contentWidth = pageWidth - marginX * 2
        var y = 40f

        val kopBmp = template?.kopImageBase64?.takeIf { it.isNotBlank() }
            ?.let { SignatureUtils.decodeBase64Bitmap(it) }

        if (kopBmp != null) {
            val ratio = kopBmp.height.toFloat() / kopBmp.width.coerceAtLeast(1)
            val targetH = (contentWidth * ratio).coerceIn(70f, 120f)
            val dest = Rect(marginX.toInt(), y.toInt(), (pageWidth - marginX).toInt(), (y + targetH).toInt())
            canvas.drawBitmap(kopBmp, null, dest, null)
            y += targetH + 10f
        } else {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#094A32")
                textSize = 15f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 11f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val addrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 9f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                template?.orgTitle?.ifBlank { "HIMPUNAN SANTRI BANYUMAS (HISBAN)" }
                    ?: "HIMPUNAN SANTRI BANYUMAS (HISBAN)",
                pageWidth / 2f, y + 14f, titlePaint
            )
            canvas.drawText(
                template?.orgSubtitle?.ifBlank { "PONDOK PESANTREN LIRBOYO KOTA KEDIRI" }
                    ?: "PONDOK PESANTREN LIRBOYO KOTA KEDIRI",
                pageWidth / 2f, y + 30f, subPaint
            )
            canvas.drawText(
                template?.orgAddress?.ifBlank { "Sekretariat: Komplek PP. Lirboyo, Mojoroto, Kota Kediri • Karesidenan Banyumas" }
                    ?: "Sekretariat: Komplek PP. Lirboyo, Mojoroto, Kota Kediri • Karesidenan Banyumas",
                pageWidth / 2f, y + 44f, addrPaint
            )
            y += 56f
        }

        // Double horizontal Kop line
        val linePaint = Paint().apply { color = Color.parseColor("#094A32"); strokeWidth = 2.2f }
        canvas.drawLine(marginX, y, pageWidth - marginX, y, linePaint)
        linePaint.strokeWidth = 0.8f
        canvas.drawLine(marginX, y + 3.5f, pageWidth - marginX, y + 3.5f, linePaint)
        y += 22f

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val boldPaint = Paint(textPaint).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }

        // Metadata table
        canvas.drawText("Nomor", marginX, y, textPaint)
        canvas.drawText(": ${letter.letterNumber}", marginX + 68f, y, boldPaint)
        val dateWidth = textPaint.measureText(letter.dateText)
        canvas.drawText(letter.dateText, pageWidth - marginX - dateWidth, y, textPaint)
        y += 15f

        canvas.drawText("Lampiran", marginX, y, textPaint)
        canvas.drawText(": ${letter.attachment.ifBlank { "-" }}", marginX + 68f, y, textPaint)
        y += 15f

        canvas.drawText("Perihal", marginX, y, textPaint)
        canvas.drawText(": ${letter.subject}", marginX + 68f, y, boldPaint)
        y += 24f

        canvas.drawText("Kepada Yth.", marginX, y, textPaint)
        y += 14f
        canvas.drawText(letter.recipient, marginX, y, boldPaint)
        y += 14f
        canvas.drawText("Di Tempat", marginX, y, textPaint)
        y += 24f

        canvas.drawText("Assalamu'alaikum Warahmatullahi Wabarakatuh,", marginX, y, boldPaint)
        y += 18f

        // Wrapped body paragraphs
        for (paragraph in letter.body.split("\n")) {
            val words = paragraph.split(" ")
            var line = ""
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (textPaint.measureText(candidate) > contentWidth) {
                    canvas.drawText(line, marginX, y, textPaint)
                    y += 15f
                    line = word
                } else {
                    line = candidate
                }
            }
            if (line.isNotEmpty()) {
                canvas.drawText(line, marginX, y, textPaint)
                y += 15f
            }
            y += 4f
            if (y > 610f) break
        }

        y = y.coerceAtLeast(560f).coerceAtMost(640f)

        // Two Signatures Section + Stamp Overlay
        val leftCenter = marginX + 110f
        val rightCenter = pageWidth - marginX - 110f

        val centerText = Paint(textPaint).apply { textAlign = Paint.Align.CENTER }
        val centerBold = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER }

        canvas.drawText(letter.signer1Role, leftCenter, y, centerText)
        canvas.drawText(letter.signer2Role, rightCenter, y, centerText)

        // Draw signatures
        drawVectorSignature(canvas, letter.signer1Signature, leftCenter - 70f, y + 10f, 140f, 56f)
        drawVectorSignature(canvas, letter.signer2Signature, rightCenter - 70f, y + 10f, 140f, 56f)

        // Stamp overlay between/over signer 1
        if (letter.useStamp) {
            val stampBmp = template?.stempelImageBase64?.takeIf { it.isNotBlank() }
                ?.let { SignatureUtils.decodeBase64Bitmap(it) }
            if (stampBmp != null) {
                val stampPaint = Paint().apply { alpha = 190 }
                val dest = Rect(
                    (pageWidth / 2f - 44f).toInt(),
                    (y + 4f).toInt(),
                    (pageWidth / 2f + 44f).toInt(),
                    (y + 92f).toInt()
                )
                canvas.drawBitmap(stampBmp, null, dest, stampPaint)
            } else {
                drawDefaultHisbanStamp(canvas, pageWidth / 2f, y + 46f)
            }
        }

        val nameY = y + 82f
        canvas.drawText(letter.signer1Name, leftCenter, nameY, centerBold)
        canvas.drawText(letter.signer2Name, rightCenter, nameY, centerBold)
        canvas.drawLine(leftCenter - 65f, nameY + 3f, leftCenter + 65f, nameY + 3f, Paint().apply { color = Color.BLACK; strokeWidth = 0.8f })
        canvas.drawLine(rightCenter - 65f, nameY + 3f, rightCenter + 65f, nameY + 3f, Paint().apply { color = Color.BLACK; strokeWidth = 0.8f })
    }

    private fun drawVectorSignature(
        canvas: Canvas,
        encoded: String,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        val strokes = SignatureUtils.decodeStrokes(encoded)
        if (strokes.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A2540")
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (stroke in strokes) {
            if (stroke.size < 2) continue
            val path = Path()
            path.moveTo(left + stroke[0].first * width, top + stroke[0].second * height)
            for (i in 1 until stroke.size) {
                path.lineTo(left + stroke[i].first * width, top + stroke[i].second * height)
            }
            canvas.drawPath(path, paint)
        }
    }

    private fun drawDefaultHisbanStamp(canvas: Canvas, cx: Float, cy: Float) {
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#99094A32")
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
        }
        canvas.drawCircle(cx, cy, 34f, ringPaint)
        ringPaint.strokeWidth = 1.0f
        canvas.drawCircle(cx, cy, 28f, ringPaint)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#AA094A32")
            textSize = 7.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("HISBAN", cx, cy - 3f, txt)
        canvas.drawText("LIRBOYO", cx, cy + 7f, txt)
        txt.textSize = 5.5f
        canvas.drawText("BANYUMAS", cx, cy + 16f, txt)
    }
}
