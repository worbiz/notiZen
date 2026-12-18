package de.notizen.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.notizen.core.crypto.CryptoDefaults
import de.notizen.core.crypto.FileVaultService
import de.notizen.core.crypto.VaultCreateOptions
import de.notizen.core.crypto.VaultSession
import de.notizen.core.crypto.pgp.BouncyCastlePgpEngine
import de.notizen.core.crypto.pgp.GeneratedPgpKey
import de.notizen.core.crypto.pgp.PgpAlgorithm
import de.notizen.core.crypto.pgp.PgpEngine
import de.notizen.core.crypto.pgp.PgpKeySpec
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import de.notizen.core.model.SignatureStatus
import de.notizen.core.model.TrustLevel
import de.notizen.db.NotizenDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

class PgpKeyRepositoryTest {

    @Test
    fun generatedKeyIsStoredWithPublicAndSecretPart() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))

            assertEquals(40, info.fingerprint.length)
            assertEquals(listOf(IDENTITY), info.userIds)
            assertTrue(info.isSecret)

            val public = ok(harness.repository.publicArmor(info.fingerprint))
            val secret = ok(harness.repository.secretArmor(info.fingerprint))
            assertTrue(public.startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----"))
            assertTrue(secret.startsWith("-----BEGIN PGP PRIVATE KEY BLOCK-----"))

            val listed = ok(harness.repository.list())
            assertEquals(listOf(info), listed)
        }
    }

    @Test
    fun secretArmorIsEncryptedAtRest() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))

            val row = harness.database.keysQueries
                .selectByFingerprint(info.fingerprint)
                .executeAsOne()
            assertEquals(1L, row.secret_revision)
            assertEquals(CryptoDefaults.GCM_NONCE_BYTES, row.secret_nonce!!.size)
            assertFalse(
                row.secret_ciphertext!!.decodeToString().contains("PRIVATE KEY"),
                "secret armor must not be stored in plaintext",
            )
            assertFalse(row.public_key_armor.contains("PRIVATE KEY"))
        }
    }

    @Test
    fun importedPublicKeyHasNoSecretPart() {
        withHarness { harness ->
            val generated = harness.generateOutside("Import <import@example.org>")

            val info = ok(harness.repository.importPublic(generated.publicArmor))

            assertFalse(info.isSecret)
            assertEquals(AppError.InvalidParameter("secretKey"), error(harness.repository.secretArmor(info.fingerprint)))
        }
    }

    @Test
    fun importedSecretKeyCanBeUsed() {
        withHarness { harness ->
            val generated = harness.generateOutside("Import <secret@example.org>")

            val info = ok(harness.repository.importSecret(generated.secretArmor))
            assertTrue(info.isSecret)
            assertFalse(
                ok(harness.repository.publicArmor(info.fingerprint)).contains("PRIVATE KEY"),
            )

            val ciphertext = ok(
                harness.repository.encryptText(listOf(info.fingerprint), "Import-Test"),
            )
            val decrypted = ok(
                harness.repository.decryptText(info.fingerprint, TEST_PASSPHRASE, ciphertext),
            )
            assertEquals("Import-Test", decrypted.plaintext.toString(Charsets.UTF_8))
        }
    }

    @Test
    fun reimportingSecretKeyBumpsRevision() {
        withHarness { harness ->
            val generated = harness.generateOutside("Reimport <reimport@example.org>")
            val info = ok(harness.repository.importSecret(generated.secretArmor))
            ok(harness.repository.importSecret(generated.secretArmor))

            val row = harness.database.keysQueries
                .selectByFingerprint(info.fingerprint)
                .executeAsOne()
            assertEquals(2L, row.secret_revision)

            val ciphertext = ok(harness.repository.encryptText(listOf(info.fingerprint), "Hallo"))
            val decrypted = ok(harness.repository.decryptText(info.fingerprint, TEST_PASSPHRASE, ciphertext))
            assertEquals("Hallo", decrypted.plaintext.toString(Charsets.UTF_8))
        }
    }

    @Test
    fun reimportingPublicKeyDoesNotDowngradeSecretKey() {
        withHarness { harness ->
            val generated = harness.generateOutside("Both <both@example.org>")
            val secret = ok(harness.repository.importSecret(generated.secretArmor))
            val again = ok(harness.repository.importPublic(generated.publicArmor))

            assertTrue(again.isSecret)
            assertEquals(secret.fingerprint, again.fingerprint)
            assertTrue(ok(harness.repository.secretArmor(again.fingerprint)).isNotEmpty())
        }
    }

    @Test
    fun trustSurvivesReloadAndIsUsedForVerification() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))
            val signature = ok(
                harness.repository.signText(info.fingerprint, TEST_PASSPHRASE, "Vertrauen"),
            )

            ok(harness.repository.setTrust(info.fingerprint, TrustLevel.TRUSTED))

            val verification = ok(
                harness.repository.verifyText(info.fingerprint, "Vertrauen", signature),
            )
            assertEquals(SignatureStatus.VALID, verification.status)
            assertEquals(TrustLevel.TRUSTED, verification.trust)
            assertEquals(TrustLevel.TRUSTED, ok(harness.repository.find(info.fingerprint)).trust)
        }
    }

    @Test
    fun textEncryptionRoundTripThroughRepository() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))
            val plaintext = "Geheim: äöü ß"

            val ciphertext = ok(harness.repository.encryptText(listOf(info.fingerprint), plaintext))
            val decrypted = ok(harness.repository.decryptText(info.fingerprint, TEST_PASSPHRASE, ciphertext))

            assertEquals(plaintext, decrypted.plaintext.toString(Charsets.UTF_8))
            assertTrue(decrypted.signerKeyId == null)
        }
    }

    @Test
    fun wrongPassphraseIsPropagated() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))
            val ciphertext = ok(harness.repository.encryptText(listOf(info.fingerprint), "Hallo"))

            assertEquals(
                AppError.WrongPassphrase,
                error(harness.repository.decryptText(info.fingerprint, "falsch falsch".toCharArray(), ciphertext)),
            )
        }
    }

    @Test
    fun emptyRecipientListIsRejected() {
        withHarness { harness ->
            assertEquals(AppError.NoRecipients, error(harness.repository.encryptText(emptyList(), "Hallo")))
        }
    }

    @Test
    fun unknownFingerprintIsReported() {
        withHarness { harness ->
            assertIs<AppError.KeyNotFound>(error(harness.repository.publicArmor("00")))
            assertIs<AppError.KeyNotFound>(error(harness.repository.publicArmor("00")))
            assertEquals(
                AppError.KeyNotFound("AB"),
                error(harness.repository.publicArmor("ab")),
            )
        }
    }

    @Test
    fun deleteRemovesKey() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))

            ok(harness.repository.delete(info.fingerprint))

            assertTrue(ok(harness.repository.list()).isEmpty())
            assertIs<AppError.KeyNotFound>(error(harness.repository.find(info.fingerprint)))
        }
    }

    @Test
    fun lockedSessionBlocksSecretUsageButNotListing() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))
            val ciphertext = ok(harness.repository.encryptText(listOf(info.fingerprint), "Hallo"))
            harness.session.close()

            assertEquals(1, ok(harness.repository.list()).size)
            assertEquals(
                AppError.VaultLocked,
                error(harness.repository.decryptText(info.fingerprint, TEST_PASSPHRASE, ciphertext)),
            )
            assertEquals(
                AppError.VaultLocked,
                error(harness.repository.signText(info.fingerprint, TEST_PASSPHRASE, "Test")),
            )
        }
    }

    @Test
    fun shortPassphraseIsRejectedOnGeneration() {
        withHarness { harness ->
            val spec = PgpKeySpec(IDENTITY, PgpAlgorithm.ECDSA_P256, "kurz".toCharArray())
            assertEquals(
                AppError.PasswordTooShort(CryptoDefaults.PGP_MIN_PASSPHRASE_LENGTH),
                error(harness.repository.generate(spec)),
            )
        }
    }

    @Test
    fun userIdsWithCommasAndUmlautsSurviveStorage() {
        withHarness { harness ->
            val identity = "Test, Ärger <komma@example.org>"
            val info = ok(
                harness.repository.generate(
                    PgpKeySpec(identity, PgpAlgorithm.ECDSA_P256, TEST_PASSPHRASE),
                ),
            )
            assertEquals(listOf(identity), ok(harness.repository.find(info.fingerprint)).userIds)
        }
    }

    @Test
    fun binaryRoundTripThroughRepositoryLevelEngine() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))
            val payload = ByteArray(1024) { it.toByte() }
            val publicArmor = ok(harness.repository.publicArmor(info.fingerprint))
            val secretArmor = ok(harness.repository.secretArmor(info.fingerprint))

            val encrypted = ok(harness.engine.encryptBytes(listOf(publicArmor), payload))
            val decrypted = ok(harness.engine.decryptBytes(secretArmor, TEST_PASSPHRASE, encrypted))

            assertContentEquals(payload, decrypted.plaintext)
        }
    }

    @Test
    fun binaryRoundTripThroughRepositoryKeepsFileName() {
        withHarness { harness ->
            val info = ok(harness.repository.generate(ecdsaSpec()))
            val payload = ByteArray(1024) { it.toByte() }

            val encrypted = ok(
                harness.repository.encryptBytes(
                    listOf(info.fingerprint),
                    payload,
                    "notizen.zip.pgp",
                ),
            )
            val decrypted = ok(
                harness.repository.decryptBytes(info.fingerprint, TEST_PASSPHRASE, encrypted),
            )

            assertContentEquals(payload, decrypted.plaintext)
            assertEquals("notizen.zip.pgp", decrypted.fileName)
        }
    }

    private fun ecdsaSpec(): PgpKeySpec =
        PgpKeySpec(IDENTITY, PgpAlgorithm.ECDSA_P256, TEST_PASSPHRASE)

    private fun withHarness(block: (Harness) -> Unit) {
        val directory = Files.createTempDirectory("notizen-keys-test-")
        val service = FileVaultService(directory.resolve("vault"))
        val session = ok(
            service.create(
                TEST_PASSWORD.copyOf(),
                VaultCreateOptions(CryptoDefaults.PBKDF2_MIN_ITERATIONS),
            ),
        )
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        NotizenDatabase.Schema.create(driver)
        try {
            Harness(session, NotizenDatabase(driver), driver).use(block)
        } finally {
            deleteRecursively(directory)
        }
    }

    private class Harness(
        val session: VaultSession,
        val database: NotizenDatabase,
        private val driver: JdbcSqliteDriver,
    ) : AutoCloseable {
        val engine: PgpEngine = BouncyCastlePgpEngine()

        val repository = PgpKeyRepository(
            database = database,
            session = session,
            engine = engine,
            clock = { 5_000L },
        )

        fun generateOutside(identity: String): GeneratedPgpKey =
            ok(engine.generateKey(PgpKeySpec(identity, PgpAlgorithm.ECDSA_P256, TEST_PASSPHRASE)))

        override fun close() {
            session.close()
            driver.close()
        }
    }
}

private val TEST_PASSWORD = "correct horse battery staple".toCharArray()
private val TEST_PASSPHRASE = "streng geheim 123".toCharArray()
private const val IDENTITY = "Test Schlüssel <test@example.org>"

private fun deleteRecursively(directory: Path) {
    if (!Files.exists(directory)) return
    Files.walk(directory).use { paths ->
        paths.sorted(Comparator.reverseOrder<Path>())
            .forEach { Files.deleteIfExists(it) }
    }
}

private fun <T> ok(outcome: Outcome<T>): T = when (outcome) {
    is Outcome.Ok -> outcome.value
    is Outcome.Err -> fail("Expected Ok but got ${outcome.error}")
}

private fun error(outcome: Outcome<*>): AppError = when (outcome) {
    is Outcome.Err -> outcome.error
    is Outcome.Ok -> fail("Expected Err but got Ok")
}
