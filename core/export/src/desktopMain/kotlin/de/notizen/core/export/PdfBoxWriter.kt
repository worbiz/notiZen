package de.notizen.core.export

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import java.io.ByteArrayOutputStream

internal actual fun createPlatformPdfWriter(): PlatformPdfWriter = PdfBoxWriter()

/** PDF generation with PDFBox and the standard Helvetica fonts. */
private class PdfBoxWriter : PlatformPdfWriter {

    override fun write(title: String, lines: List<String>): ByteArray {
        PDDocument().use { document ->
            val titleFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            val bodyFont = PDType1Font(Standard14Fonts.FontName.HELVETICA)
            val pageHeight = PDRectangle.A4.height
            val maxWidth = PDRectangle.A4.width - MARGIN * 2

            var page = PDPage(PDRectangle.A4)
            document.addPage(page)
            var content = PDPageContentStream(document, page)
            var y = pageHeight - MARGIN

            fun newPage() {
                content.close()
                page = PDPage(PDRectangle.A4)
                document.addPage(page)
                content = PDPageContentStream(document, page)
                y = pageHeight - MARGIN
            }

            content.beginText()
            content.setFont(titleFont, TITLE_SIZE)
            content.newLineAtOffset(MARGIN, y - TITLE_SIZE)
            content.showText(winAnsi(title))
            content.endText()
            y -= TITLE_SIZE + 18f

            for (line in lines) {
                for (part in wrapLine(line, bodyFont, maxWidth)) {
                    if (y < MARGIN + LINE_HEIGHT) newPage()
                    content.beginText()
                    content.setFont(bodyFont, BODY_SIZE)
                    content.newLineAtOffset(MARGIN, y)
                    content.showText(part)
                    content.endText()
                    y -= LINE_HEIGHT
                }
            }

            content.close()
            val output = ByteArrayOutputStream()
            document.save(output)
            return output.toByteArray()
        }
    }

    private fun wrapLine(
        text: String,
        font: PDType1Font,
        maxWidth: Float,
    ): List<String> {
        val safe = winAnsi(text)
        if (safe.isEmpty()) return listOf("")

        val lines = ArrayList<String>()
        val words = safe.split(' ')
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            val width = font.getStringWidth(candidate) / 1000f * BODY_SIZE
            if (width <= maxWidth || current.isEmpty()) {
                current = StringBuilder(candidate)
            } else {
                lines += current.toString()
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return if (lines.isEmpty()) listOf("") else lines
    }

    /** Replaces characters that the WinAnsi encoding of the standard fonts lacks. */
    private fun winAnsi(text: String): String {
        val builder = StringBuilder(text.length)
        for (char in text) {
            when {
                char == '\t' -> builder.append("    ")
                char.code in 0x20..0x7E -> builder.append(char)
                char.code in 0xA0..0xFF -> builder.append(char)
                char in WIN_ANSI_EXTRA -> builder.append(char)
                else -> builder.append('?')
            }
        }
        return builder.toString()
    }

    private companion object {
        const val MARGIN = 50f
        const val BODY_SIZE = 11f
        const val TITLE_SIZE = 18f
        const val LINE_HEIGHT = 15f
        const val WIN_ANSI_EXTRA = "€‚ƒ„…†‡ˆ‰Š‹ŒŽ‘’“”•–—˜™š›œžŸ"
    }
}
