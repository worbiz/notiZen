package de.notizen.core.export

import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.nio.charset.StandardCharsets
import java.util.zip.ZipOutputStream

/**
 * Local exporter for TXT, PDF, DOCX, DOCM (macro-free) and ODT.
 *
 * PDF rendering is delegated to the platform writer because Android and the
 * desktop use different PDF engines. All other formats are plain container
 * writers with no templates, no external references and no macros.
 */
class DefaultNoteExporter : NoteExporter {

    override fun export(
        document: ExportDocument,
        format: ExportFormat,
    ): Outcome<ByteArray> = try {
        val title = displayTitle(document)
        val lines = renderLines(document.markdown)
        val bytes = when (format) {
            ExportFormat.TXT -> plainText(title, document.markdown)
            ExportFormat.PDF -> createPlatformPdfWriter().write(title, lines)
            ExportFormat.DOCX -> wordDocument(title, lines, macroEnabled = false)
            ExportFormat.DOCM -> wordDocument(title, lines, macroEnabled = true)
            ExportFormat.ODT -> openDocument(title, lines)
        }
        Outcome.Ok(bytes)
    } catch (e: Exception) {
        Outcome.Err(AppError.Io("Export fehlgeschlagen: ${e.message ?: "unbekannter Fehler"}"))
    }

    private fun displayTitle(document: ExportDocument): String =
        document.title.ifBlank { "Notiz" }

    private fun plainText(title: String, markdown: String): ByteArray {
        val body = markdown.trimEnd()
        val text = if (body.isEmpty()) "$title\n" else "$title\n\n$body\n"
        return text.encodeToByteArray()
    }

    // ------------------------------------------------------------- DOCX / DOCM

    private fun wordDocument(
        title: String,
        lines: List<String>,
        macroEnabled: Boolean,
    ): ByteArray {
        val documentXml = buildString {
            append(XML_HEADER)
            append("<w:document xmlns:w=\"$WORD_NS\"><w:body>")
            append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"36\"/></w:rPr>")
            append("<w:t xml:space=\"preserve\">")
            append(xmlEscape(title))
            append("</w:t></w:r></w:p>")
            for (line in lines) {
                append("<w:p>")
                if (line.isNotEmpty()) {
                    append("<w:r><w:rPr><w:sz w:val=\"22\"/></w:rPr>")
                    append("<w:t xml:space=\"preserve\">")
                    append(xmlEscape(line))
                    append("</w:t></w:r>")
                }
                append("</w:p>")
            }
            append(
                "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>",
            )
            append(
                "<w:pgMar w:top=\"1440\" w:right=\"1440\" w:bottom=\"1440\" " +
                    "w:left=\"1440\" w:header=\"720\" w:footer=\"720\" w:gutter=\"0\"/>",
            )
            append("</w:sectPr></w:body></w:document>")
        }
        val mainContentType = if (macroEnabled) {
            "application/vnd.ms-word.document.macroEnabled.main+xml"
        } else {
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"
        }
        val contentTypes = buildString {
            append(XML_HEADER)
            append("<Types xmlns=\"$CONTENT_TYPES_NS\">")
            append("<Default Extension=\"rels\" ContentType=\"$RELS_CONTENT_TYPE\"/>")
            append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
            append("<Override PartName=\"/word/document.xml\" ContentType=\"$mainContentType\"/>")
            append("</Types>")
        }
        val relationships = buildString {
            append(XML_HEADER)
            append("<Relationships xmlns=\"$PACKAGE_RELS_NS\">")
            append(
                "<Relationship Id=\"rId1\" " +
                    "Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" " +
                    "Target=\"word/document.xml\"/>",
            )
            append("</Relationships>")
        }

