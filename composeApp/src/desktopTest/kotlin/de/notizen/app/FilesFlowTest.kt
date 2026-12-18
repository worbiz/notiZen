package de.notizen.app

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import de.notizen.app.platform.IncomingFile
import de.notizen.core.archive.ArchiveInputFile
import de.notizen.core.archive.CommonsArchiveService
import de.notizen.core.crypto.FileVaultService
import de.notizen.core.crypto.pgp.BouncyCastlePgpEngine
import de.notizen.core.data.DatabaseHandle
import de.notizen.core.data.NotesRepositoryFactory
import de.notizen.core.data.PgpKeyRepositoryFactory
import de.notizen.core.data.SettingsRepository
import de.notizen.core.data.createDesktopDatabase
import de.notizen.core.export.DefaultNoteExporter
import de.notizen.core.model.Outcome
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * UI flows for note export, OpenPGP file encryption/decryption and archive
 * extraction. The platform picker is replaced by [FakeDocumentAccess]; all
 * other components are real.
 */
@OptIn(ExperimentalTestApi::class)
class FilesFlowTest {

    @Test
    fun exportNoteAsDocx() {
        val documents = FakeDocumentAccess()
        withApp(documents) {
            createNote(
                title = "Reisebericht",
                body = "Inhalt für den Export äöü",
            )
            onNodeWithTag("note-export-action").performClick()
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText("Notiz exportieren").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("export-format-DOCX").performClick()

            waitUntil(timeoutMillis = 30_000) { documents.savedFiles.isNotEmpty() }
            val saved = documents.savedFiles.single()
            assertEquals("Reisebericht.docx", saved.name)
            assertEquals(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                saved.mimeType,
            )
            val entries = unzip(saved.bytes)
            val body = entries.getValue("word/document.xml").decodeToString()
            assertTrue(body.contains("Reisebericht"), body)
            assertTrue(body.contains("Inhalt für den Export äöü"), body)
        }
    }

    @Test
    fun encryptAndDecryptFile() {
        val documents = FakeDocumentAccess()
        val passphrase = "sehr geheime passphrase"
        val identity = "Anna Beispiel <anna@example.org>"
        val content = "Geheimer Dateiinhalt äöü ß"

        withApp(documents) {
            generateKey(identity, passphrase)
            onNodeWithText("Dateien").performClick()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("Dateien & Archive").fetchSemanticsNodes().isNotEmpty()
            }

            documents.filesResult = Outcome.Ok(
                listOf(
                    IncomingFile(
                        name = "bericht.txt",
                        relativePath = "bericht.txt",
                        bytes = content.encodeToByteArray(),
                    ),
                ),
            )
            onNodeWithTag("pick-files-action").performClick()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("bericht.txt").fetchSemanticsNodes().isNotEmpty()
            }

            onNodeWithTag("files-recipient-button").performClick()
            onNodeWithTag("files-recipient-option-0").performClick()
            onNodeWithTag("encrypt-files-action").performClick()
            waitUntil(timeoutMillis = 60_000) { documents.savedFiles.isNotEmpty() }

            val encrypted = documents.savedFiles.single()
            assertEquals("bericht.txt.pgp", encrypted.name)
            assertTrue(encrypted.bytes.isNotEmpty())
            assertTrue(encrypted.bytes[0] != '-'.code.toByte())

            documents.filesResult = Outcome.Ok(
                listOf(
                    IncomingFile(
                        name = "bericht.txt.pgp",
                        relativePath = "bericht.txt.pgp",
                        bytes = encrypted.bytes,
                    ),
                ),
            )
            onNodeWithTag("files-tab-1").performClick()
            onNodeWithTag("pick-encrypted-action").performClick()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("bericht.txt.pgp").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("decrypt-file-key-button").performClick()
            onNodeWithTag("decrypt-file-key-option-0").performClick()
            onNodeWithText("Passphrase des Schlüssels").performTextInput(passphrase)
            onNodeWithTag("decrypt-file-action").performClick()

