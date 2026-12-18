package de.notizen.core.crypto

import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.util.Comparator
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

class VaultServiceTest {
    @Test
    fun createUnlockAndEncryptNotes() {
        withTempVault { _, service ->
            assertFalse(service.exists())
            val session = ok(service.create(password()))
            assertTrue(service.exists())
            assertEquals(VaultFormat.VERSION, session.metadata.formatVersion)
            assertEquals(CryptoDefaults.PBKDF2_ITERATIONS, session.metadata.pbkdf2Iterations)
            assertTrue(session.metadata.createdAtEpochMillis > 0)

            val plaintext = "# Notiz\n\nInhalt äöü".encodeToByteArray()
            val payload = ok(session.encryptNotePayload("note-1", 1, plaintext))
            assertFalse(payload.ciphertext.contentEquals(plaintext))
            assertEquals(CryptoDefaults.GCM_NONCE_BYTES, payload.nonce.size)
            assertEquals(
                plaintext.size + CryptoDefaults.GCM_TAG_BYTES,
                payload.ciphertext.size,
            )
            session.close()

            val reopened = ok(service.unlock(password()))
            assertContentEquals(
                plaintext,
                ok(reopened.decryptNotePayload("note-1", 1, payload)),
            )
            reopened.close()
        }
    }

    @Test
    fun wrongPasswordIsRejected() {
        withTempVault { _, service ->
            ok(service.create(password())).close()

            val result = service.unlock("definitely the wrong password".toCharArray())

            assertEquals(AppError.WrongPassword, error(result))
        }
    }

    @Test
    fun openingMissingVaultFails() {
        withTempVault { _, service ->
            assertEquals(
                AppError.VaultNotInitialized,
                error(service.unlock(password())),
            )
        }
    }

    @Test
    fun creatingTwiceIsRejected() {
        withTempVault { _, service ->
            ok(service.create(password())).close()

            val result = service.create(password())

            assertEquals(AppError.VaultAlreadyExists, error(result))
        }
    }

    @Test
    fun shortPasswordIsRejected() {
        withTempVault { _, service ->
            val result = service.create("short".toCharArray())

            assertEquals(
                AppError.PasswordTooShort(CryptoDefaults.MIN_PASSWORD_LENGTH),
                error(result),
            )
        }
    }

    @Test
    fun invalidKdfParametersAreRejected() {
        withTempVault { _, service ->
            val result = service.create(
                password(),
                VaultCreateOptions(
                    pbkdf2Iterations = CryptoDefaults.PBKDF2_MIN_ITERATIONS - 1,
                ),
            )

            assertEquals(
                AppError.InvalidParameter("pbkdf2Iterations"),
                error(result),
            )
        }
    }

    @Test
    fun tamperedHeaderIsRejected() {
        withTempVault { directory, service ->
            ok(service.create(password())).close()
            val vaultFile = directory.resolve("vault.bin")
            val bytes = Files.readAllBytes(vaultFile)
            val createdAtOffset = VaultFormat.AAD_BYTES - Long.SIZE_BYTES
            bytes[createdAtOffset] = (bytes[createdAtOffset].toInt() xor 0x01).toByte()
            Files.write(vaultFile, bytes)

            val result = service.unlock(password())

            assertEquals(AppError.WrongPassword, error(result))
        }
    }

    @Test
    fun truncatedVaultFileIsRejected() {
        withTempVault { directory, service ->
            ok(service.create(password())).close()
            val vaultFile = directory.resolve("vault.bin")
            val bytes = Files.readAllBytes(vaultFile)
            Files.write(vaultFile, bytes.copyOf(bytes.size - 1))

            val result = service.unlock(password())

            assertEquals(AppError.InvalidVaultFormat, error(result))
        }
    }

    @Test
    fun unsupportedVaultVersionIsRejected() {
        withTempVault { directory, service ->
            ok(service.create(password())).close()
            val vaultFile = directory.resolve("vault.bin")
            val bytes = Files.readAllBytes(vaultFile)
            // The version is the last byte of the big-endian Int at offset 8.
            bytes[11] = 2
            Files.write(vaultFile, bytes)

            val result = service.unlock(password())

            assertEquals(AppError.UnsupportedVaultVersion(2), error(result))
        }
    }

    @Test
    fun noteAadBindsNoteIdAndRevision() {
        withTempVault { _, service ->
            val session = ok(service.create(password()))
            val plaintext = "A".encodeToByteArray()
            val payload = ok(session.encryptNotePayload("note-a", 1, plaintext))

            assertEquals(
                AppError.IntegrityFailure,
                error(session.decryptNotePayload("note-b", 1, payload)),
            )
            assertEquals(
                AppError.IntegrityFailure,
                error(session.decryptNotePayload("note-a", 2, payload)),
            )
            session.close()
        }
    }