        val output = ByteArrayOutputStream()
        ZipOutputStream(output, StandardCharsets.UTF_8).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypes.encodeToByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(relationships.encodeToByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.encodeToByteArray())
            zip.closeEntry()
        }
        return output.toByteArray()
    }

    // ------------------------------------------------------------------- ODT

    private fun openDocument(title: String, lines: List<String>): ByteArray {
        val content = buildString {
            append(XML_HEADER)
            append("<office:document-content xmlns:office=\"$OFFICE_NS\" ")
            append("xmlns:text=\"$TEXT_NS\" office:version=\"1.2\"><office:body><office:text>")
            append("<text:h text:outline-level=\"1\">")
            append(xmlEscape(title))
            append("</text:h>")
            for (line in lines) {
                if (line.isEmpty()) {
                    append("<text:p/>")
                } else {
                    append("<text:p>")
                    append(xmlEscape(line))
                    append("</text:p>")
                }
            }
            append("</office:text></office:body></office:document-content>")
        }
        val manifest = buildString {
            append(XML_HEADER)
            append("<manifest:manifest xmlns:manifest=\"$MANIFEST_NS\" manifest:version=\"1.2\">")
            append(
                "<manifest:file-entry manifest:full-path=\"/\" " +
                    "manifest:media-type=\"application/vnd.oasis.opendocument.text\" " +
                    "manifest:version=\"1.2\"/>",
            )
            append("<manifest:file-entry manifest:full-path=\"content.xml\" manifest:media-type=\"text/xml\"/>")
            append("<manifest:file-entry manifest:full-path=\"styles.xml\" manifest:media-type=\"text/xml\"/>")
            append("<manifest:file-entry manifest:full-path=\"meta.xml\" manifest:media-type=\"text/xml\"/>")
            append("</manifest:manifest>")
        }
        val styles = buildString {
            append(XML_HEADER)
            append("<office:document-styles xmlns:office=\"$OFFICE_NS\" ")
            append("xmlns:style=\"urn:oasis:names:tc:opendocument:xmlns:style:1.0\" ")
            append("office:version=\"1.2\"><office:styles/></office:document-styles>")
        }
        val meta = buildString {
            append(XML_HEADER)
            append("<office:document-meta xmlns:office=\"$OFFICE_NS\" ")
            append("xmlns:meta=\"urn:oasis:names:tc:opendocument:xmlns:meta:1.0\" ")
            append("office:version=\"1.2\"><office:meta><meta:generator>notiZen</meta:generator>")
            append("</office:meta></office:document-meta>")
        }

        val mimetype = ODT_MIME.encodeToByteArray()
        val output = ByteArrayOutputStream()
        ZipOutputStream(output, StandardCharsets.UTF_8).use { zip ->
            val mimetypeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimetype.size.toLong()
                compressedSize = mimetype.size.toLong()
                crc = CRC32().apply { update(mimetype) }.value
            }
            zip.putNextEntry(mimetypeEntry)
            zip.write(mimetype)
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("META-INF/manifest.xml"))
            zip.write(manifest.encodeToByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("content.xml"))
            zip.write(content.encodeToByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("styles.xml"))
            zip.write(styles.encodeToByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("meta.xml"))
            zip.write(meta.encodeToByteArray())
            zip.closeEntry()
        }
        return output.toByteArray()
    }

    // ------------------------------------------------------------- text layout

    private fun renderLines(markdown: String): List<String> {
        val result = ArrayList<String>()
        var inCodeFence = false
        for (rawLine in markdown.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                continue
            }
            if (inCodeFence) {
                result += rawLine
                continue
            }
            val line = when {
                trimmed.startsWith("#") -> stripInline(trimmed.trimStart('#').trim())
                trimmed.startsWith(">") -> stripInline(trimmed.trimStart('>').trim())
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") ->
                    "• " + stripInline(trimmed.drop(2))

                else -> stripInline(trimmed)
            }
            result += line
        }
        while (result.isNotEmpty() && result.last().isEmpty()) result.removeAt(result.lastIndex)
        return result
    }

    private fun stripInline(text: String): String {
        var result = text
        result = result.replace(Regex("!\\[([^]]*)]\\([^)]*\\)"), "$1")
        result = result.replace(Regex("\\[([^]]*)]\\(([^)]*)\\)"), "$1 ($2)")
        result = result.replace("**", "")
        result = result.replace("__", "")
        result = result.replace(Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)"), "$1")
        result = result.replace(Regex("~~([^~]+)~~"), "$1")
        result = result.replace(Regex("`([^`]*)`"), "$1")
        return result
    }

    private fun xmlEscape(value: String): String {
        val builder = StringBuilder(value.length)
        for (char in value) {
            when {
                char == '&' -> builder.append("&amp;")
                char == '<' -> builder.append("&lt;")
                char == '>' -> builder.append("&gt;")
                char == '"' -> builder.append("&quot;")
                char == '\'' -> builder.append("&apos;")
                char == '\t' || char == '\n' || char == '\r' -> builder.append(' ')
                char.code < 0x20 -> Unit
                else -> builder.append(char)
            }
        }
        return builder.toString()
    }

    private companion object {
        const val XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
        const val WORD_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        const val CONTENT_TYPES_NS = "http://schemas.openxmlformats.org/package/2006/content-types"
        const val PACKAGE_RELS_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
        const val RELS_CONTENT_TYPE = "application/vnd.openxmlformats-package.relationships+xml"
        const val OFFICE_NS = "urn:oasis:names:tc:opendocument:xmlns:office:1.0"
        const val TEXT_NS = "urn:oasis:names:tc:opendocument:xmlns:text:1.0"
        const val MANIFEST_NS = "urn:oasis:names:tc:opendocument:xmlns:manifest:1.0"
        const val ODT_MIME = "application/vnd.oasis.opendocument.text"
    }
}
