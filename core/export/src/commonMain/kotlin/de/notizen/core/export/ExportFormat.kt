package de.notizen.core.export

enum class ExportFormat(
    val displayName: String,
    val extension: String,
    val mimeType: String,
) {
    TXT("Text", "txt", "text/plain"),
    PDF("PDF", "pdf", "application/pdf"),
    DOCX(
        "Word (DOCX)",
        "docx",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    ),
    DOCM(
        "Word makrofrei (DOCM)",
        "docm",
        "application/vnd.ms-word.document.macroEnabled.12",
    ),
    ODT("OpenDocument (ODT)", "odt", "application/vnd.oasis.opendocument.text"),
}
