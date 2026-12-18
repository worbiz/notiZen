package de.notizen.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.notizen.core.export.DefaultNoteExporter
import de.notizen.core.export.ExportDocument
import de.notizen.core.export.ExportFormat
import de.notizen.core.model.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExportSmokeTest {
    @Test
    fun pdfExportProducesReadablePdf() {
        val exporter = DefaultNoteExporter()
        val document = ExportDocument(
            title = "Android PDF Test",
            markdown = "# Überschrift\n\nText mit äöü und **fett**.",
        )

        val result = exporter.export(document, ExportFormat.PDF)
        assertTrue(result is Outcome.Ok<*>)
        val bytes = (result as Outcome.Ok<ByteArray>).value

        assertTrue(bytes.size > 200)
        assertEquals("%PDF-", bytes.copyOfRange(0, 5).decodeToString())
    }

    @Test
    fun docmExportIsMacroFreeZip() {
        val exporter = DefaultNoteExporter()
        val document = ExportDocument("Titel", "Inhalt")
        val result = exporter.export(document, ExportFormat.DOCM)
        assertTrue(result is Outcome.Ok<*>)
        val bytes = (result as Outcome.Ok<ByteArray>).value

        val zip = java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(bytes))
        val names = generateSequence { zip.nextEntry?.name }.toList()
        assertTrue(names.contains("[Content_Types].xml"))
        assertTrue(names.contains("word/document.xml"))
        assertTrue(!names.contains("word/vbaProject.bin"))
    }
}
