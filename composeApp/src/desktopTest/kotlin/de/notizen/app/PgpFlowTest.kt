package de.notizen.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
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
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * End-to-end UI flow for OpenPGP: generate a key, encrypt and decrypt text,
 * then sign and verify it. All operations use the real vault, database and
 * Bouncy Castle engine.
 */
@OptIn(ExperimentalTestApi::class)
class PgpFlowTest {

    @Test
    fun generateKeyEncryptDecryptSignAndVerify() {
        val directory = Files.createTempDirectory("notizen-pgp-ui-test")
        val database = createDesktopDatabase(directory.resolve("notizen.db"))
        val password = "richtig langes testpasswort"
        val passphrase = "sehr geheime passphrase"
        val identity = "Anna Beispiel <anna@example.org>"
        val plaintext = "Vertraulicher Text mit Umlauten: äöü ß"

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
                        documentAccess = FakeDocumentAccess(),
                        osKeyStore = FakeOsKeyStore(),
                    )
                }

                unlock(password)
                openKeys()
                generateKey(identity, passphrase)
                encryptText(identity, plaintext)
                decryptText(passphrase)
                signAndVerify(plaintext)
            }
        } finally {
            database.close()
            directory.toFile().deleteRecursively()
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.unlock(password: String) {
        onNodeWithText("Vault entsperren").assertExists()
        onNodeWithText("App-Lock-Passwort").performTextInput(password)
        onNodeWithText("Entsperren").performClick()
        waitUntil(timeoutMillis = 60_000) {
            onAllNodesWithText("Noch keine Notizen").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.openKeys() {
        onNodeWithText("Schlüssel").performClick()
        waitUntil(timeoutMillis = 15_000) {
            onAllNodesWithText("Noch kein Schlüssel").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Schlüssel erzeugen").performClick()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.generateKey(
        identity: String,
        passphrase: String,
    ) {
        onNodeWithText("Name und E-Mail").performTextInput(identity)
        onNodeWithText("RSA 4096").performClick()
        onNodeWithText("ECDSA P-256 + ECDH").performClick()
        onNodeWithText("Passphrase").performTextInput(passphrase)
        onNodeWithText("Passphrase wiederholen").performTextInput(passphrase)
        onNodeWithText("Erzeugen").performClick()

        waitUntil(timeoutMillis = 60_000) {
            onAllNodesWithText("1 Schlüssel im Vault").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText(identity).assertExists()

        onNodeWithText("Krypto").performClick()
        waitUntil(timeoutMillis = 15_000) {
            onAllNodesWithText("Klartext").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.encryptText(
        identity: String,
        plaintext: String,
    ) {
        onNodeWithTag("encrypt-recipient-button").performClick()
        onNodeWithTag("encrypt-recipient-option-0").performClick()
        onNode(hasSetTextAction() and hasText("Klartext")).performTextInput(plaintext)
        onNodeWithTag("encrypt-action").performClick()

        waitUntil(timeoutMillis = 30_000) {
            onAllNodesWithText("Verschlüsselte Nachricht (Armor)").fetchSemanticsNodes().isNotEmpty()
        }
        val armored = fieldValue("Verschlüsselte Nachricht (Armor)")
        assertTrue(
            armored.startsWith("-----BEGIN PGP MESSAGE-----"),
            "Unexpected armor output: ${armored.take(60)}",
        )

        ciphertext = armored
    }

    private fun androidx.compose.ui.test.ComposeUiTest.decryptText(passphrase: String) {
        onNodeWithTag("crypto-tab-1").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText("Eigener privater Schlüssel").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag("decrypt-key-button").performClick()
        onNodeWithTag("decrypt-key-option-0").performClick()
        onNodeWithText("Passphrase des Schlüssels").performTextInput(passphrase)
        onNodeWithText("Verschlüsselte Nachricht").performTextInput(ciphertext)
        onNodeWithTag("decrypt-action").performClick()

        waitUntil(timeoutMillis = 30_000) {
            onAllNodesWithText("Klartext").fetchSemanticsNodes().isNotEmpty()
        }
        val decrypted = fieldValue("Klartext")
        assertTrue(decrypted.contains("Vertraulicher Text"), "Unexpected plaintext: $decrypted")
    }

    private fun androidx.compose.ui.test.ComposeUiTest.signAndVerify(plaintext: String) {
        onNodeWithTag("crypto-tab-2").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText("Signaturschlüssel").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag("sign-key-button").performClick()
        onNodeWithTag("sign-key-option-0").performClick()
        onNodeWithText("Passphrase des Schlüssels").performTextInput("sehr geheime passphrase")
        onNode(hasSetTextAction() and hasText("Text")).performTextInput(plaintext)
        onNodeWithTag("sign-action").performClick()

        waitUntil(timeoutMillis = 30_000) {
            onAllNodesWithText("Abgetrennte Signatur (SHA-256)").fetchSemanticsNodes().isNotEmpty()
        }
        val signature = fieldValue("Abgetrennte Signatur (SHA-256)")
        assertTrue(signature.startsWith("-----BEGIN PGP SIGNATURE-----"))

        onNodeWithTag("crypto-tab-3").performClick()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText("Originaltext").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag("verify-key-button").performClick()
        onNodeWithTag("verify-key-option-0").performClick()
        onNode(hasSetTextAction() and hasText("Originaltext")).performTextInput(plaintext)
        onNode(hasSetTextAction() and hasText("Signatur")).performTextInput(signature)
        onNodeWithTag("verify-action").performClick()

        waitUntil(timeoutMillis = 30_000) {
            onAllNodesWithText("Signatur gültig").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.fieldValue(label: String): String {
        val node = onNodeWithText(label).fetchSemanticsNode()
        return node.config[SemanticsProperties.EditableText].text
    }

    private var ciphertext: String = ""
}
