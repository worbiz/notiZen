package de.notizen.core.archive

import de.notizen.core.model.Outcome

/** Metadata of one archive entry. */
data class ArchiveEntryInfo(
    val path: String,
    val isDirectory: Boolean,
    val uncompressedSizeBytes: Long?,
)

/** One file to put into a newly created ZIP archive. */
class ArchiveInputFile(
    val path: String,
    val bytes: ByteArray,
)

/** One safely extracted file. */
class ExtractedArchiveFile(
    val path: String,
    val bytes: ByteArray,
)

/** Result of a safe archive extraction. */
class ArchiveExtraction(
    val files: List<ExtractedArchiveFile>,
    val skippedEntries: Int,
)

/**
 * Hard limits that protect against archive bombs and path traversal. Entries
 * that exceed a limit abort the whole operation with
 * [de.notizen.core.model.AppError.ArchiveLimitExceeded].
 */
data class ArchiveLimits(
    val maxEntries: Int = 10_000,
    val maxTotalBytes: Long = 256L * 1024 * 1024,
    val maxEntryBytes: Long = 64L * 1024 * 1024,
)

/**
 * Local archive reader/writer for the formats in [ArchiveFormat].
 *
 * Implementations are expected to reject absolute paths, `..` segments and
 * symbolic links. Encrypted archives are not supported.
 */
interface ArchiveService {
    fun detectFormat(fileName: String, content: ByteArray? = null): ArchiveFormat?

    fun list(
        input: ByteArray,
        format: ArchiveFormat,
        fileName: String? = null,
        limits: ArchiveLimits = ArchiveLimits(),
    ): Outcome<List<ArchiveEntryInfo>>

    fun extract(
        input: ByteArray,
        format: ArchiveFormat,
        fileName: String? = null,
        limits: ArchiveLimits = ArchiveLimits(),
    ): Outcome<ArchiveExtraction>

    fun createZip(files: List<ArchiveInputFile>): Outcome<ByteArray>
}