    @Test
    fun noteNoncesAreUnique() {
        withTempVault { _, service ->
            val session = ok(service.create(password()))
            val plaintext = "same text".encodeToByteArray()

            val first = ok(session.encryptNotePayload("note-a", 1, plaintext))
            val second = ok(session.encryptNotePayload("note-a", 1, plaintext))

            assertFalse(first.nonce.contentEquals(second.nonce))
            assertFalse(first.ciphertext.contentEquals(second.ciphertext))
            session.close()
        }
    }

    @Test
    fun tamperedCiphertextIsRejected() {
        withTempVault { _, service ->
            val session = ok(service.create(password()))
            val payload = ok(
                session.encryptNotePayload(
                    "note-a",
                    1,
                    "payload".encodeToByteArray(),
                ),
            )
            val ciphertext = payload.ciphertext.copyOf()
            ciphertext[ciphertext.lastIndex] =
                (ciphertext.last().toInt() xor 0x01).toByte()

            val result = session.decryptNotePayload(
                "note-a",
                1,
                EncryptedPayload(payload.nonce, ciphertext),
            )

            assertEquals(AppError.IntegrityFailure, error(result))
            session.close()
        }
    }

    @Test
    fun closedSessionRejectsOperations() {
        withTempVault { _, service ->
            val session = ok(service.create(password()))
            val payload = ok(
                session.encryptNotePayload(
                    "note-a",
                    1,
                    "payload".encodeToByteArray(),
                ),
            )
            session.close()

            assertEquals(
                AppError.VaultLocked,
                error(session.encryptNotePayload("note-a", 1, "x".encodeToByteArray())),
            )
            assertEquals(
                AppError.VaultLocked,
                error(session.decryptNotePayload("note-a", 1, payload)),
            )
        }
    }

    @Test
    fun vaultFileIsPrivateAndFixedSize() {
        withTempVault { directory, service ->
            ok(service.create(password())).close()
            val vaultFile = directory.resolve("vault.bin")

            assertEquals(VaultFormat.MIN_FILE_BYTES.toLong(), Files.size(vaultFile))

            if (Files.getFileAttributeView(vaultFile, PosixFileAttributeView::class.java) != null) {
                assertEquals(
                    "rw-------",
                    PosixFilePermissions.toString(Files.getPosixFilePermissions(vaultFile)),
                )
                assertEquals(
                    "rwx------",
                    PosixFilePermissions.toString(Files.getPosixFilePermissions(directory)),
                )
            }
        }
    }

    @Test
    fun changePasswordRewrapsTheSameVaultKey() {
        withTempVault { directory, service ->
            val oldPassword = password()
            val newPassword = "an even longer replacement password".toCharArray()
            val session = ok(service.create(oldPassword))
            val plaintext = "note survives password rotation".encodeToByteArray()
            val payload = ok(session.encryptNotePayload("note-a", 1, plaintext))
            session.close()

            val vaultFile = directory.resolve("vault.bin")
            val before = Files.readAllBytes(vaultFile)

            ok(service.changePassword(oldPassword, newPassword))

            assertFalse(before.contentEquals(Files.readAllBytes(vaultFile)))
            assertEquals(
                AppError.WrongPassword,
                error(service.unlock(oldPassword)),
            )
            val reopened = ok(service.unlock(newPassword))
            assertContentEquals(
                plaintext,
                ok(reopened.decryptNotePayload("note-a", 1, payload)),
            )
            reopened.close()
        }
    }

    @Test
    fun changePasswordRejectsWrongCurrentPassword() {
        withTempVault { _, service ->
            val oldPassword = password()
            ok(service.create(oldPassword)).close()
            val newPassword = "another sufficiently long password".toCharArray()

            val result = service.changePassword(
                "this is not the current password".toCharArray(),
                newPassword,
            )

            assertEquals(AppError.WrongPassword, error(result))
            ok(service.unlock(oldPassword)).close()
        }
    }

    @Test
    fun changePasswordRejectsShortNewPassword() {
        withTempVault { _, service ->
            val oldPassword = password()
            ok(service.create(oldPassword)).close()

            val result = service.changePassword(oldPassword, "short".toCharArray())

            assertEquals(
                AppError.PasswordTooShort(CryptoDefaults.MIN_PASSWORD_LENGTH),
                error(result),
            )
            ok(service.unlock(oldPassword)).close()
        }
    }

    private fun password(): CharArray = "correct horse battery staple".toCharArray()

    private fun withTempVault(block: (Path, FileVaultService) -> Unit) {
        val directory = Files.createTempDirectory("notizen-vault-test-")
        try {
            block(directory, FileVaultService(directory))
        } finally {
            deleteRecursively(directory)
        }
    }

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
}
