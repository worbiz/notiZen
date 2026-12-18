package de.notizen.app.ui.files

import de.notizen.app.platform.IncomingFile
import de.notizen.core.archive.ArchiveInputFile
import de.notizen.core.model.AppError

internal fun uniqueArchiveEntries(files: List<IncomingFile>): List<ArchiveInputFile> {
    val used = HashSet<String>(files.size)
    return files.map { file ->
        val base = file.relativePath
        var candidate = base
        var suffix = 2
        while (!used.add(candidate)) {
            val dot = base.lastIndexOf('.')
            candidate = if (dot > 0) {
                "${base.substring(0, dot)} ($suffix)${base.substring(dot)}"
            } else {
                "$base ($suffix)"
            }
            suffix++
        }
        ArchiveInputFile(candidate, file.bytes)
    }
}

internal fun fileErrorText(error: AppError): String = when (error) {
    AppError.Cancelled -> "Abgebrochen."
    AppError.PayloadTooLarge ->
        "Zu groß: maximal 64 MiB pro Datei und 256 MiB gesamt."

    AppError.ArchiveLimitExceeded ->
        "Archiv überschreitet die Sicherheitsgrenzen (10.000 Einträge, 256 MiB)."

    AppError.ArchiveEncryptedUnsupported ->
        "Verschlüsselte Archive werden nicht unterstützt."

    AppError.NoRecipients -> "Bitte mindestens einen Empfänger wählen."
    AppError.NoMatchingSecretKey -> "Kein passender privater Schlüssel für diese Datei."
    AppError.WrongPassphrase -> "Die Passphrase ist falsch."
    AppError.IntegrityFailure -> "Die Integritätsprüfung ist fehlgeschlagen."
    AppError.CryptoFailure -> "Entschlüsselung fehlgeschlagen."
    is AppError.UnsupportedFormat -> "Format nicht unterstützt: ${error.name}."
    is AppError.KeyNotFound -> "Der Schlüssel wurde nicht gefunden."
    is AppError.InvalidParameter -> "Ungültige Eingabe (${error.name})."
    is AppError.Io -> error.message
    else -> "Vorgang fehlgeschlagen."
}

internal fun archiveBaseName(fileName: String): String =
    safeFileName(stripArchiveSuffix(fileName), fallback = "archiv")

internal fun stripArchiveSuffix(fileName: String): String {
    val lower = fileName.lowercase()
    val suffixes = listOf(
        ".tar.gz", ".tar.bz2", ".tar.xz", ".tar.lzma", ".tar.7z", ".tar",
        ".zip", ".7z", ".gz", ".bz2", ".xz", ".lzma",
    )
    val suffix = suffixes.firstOrNull { lower.endsWith(it) } ?: return fileName
    return fileName.dropLast(suffix.length)
}

internal fun stripPgpSuffix(fileName: String): String {
    val lower = fileName.lowercase()
    return when {
        lower.endsWith(".pgp") -> fileName.dropLast(4)
        lower.endsWith(".gpg") -> fileName.dropLast(4)
        lower.endsWith(".asc") -> fileName.dropLast(4)
        else -> "$fileName.entschluesselt"
    }
}

internal fun safeFileName(raw: String, fallback: String): String {
    val base = raw.substringAfterLast('/').substringAfterLast('\\')
        .replace("\u0000", "")
        .trim()
    return base.ifBlank { fallback }.take(120)
}

internal fun mimeTypeFor(fileName: String): String = when {
    fileName.endsWith(".txt", ignoreCase = true) -> "text/plain"
    fileName.endsWith(".md", ignoreCase = true) -> "text/markdown"
    fileName.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
    fileName.endsWith(".zip", ignoreCase = true) -> "application/zip"
    fileName.endsWith(".7z", ignoreCase = true) -> "application/x-7z-compressed"
    fileName.endsWith(".png", ignoreCase = true) -> "image/png"
    fileName.endsWith(".jpg", ignoreCase = true) ||
        fileName.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
    else -> "application/octet-stream"
}
