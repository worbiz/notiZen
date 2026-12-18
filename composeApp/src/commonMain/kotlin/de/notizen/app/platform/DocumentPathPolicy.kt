package de.notizen.app.platform

/** Normalizes a display/file name without path separators or control nulls. */
fun sanitizeDocumentName(raw: String): String = raw
    .substringAfterLast('/')
    .substringAfterLast('\\')
    .replace("\u0000", "")
    .trim()

/**
 * Validates a relative document path and returns safe segments.
 *
 * Rejects absolute paths, traversal (`..`), empty segments and null bytes.
 */
fun sanitizeRelativePathSegments(raw: String): List<String>? {
    if (raw.contains('\u0000')) return null
    val normalized = raw.replace('\\', '/').trim()
    if (normalized.isEmpty() || normalized.startsWith('/')) return null
    val segments = normalized.split('/')
        .filter { it.isNotEmpty() && it != "." }
        .map(::sanitizeDocumentName)
    if (segments.isEmpty() || segments.any { it.isEmpty() || it == ".." }) return null
    return segments
}
