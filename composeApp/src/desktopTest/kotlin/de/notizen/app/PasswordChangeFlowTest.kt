package de.notizen.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.ComposeUiTest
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
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.fail

/**
 * UI flow for changing the vault password and verifying that the new password
 * is required afterwards.
 */
@OptIn(ExperimentalTestApi::class)
class PasswordChangeFlowTest {

    @Test
    fun changePasswordAndUnlockWithNewPassword() {
        val directory = Files.createTempDirectory("notizen-password-ui-test")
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
            val oldPassword = "richtig langes testpasswort"
            val newPassword = "neues richtig langes passwort"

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

                createVault(oldPassword)
                onNodeWithText("Einstellungen").performClick()
                waitUntil(timeoutMillis = 15_000) {
                    onAllNodesWithText("Einstellungen").fetchSemanticsNodes().isNotEmpty()
                }

                onNodeWithText("Passwort ändern").performScrollTo().performClick()
                waitUntil(timeoutMillis = 10_000) {
                    onAllNodesWithText("Vault-Passwort ändern").fetchSemanticsNodes().isNotEmpty()
                }

                // Mismatched confirmation is rejected without closing the dialog.
                onNodeWithText("Aktuelles Passwort").performTextInput(oldPassword)
                onNodeWithText("Neues Passwort").performTextInput(newPassword)
                onNodeWithText("Neues Passwort wiederholen").performTextInput("falsch")
                onNodeWithText("Ändern").performClick()
                waitUntil(timeoutMillis = 10_000) {
                    onAllNodesWithText("Die neuen Passwörter stimmen nicht überein.").fetchSemanticsNodes().isNotEmpty()
                }

                // Correct confirmation changes the password.
                onNodeWithText("Neues Passwort wiederholen").performTextClearance()
                onNodeWithText("Neues Passwort wiederholen").performTextInput(newPassword)
                onNodeWithText("Ändern").performClick()
                waitUntil(timeoutMillis = 30_000) {
                    onAllNodesWithText("Passwort geändert.").fetchSemanticsNodes().isNotEmpty()
                }

                // Lock and verify that the new password is required.
                onNodeWithText("Jetzt sperren").performScrollTo().performClick()
                waitUntil(timeoutMillis = 30_000) {
                    onAllNodesWithText("Vault entsperren").fetchSemanticsNodes().isNotEmpty()
                }

                onNodeWithText("App-Lock-Passwort").performTextInput(oldPassword)
                onNodeWithText("Entsperren").performClick()
                waitUntil(timeoutMillis = 10_000) {
                    onAllNodesWithText("Falsches Passwort. Bitte versuche es erneut.").fetchSemanticsNodes().isNotEmpty()
                }

                onNodeWithText("App-Lock-Passwort").performTextClearance()
                onNodeWithText("App-Lock-Passwort").performTextInput(newPassword)
                onNodeWithText("Entsperren").performClick()
                waitUntil(timeoutMillis = 30_000) {
                    onAllNodesWithText("Noch keine Notizen").fetchSemanticsNodes().isNotEmpty()
                }
            }
        } finally {
            database.close()
            directory.toFile().deleteRecursively()
        }
    }

    private fun ComposeUiTest.createVault(password: String) {
        onNodeWithText("App-Lock-Passwort").performTextInput(password)
        onNodeWithText("Passwort wiederholen").performTextInput(password)
        onNodeWithText("Mir ist bewusst, dass es keine Wiederherstellung des Passworts gibt.")
            .performClick()
        onNodeWithText("Vault anlegen").assertIsEnabled()
        onNodeWithText("Vault anlegen").performClick()
        waitUntil(timeoutMillis = 30_000) {
            onAllNodesWithText("Noch keine Notizen").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
