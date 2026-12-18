package de.notizen.core.export

import de.notizen.core.model.Outcome
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

class DefaultNoteExporterTest {

    private val exporter = DefaultNoteExporter()

    private val document = ExportDocument(
        title = "Einkauf & Planung",
        markdown = """
            # Einkauf

            - Milch
            - **Brot**
            - [Rezept](https://example.org/rez)
        """.trimIndent(),
    )

    @Test
    fun txtKeepsMarkdownAndTitle() {
        val bytes = ok(exporter.export(document, ExportFormat.TXT))
        val text = bytes.decodeToString()

        assertTrue(text.startsWith("Einkauf & Planung\n\n"), text)
        assertTrue(text.contains("# Einkauf"), text)
        assertTrue(text.contains("**Brot**"), text)
        assertTrue(text.endsWith("\n"))
    }

    @Test
    fun docxHasValidPartsAndRenderedText() {
        val bytes = ok(exporter.export(document, ExportFormat.DOCX))
        val entries = unzip(bytes)

        assertEquals(
            setOf("[Content_Types].xml", "_rels/.rels", "word/document.xml"),
            entries.keys,
        )
        val contentTypes = entries.getValue("[Content_Types].xml").decodeToString()
        assertTrue(
            contentTypes.contains(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml",
            ),
            contentTypes,
        )
        assertFalse(contentTypes.contains("macroEnabled"), contentTypes)
        assertFalse(entries.containsKey("word/vbaProject.bin"))

        val body = entries.getValue("word/document.xml").decodeToString()
        assertTrue(body.contains("Einkauf &amp; Planung"), body)
        assertTrue(body.contains("Einkauf"), body)
        assertTrue(body.contains("Milch"), body)
        assertTrue(body.contains("Brot"), body)
        assertTrue(body.contains("Rezept (https://example.org/rez)"), body)
        assertFalse(body.contains("**"), body)
        assertFalse(body.contains("<w:t># Einkauf"), body)
    }

    @Test
    fun docmIsMacroFreeButMacroEnabled() {
        val bytes = ok(exporter.export(document, ExportFormat.DOCM))
        val entries = unzip(bytes)

        val contentTypes = entries.getValue("[Content_Types].xml").decodeToString()
        assertTrue(contentTypes.contains("macroEnabled.main+xml"), contentTypes)
        assertFalse(entries.containsKey("word/vbaProject.bin"))
        assertTrue(entries.containsKey("word/document.xml"))
    }

    @Test
    fun odtStartsWithStoredMimetypeAndRendersText() {
        val bytes = ok(exporter.export(document, ExportFormat.ODT))

        val first = firstEntry(bytes)
        assertEquals("mimetype", first.name)
        assertEquals(java.util.zip.ZipEntry.STORED, first.method)
        assertEquals("application/vnd.oasis.opendocument.text", first.content.decodeToString())

        val entries = unzip(bytes)
        assertTrue(entries.containsKey("META-INF/manifest.xml"))
        val content = entries.getValue("content.xml").decodeToString()
        assertTrue(content.contains("Einkauf &amp; Planung"), content)
        assertTrue(content.contains("Milch"), content)
        assertTrue(content.contains("Rezept (https://example.org/rez)"), content)
        assertFalse(content.contains("**"), content)
    }

    @Test
    fun pdfIsReadableAndContainsText() {
        val bytes = ok(exporter.export(document, ExportFormat.PDF))

        assertTrue(bytes.size > 500, "PDF too small: ${bytes.size}")
        val header = bytes.copyOfRange(0, 5).decodeToString()
        assertEquals("%PDF-", header)

        val text = Loader.loadPDF(bytes).use { PDFTextStripper().getText(it) }
        assertTrue(text.contains("Einkauf & Planung"), text)
        assertTrue(text.contains("Einkauf"), text)
        assertTrue(text.contains("Milch"), text)
        assertTrue(text.contains("Brot"), text)
        assertTrue(text.contains("Rezept (https://example.org/rez)"), text)
    }

    @Test
    fun pdfHandlesUmlautsAndUnsupportedCharacters() {
        val special = ExportDocument(
            title = "Grüße äöü",
            markdown = "Zeile mit Ümlauten und Emoji 😀 sowie <XML>.",
        )
        val bytes = ok(exporter.export(special, ExportFormat.PDF))
        val text = Loader.loadPDF(bytes).use { PDFTextStripper().getText(it) }

        assertTrue(text.contains("Grüße äöü"), text)
        assertTrue(text.contains("Ümlauten"), text)
        assertFalse(text.contains("😀"), text)
    }

    @Test
    fun emptyMarkdownStillProducesTitle() {
        val empty = ExportDocument(title = "", markdown = "")
        val txt = ok(exporter.export(empty, ExportFormat.TXT)).decodeToString()
        assertEquals("Notiz\n", txt)

        val docx = unzip(ok(exporter.export(empty, ExportFormat.DOCX)))
        assertTrue(docx.getValue("word/document.xml").decodeToString().contains("Notiz"))
    }

    @Test
    fun controlCharactersAreRemovedFromXml() {
        val control = ExportDocument(
            title = "Test\u0000\u0001",
            markdown = "A\u0000B <script>alert(1)</script>",
        )
        val body = unzip(ok(exporter.export(control, ExportFormat.DOCX)))
            .getValue("word/document.xml")
            .decodeToString()

        assertFalse(body.contains("alert(1)</script>"), body)
        assertTrue(body.contains("&lt;script&gt;alert(1)&lt;/script&gt;"), body)
        assertFalse(body.contains('\u0000'))
    }

    @Test
    fun allFormatsReturnBytesWithCorrectSignature() {
        for (format in ExportFormat.entries) {
            val bytes = ok(exporter.export(document, format))
            assertTrue(bytes.isNotEmpty(), "leer: $format")
            when (format) {
                ExportFormat.TXT -> Unit
                ExportFormat.PDF -> assertEquals("%PDF-", bytes.copyOfRange(0, 5).decodeToString())
                ExportFormat.DOCX,
                ExportFormat.DOCM,
                ExportFormat.ODT,
                -> assertEquals(0x50, bytes[0].toInt() and 0xFF, "ZIP-Signatur: $format")
            }
        }
    }

    private data class Entry(val name: String, val method: Int, val content: ByteArray)

    private fun firstEntry(bytes: ByteArray): Entry {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            val entry = zip.nextEntry ?: fail("Archiv ohne Einträge")
            return Entry(entry.name, entry.method, zip.readBytes())
        }
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        return entries
    }

    private fun <T> ok(outcome: Outcome<T>): T = when (outcome) {
        is Outcome.Ok -> outcome.value
        is Outcome.Err -> fail("Erwartet Ok, war ${outcome.error}")
    }
}
