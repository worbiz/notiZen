package de.notizen.core.export

import de.notizen.core.model.Outcome

/** One note to export. Markdown is kept as authored. */
data class ExportDocument(
    val title: String,
    val markdown: String,
)

/**
 * Converts a note into a downloadable file. Implementations are local-only and
 * do not add metadata, macros or external links.
 */
interface NoteExporter {
    fun export(document: ExportDocument, format: ExportFormat): Outcome<ByteArray>
}

internal interface PlatformPdfWriter {
    fun write(title: String, lines: List<String>): ByteArray
}

internal expect fun createPlatformPdfWriter(): PlatformPdfWriter
