package de.notizen.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import de.notizen.core.archive.CommonsArchiveService
import de.notizen.core.crypto.FileVaultService
import de.notizen.core.crypto.pgp.BouncyCastlePgpEngine
import de.notizen.core.data.NotesRepositoryFactory
import de.notizen.core.data.PgpKeyRepositoryFactory
import de.notizen.core.data.SettingsRepository
import de.notizen.core.data.createDesktopDatabase
import de.notizen.core.export.DefaultNoteExporter
import de.notizen.core.model.Outcome
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.fail

/**
 * End-to-end UI flow: create the vault, create a note, type into title and
 * body, and observe the autosaved note through a second vault session.
 */
@OptIn(ExperimentalTestApi::class)
class AppFlowTest {
    @Test
    fun createVaultWriteNoteAndPersist() {
        val directory = Files.createTempDirectory("notizen-ui-test")
        val database = createDesktopDatabase(directory.resolve("notizen.db"))
        try {
            val vaultService = FileVaultService(directory.resolve("vault"))
            val repositoryFactory = NotesRepositoryFactory(
                database = database.database,
                clock = System::currentTimeMillis,
                newId = { UUID.randomUUID().toString() },
            )
            val settingsRepository = SettingsRepository(database.database)
            val keyRepositoryFactory = PgpKeyRepositoryFactory(
                database = database.database,
                engine = BouncyCastlePgpEngine(),
                clock = System::currentTimeMillis,
            )
            val password = "richtig langes testpasswort"

            runComposeUiTest {
                setContent {
                    App(
                        vaultService = vaultService,
                        repositoryFactory = repositoryFactory,
                        keyRepositoryFactory = keyRepositoryFactory,
                        settingsRepository = settingsRepository,
                        archiveService = CommonsArchiveService(),
                        noteExporter = DefaultNoteExporter(),
                        documentAccess = FakeDocumentAccess(),
                        osKeyStore = FakeOsKeyStore(),
                    )
                }

                onNodeWithText("Vault einrichten").assertExists()
                onNodeWithText("App-Lock-Passwort").performTextInput(password)
                onNodeWithText("Passwort wiederholen").performTextInput(password)
                onNodeWithText("Mir ist bewusst, dass es keine Wiederherstellung des Passworts gibt.")
                    .performClick()
                onNodeWithText("Vault anlegen").assertIsEnabled()
                onNodeWithText("Vault anlegen").performClick()

                waitUntil(timeoutMillis = 30_000) {
                    onAllNodesWithText("Vault wird angelegt…").fetchSemanticsNodes().isNotEmpty() ||
                        onAllNodesWithText("Noch keine Notizen").fetchSemanticsNodes().isNotEmpty()
                }
                waitUntil(timeoutMillis = 30_000) {
                    onAllNodesWithText("Noch keine Notizen").fetchSemanticsNodes().isNotEmpty()
                }

                onNodeWithContentDescription("Neue Notiz").performClick()
                waitUntil(timeoutMillis = 10_000) {
                    onAllNodesWithText("Autosave aktiv").fetchSemanticsNodes().isNotEmpty()
                }

                onNode(hasSetTextAction() and hasText("Ohne Titel"))
                    .performTextInput("Einkaufsliste")
                onNode(hasSetTextAction() and hasText("Schreibe in Markdown…"))
                    .performTextInput("# Liste\n- Milch\n- Brot")

                val session = when (val result = vaultService.unlock(password.toCharArray())) {
                    is Outcome.Ok -> result.value
                    is Outcome.Err -> fail("Vault konnte im Test nicht entsperrt werden: ${result.error}")
                }
                try {
                    val repository = repositoryFactory.create(session)
                    waitUntil(timeoutMillis = 15_000) {
                        val loaded = runBlocking { repository.list() }
                        loaded is Outcome.Ok && loaded.value.any { note ->
                            note.title == "Einkaufsliste" && note.markdown.contains("Milch")
                        }
                    }
                } finally {
                    session.close()
                }
            }
        } finally {
            database.close()
            directory.toFile().deleteRecursively()
        }
    }
}
