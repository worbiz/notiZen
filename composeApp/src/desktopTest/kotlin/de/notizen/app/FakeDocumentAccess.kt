package de.notizen.app

import de.notizen.app.platform.DocumentAccess
import de.notizen.app.platform.IncomingFile
import de.notizen.app.platform.OutgoingFile
import de.notizen.core.model.Outcome

/** In-memory document access for UI tests; no native dialogs are opened. */
class FakeDocumentAccess : DocumentAccess {
    var filesResult: Outcome<List<IncomingFile>> = Outcome.Ok(emptyList())
    var folderResult: Outcome<List<IncomingFile>> = Outcome.Ok(emptyList())

    val savedFiles = mutableListOf<SavedFile>()
    val savedFolders = mutableListOf<SavedFolder>()

    override suspend fun pickFiles(multiple: Boolean): Outcome<List<IncomingFile>> = filesResult

    override suspend fun pickFolder(): Outcome<List<IncomingFile>> = folderResult

    override suspend fun saveFile(
        defaultName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Outcome<String> {
        savedFiles += SavedFile(defaultName, mimeType, bytes.copyOf())
        return Outcome.Ok(defaultName)
    }

    override suspend fun saveFiles(
        folderName: String,
        files: List<OutgoingFile>,
    ): Outcome<String> {
        savedFolders += SavedFolder(
            folderName,
            files.map { OutgoingFile(it.relativePath, it.bytes.copyOf()) },
        )
        return Outcome.Ok(folderName)
    }
}

class SavedFile(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray,
)

class SavedFolder(
    val name: String,
    val files: List<OutgoingFile>,
)
