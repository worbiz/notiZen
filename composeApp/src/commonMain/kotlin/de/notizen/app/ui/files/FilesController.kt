package de.notizen.app.ui.files

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.notizen.app.platform.DocumentAccess
import de.notizen.app.platform.IncomingFile
import de.notizen.app.platform.OutgoingFile
import de.notizen.core.archive.ArchiveEntryInfo
import de.notizen.core.archive.ArchiveFormat
import de.notizen.core.archive.ArchiveInputFile
import de.notizen.core.archive.ArchiveService
import de.notizen.core.data.PgpKeyRepository
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * File, folder and archive workflows. All cryptography and archive parsing
 * happens on [Dispatchers.Default]; only the platform pickers run on the UI
 * thread through [DocumentAccess].
 */
class FilesController(
    private val keys: PgpKeyRepository,
    private val archive: ArchiveService,
    private val documents: DocumentAccess,
    private val scope: CoroutineScope,
    private val onNotice: (String) -> Unit,
) {
    var pickedFiles by mutableStateOf<List<IncomingFile>>(emptyList())
        private set
    var pickedFolderName by mutableStateOf<String?>(null)
        private set
    var recipients by mutableStateOf<Set<String>>(emptySet())
        private set
    var busy by mutableStateOf(false)
        private set

    var encryptedFile by mutableStateOf<IncomingFile?>(null)
        private set

    var archiveName by mutableStateOf<String?>(null)
        private set
    var archiveFormat by mutableStateOf<ArchiveFormat?>(null)
        private set
    var archiveEntries by mutableStateOf<List<ArchiveEntryInfo>>(emptyList())
        private set
    var archiveSkipped by mutableStateOf(0)
        private set

    private var archiveBytes: ByteArray? = null

    fun toggleRecipient(fingerprint: String, selected: Boolean) {
        recipients = if (selected) recipients + fingerprint else recipients - fingerprint
    }

    fun pickFiles() {
        if (busy) return
        busy = true
        scope.launch {
            when (val result = documents.pickFiles(multiple = true)) {
                is Outcome.Ok -> {
                    if (result.value.isEmpty()) {
                        onNotice("Keine Dateien ausgewählt.")
                    } else {
                        pickedFiles = result.value
                        pickedFolderName = null
                    }
                }

                is Outcome.Err -> report(result.error)
            }
            busy = false
        }
    }

    fun pickFolder() {
        if (busy) return
        busy = true
        scope.launch {
            when (val result = documents.pickFolder()) {
                is Outcome.Ok -> {
                    if (result.value.isEmpty()) {
                        onNotice("Der Ordner enthält keine Dateien.")
                    } else {
                        pickedFiles = result.value
                        pickedFolderName = result.value.firstOrNull()
                            ?.relativePath
                            ?.substringBefore('/')
                            ?.takeIf { it.isNotBlank() }
                    }
                }

                is Outcome.Err -> report(result.error)
            }
            busy = false
        }
    }

    fun clearSelection() {
        pickedFiles = emptyList()
        pickedFolderName = null
        recipients = emptySet()
    }

    /**
     * Encrypts the selection. Folders and multiple files are first packed into
     * a ZIP; a single file is encrypted directly. The original file name is
     * stored in the OpenPGP literal-data packet.
     */
    fun encrypt(asArchive: Boolean) {
        val files = pickedFiles
        val recipientsSnapshot = recipients.toList()
        if (files.isEmpty()) {
            onNotice("Bitte zuerst Dateien oder einen Ordner auswählen.")
            return
        }
        if (recipientsSnapshot.isEmpty()) {
            onNotice("Bitte mindestens einen Empfänger wählen.")
            return
        }
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                encryptSelection(files, pickedFolderName, recipientsSnapshot, asArchive)
            }
            when (result) {
                is Outcome.Ok -> saveEncrypted(result.value)
                is Outcome.Err -> report(result.error)
            }
            busy = false
        }
    }

    fun pickEncryptedFile() {
        if (busy) return
        busy = true
        scope.launch {
            when (val result = documents.pickFiles(multiple = false)) {
                is Outcome.Ok -> encryptedFile = result.value.firstOrNull()
                is Outcome.Err -> report(result.error)
            }
            busy = false
        }
    }

    fun clearEncryptedFile() {
        encryptedFile = null
    }

    fun decrypt(fingerprint: String, passphrase: String) {
        val file = encryptedFile ?: return
        if (fingerprint.isBlank()) {
            onNotice("Bitte einen privaten Schlüssel wählen.")
            return
        }
        if (passphrase.isEmpty()) {
            onNotice("Bitte die Passphrase eingeben.")
            return
        }
        if (busy) return
        busy = true
        scope.launch {
            val chars = passphrase.toCharArray()
            val result = try {
                withContext(Dispatchers.Default) {
                    keys.decryptBytes(fingerprint, chars, file.bytes)
                }
            } finally {
                chars.fill('\u0000')
            }
            when (result) {
                is Outcome.Ok -> {
                    val name = safeFileName(
                        result.value.fileName ?: stripPgpSuffix(file.name),
                        fallback = "entschluesselt.bin",
                    )
                    when (val saved = documents.saveFile(name, mimeTypeFor(name), result.value.plaintext)) {
                        is Outcome.Ok -> onNotice("Entschlüsselt gespeichert: ${saved.value}")
                        is Outcome.Err -> report(saved.error)
                    }
                    result.value.plaintext.fill(0)
                }

                is Outcome.Err -> report(result.error)
            }
            busy = false
        }
    }

    fun pickArchive() {
        if (busy) return
        busy = true
        scope.launch {
            when (val picked = documents.pickFiles(multiple = false)) {
                is Outcome.Ok -> {
                    val file = picked.value.firstOrNull()
                    if (file == null) {
                        busy = false
                        return@launch
                    }
                    val format = archive.detectFormat(file.name, file.bytes)
                    if (format == null) {
                        onNotice("Archivformat nicht erkannt: ${file.name}")
                        busy = false
                        return@launch
                    }
                    when (
                        val listed = withContext(Dispatchers.Default) {
                            archive.list(file.bytes, format, file.name)
                        }
                    ) {
                        is Outcome.Ok -> {
                            archiveBytes = file.bytes
                            archiveName = file.name
                            archiveFormat = format
                            archiveEntries = listed.value
                            archiveSkipped = 0
                        }

                        is Outcome.Err -> report(listed.error)
                    }
                }

                is Outcome.Err -> report(picked.error)
            }
            busy = false
        }
    }

    fun clearArchive() {
        archiveBytes = null
        archiveName = null
        archiveFormat = null
        archiveEntries = emptyList()
        archiveSkipped = 0
    }

    fun extractArchive() {
        val bytes = archiveBytes ?: return
        val format = archiveFormat ?: return
        val name = archiveName ?: "archiv"
        if (busy) return
        busy = true
        scope.launch {
            val extraction = withContext(Dispatchers.Default) {
                archive.extract(bytes, format, name)
            }
            when (extraction) {
                is Outcome.Ok -> {
                    if (extraction.value.files.isEmpty()) {
                        onNotice("Das Archiv enthält keine extrahierbaren Dateien.")
                    } else {
                        val outgoing = extraction.value.files.map {
                            OutgoingFile(it.path, it.bytes)
                        }
                        when (
                            val saved = documents.saveFiles(
                                folderName = archiveBaseName(name),
                                files = outgoing,
                            )
                        ) {
                            is Outcome.Ok -> {
                                archiveSkipped = extraction.value.skippedEntries
                                val skippedText = if (archiveSkipped > 0) {
                                    ", $archiveSkipped unsichere Einträge übersprungen"
                                } else {
                                    ""
                                }
                                onNotice(
                                    "${outgoing.size} Dateien entpackt nach „${saved.value}“" +
                                        skippedText + ".",
                                )
                            }

                            is Outcome.Err -> report(saved.error)
                        }
                    }
                }

                is Outcome.Err -> report(extraction.error)
            }
            busy = false
        }
    }

    // ------------------------------------------------------------- internals

    private fun encryptSelection(
        files: List<IncomingFile>,
        folderName: String?,
        recipients: List<String>,
        asArchive: Boolean,
    ): Outcome<EncryptedOutput> {
        val needsArchive = asArchive || folderName != null || files.size > 1
        val payloadName: String
        val payload: ByteArray
        if (needsArchive) {
            val zipName = if (folderName != null) {
                "${safeFileName(folderName, fallback = "ordner")}.zip"
            } else {
                "notizen-archiv.zip"
            }
            when (
                val zipped = archive.createZip(uniqueArchiveEntries(files))
            ) {
                is Outcome.Ok -> {
                    payload = zipped.value
                    payloadName = zipName
                }

                is Outcome.Err -> return zipped
            }
        } else {
            payload = files.single().bytes
            payloadName = files.single().name
        }

        return when (val encrypted = keys.encryptBytes(recipients, payload, payloadName)) {
            is Outcome.Ok -> Outcome.Ok(EncryptedOutput(encrypted.value, "$payloadName.pgp"))
            is Outcome.Err -> encrypted
        }
    }

    /**
     * Adds a numeric suffix when two picked files share a display name, which
     * can happen on Android when files are selected from different folders.
     */
    private fun uniqueArchiveEntries(files: List<IncomingFile>): List<ArchiveInputFile> {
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

    private suspend fun saveEncrypted(output: EncryptedOutput) {
        when (
            val saved = documents.saveFile(
                defaultName = output.fileName,
                mimeType = "application/pgp-encrypted",
                bytes = output.bytes,
            )
        ) {
            is Outcome.Ok -> {
                onNotice("Verschlüsselt gespeichert: ${saved.value}")
                clearSelection()
            }

            is Outcome.Err -> report(saved.error)
        }
    }

    private fun report(error: AppError) {
        if (error != AppError.Cancelled) onNotice(errorText(error))
    }

    private fun errorText(error: AppError): String = when (error) {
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

    private fun archiveBaseName(fileName: String): String =
        safeFileName(stripArchiveSuffix(fileName), fallback = "archiv")

    private fun stripArchiveSuffix(fileName: String): String {
        val lower = fileName.lowercase()
        val suffixes = listOf(
            ".tar.gz", ".tar.bz2", ".tar.xz", ".tar.lzma", ".tar.7z", ".tar",
            ".zip", ".7z", ".gz", ".bz2", ".xz", ".lzma",
        )
        val suffix = suffixes.firstOrNull { lower.endsWith(it) } ?: return fileName
        return fileName.dropLast(suffix.length)
    }

    private fun stripPgpSuffix(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".pgp") -> fileName.dropLast(4)
            lower.endsWith(".gpg") -> fileName.dropLast(4)
            lower.endsWith(".asc") -> fileName.dropLast(4)
            else -> "$fileName.entschluesselt"
        }
    }

    private fun safeFileName(raw: String, fallback: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace("\u0000", "")
            .trim()
        return base.ifBlank { fallback }.take(120)
    }

    private fun mimeTypeFor(fileName: String): String = when {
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

    private class EncryptedOutput(
        val bytes: ByteArray,
        val fileName: String,
    )
}
