package de.notizen.core.export

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

internal actual fun createPlatformPdfWriter(): PlatformPdfWriter = AndroidPdfWriter()

/** PDF generation with the platform PdfDocument API (A4, sans-serif). */
private class AndroidPdfWriter : PlatformPdfWriter {

    override fun write(title: String, lines: List<String>): ByteArray {
        val document = PdfDocument()
        val maxWidth = PAGE_WIDTH - MARGIN * 2

        val bodyPaint = Paint().apply {
            isAntiAlias = true
            color = Color.BLACK
            textSize = BODY_SIZE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val titlePaint = Paint(bodyPaint).apply {
            textSize = TITLE_SIZE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        var pageNumber = 1
        var page = document.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create(),
        )
        var canvas = page.canvas
        var y = MARGIN + TITLE_SIZE + 6f

        fun newPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create(),
            )
            canvas = page.canvas
            y = MARGIN + BODY_SIZE
        }

        canvas.drawText(sanitize(title), MARGIN, y, titlePaint)
        y += 14f

        for (line in lines) {
            for (part in wrapLine(line, bodyPaint, maxWidth)) {
                if (y > PAGE_HEIGHT - MARGIN) newPage()
                canvas.drawText(part, MARGIN, y, bodyPaint)
                y += LINE_HEIGHT
            }
        }

        document.finishPage(page)
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun wrapLine(text: String, paint: Paint, maxWidth: Float): List<String> {
        val safe = sanitize(text)
        if (safe.isEmpty()) return listOf("")

        val lines = ArrayList<String>()
        val words = safe.split(' ')
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                current = StringBuilder(candidate)
            } else {
                lines += current.toString()
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return if (lines.isEmpty()) listOf("") else lines
    }

    private fun sanitize(text: String): String {
        val builder = StringBuilder(text.length)
        for (char in text) {
            when {
                char == '\t' -> builder.append("    ")
                char.code >= 0x20 -> builder.append(char)
            }
        }
        return builder.toString()
    }

    private companion object {
        // A4 at 72 dpi.
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN = 50f
        const val BODY_SIZE = 11f
        const val TITLE_SIZE = 18f
        const val LINE_HEIGHT = 15f
    }
}