            waitUntil(timeoutMillis = 60_000) { documents.savedFiles.size >= 2 }
            val decrypted = documents.savedFiles.last()
            assertEquals("bericht.txt", decrypted.name)
            assertContentEquals(content.encodeToByteArray(), decrypted.bytes)
        }
    }

    @Test
    fun archiveListsAndExtractsSafely() {
        val documents = FakeDocumentAccess()
        val service = CommonsArchiveService()

        val zip = when (
            val result = service.createZip(
                listOf(
                    ArchiveInputFile("ordner/a.txt", "Inhalt A".encodeToByteArray()),
                    ArchiveInputFile("b.txt", "Inhalt B".encodeToByteArray()),
                ),
            )
        ) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> fail("ZIP konnte nicht erstellt werden: ${result.error}")
        }

        withApp(documents) {
            onNodeWithText("Dateien").performClick()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("Dateien & Archive").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("files-tab-2").performClick()

            documents.filesResult = Outcome.Ok(
                listOf(IncomingFile("test.zip", "test.zip", zip)),
            )
            onNodeWithTag("pick-archive-action").performClick()
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithText("ordner/a.txt").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("extract-archive-action").performClick()

            waitUntil(timeoutMillis = 30_000) { documents.savedFolders.isNotEmpty() }
            val saved = documents.savedFolders.single()
            assertEquals("test", saved.name)
            assertEquals(2, saved.files.size)
            assertEquals("ordner/a.txt", saved.files[0].relativePath)
            assertEquals("Inhalt A", saved.files[0].bytes.decodeToString())
            assertEquals("b.txt", saved.files[1].relativePath)
            assertEquals("Inhalt B", saved.files[1].bytes.decodeToString())
        }
    }

    // ------------------------------------------------------------- harness

    private fun withApp(
        documents: FakeDocumentAccess,
        password: String = "richtig langes testpasswort",
        block: ComposeUiTest.() -> Unit,
    ) {
        val directory = Files.createTempDirectory("notizen-files-ui-test")
        val database: DatabaseHandle = createDesktopDatabase(directory.resolve("notizen.db"))
        try {
            val vaultService = FileVaultService(directory.resolve("vault"))
            val session = when (val result = vaultService.create(password.toCharArray())) {
                is Outcome.Ok -> result.value
                is Outcome.Err -> fail("Vault konnte nicht angelegt werden: ${result.error}")
            }
            session.close()

            val repositoryFactory = NotesRepositoryFactory(
                database = database.database,
                clock = System::currentTimeMillis,
                newId = { UUID.randomUUID().toString() },
            )
            val keyRepositoryFactory = PgpKeyRepositoryFactory(
                database = database.database,
                engine = BouncyCastlePgpEngine(),
                clock = System::currentTimeMillis,
            )
            val settingsRepository = SettingsRepository(database.database)

            runComposeUiTest {
                setContent {
                    App(
                        vaultService = vaultService,
                        repositoryFactory = repositoryFactory,
                        keyRepositoryFactory = keyRepositoryFactory,
                        settingsRepository = settingsRepository,
                        archiveService = CommonsArchiveService(),
                        noteExporter = DefaultNoteExporter(),
                        documentAccess = documents,
                        osKeyStore = FakeOsKeyStore(),
                    )
                }
                unlock(password)
                block()
            }
        } finally {
            database.close()
            deleteRecursively(directory)
        }
    }

    private fun ComposeUiTest.unlock(password: String) {
        onNodeWithText("Vault entsperren").assertExists()
        onNodeWithText("App-Lock-Passwort").performTextInput(password)
        onNodeWithText("Entsperren").performClick()
        waitUntil(timeoutMillis = 60_000) {
            onAllNodesWithText("Noch keine Notizen").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeUiTest.createNote(title: String, body: String) {
        onNodeWithContentDescription("Neue Notiz").performClick()
        waitUntil(timeoutMillis = 15_000) {
            onAllNodesWithText("Autosave aktiv").fetchSemanticsNodes().isNotEmpty()
        }
        onNode(hasSetTextAction() and hasText("Ohne Titel")).performTextInput(title)
        onNode(hasSetTextAction() and hasText("Schreibe in Markdown…"))
            .performTextInput(body)
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeUiTest.generateKey(identity: String, passphrase: String) {
        onNodeWithText("Schlüssel").performClick()
        waitUntil(timeoutMillis = 15_000) {
            onAllNodesWithText("Noch kein Schlüssel").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Schlüssel erzeugen").performClick()
        onNodeWithText("Name und E-Mail").performTextInput(identity)
        onNodeWithText("RSA 4096").performClick()
        onNodeWithText("ECDSA P-256 + ECDH").performClick()
        onNodeWithText("Passphrase").performTextInput(passphrase)
        onNodeWithText("Passphrase wiederholen").performTextInput(passphrase)
        onNodeWithText("Erzeugen").performClick()
        waitUntil(timeoutMillis = 60_000) {
            onAllNodesWithText("1 Schlüssel im Vault").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        return entries
    }

    private fun deleteRecursively(directory: Path) {
        Files.walk(directory).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
        }
    }
}
