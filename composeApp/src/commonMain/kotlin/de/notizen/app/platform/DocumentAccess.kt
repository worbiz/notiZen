package de.notizen.app.platform

import de.notizen.core.model.Outcome

/** A file selected by the user, already read into memory within the limits. */
class IncomingFile(
    val name: String,
    val relativePath: String,
    val bytes: ByteArray,
)

/** A file to write below a user-selected directory. */
class OutgoingFile(
    val relativePath: String,
    val bytes: ByteArray,
)

/**
 * Platform file access. Desktop uses native file dialogs, Android uses the
 * Storage Access Framework. Implementations must never request broad storage
 * permissions and must not keep handles after the operation finishes.
 */
interface DocumentAccess {
    /**
     * Lets the user choose files. [multiple] selects one or many. Returns
     * [de.notizen.core.model.AppError.Cancelled] when the dialog is dismissed.
     */
    suspend fun pickFiles(multiple: Boolean = false): Outcome<List<IncomingFile>>

    /**
     * Lets the user choose a folder. All regular files below it are returned
     * with paths relative to the folder's parent (including the folder name).
     */
    suspend fun pickFolder(): Outcome<List<IncomingFile>>

    /** Lets the user choose a destination and writes one file there. */
    suspend fun saveFile(
        defaultName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Outcome<String>

    /**
     * Lets the user choose a parent directory, creates [folderName] below it
     * and writes all files. Existing directories are never merged.
     */
    suspend fun saveFiles(
        folderName: String,
        files: List<OutgoingFile>,
    ): Outcome<String>
}

/** Shared limits for files crossing the platform boundary. */
object DocumentLimits {
    const val MAX_FILES = 2_000
    const val MAX_FILE_BYTES = 64L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 256L * 1024 * 1024
}
