package de.notizen.core.crypto

import de.notizen.core.crypto.internal.AesGcm
import de.notizen.core.crypto.internal.Pbkdf2
import de.notizen.core.crypto.internal.VaultFileCodec
import de.notizen.core.crypto.internal.VaultFileHeader
import de.notizen.core.crypto.internal.VaultFileStore
import de.notizen.core.crypto.internal.VaultFormatException
import de.notizen.core.crypto.internal.VaultKeyDerivation
import de.notizen.core.crypto.internal.VaultSessionImpl
import de.notizen.core.crypto.internal.randomBytes
import de.notizen.core.crypto.internal.wipe
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException

/**
 * File-backed vault for Android and desktop.
 *
 * The vault directory must be app-private. The implementation only stores the
 * salt and AEAD-wrapped vault key on disk; passwords are never persisted.
 */
class FileVaultService(
    directory: Path,
    private val random: SecureRandom = SecureRandom(),
    private val clock: () -> Long = System::currentTimeMillis,
) : VaultService {
    private val store = VaultFileStore(directory)

    override fun exists(): Boolean = store.exists()

    override fun create(
        password: CharArray,
        options: VaultCreateOptions,
    ): Outcome<VaultSession> {
        if (store.exists()) return Outcome.Err(AppError.VaultAlreadyExists)
        if (password.size < CryptoDefaults.MIN_PASSWORD_LENGTH) {
            return Outcome.Err(AppError.PasswordTooShort(CryptoDefaults.MIN_PASSWORD_LENGTH))
        }
        if (options.pbkdf2Iterations !in
            CryptoDefaults.PBKDF2_MIN_ITERATIONS..CryptoDefaults.PBKDF2_MAX_ITERATIONS
        ) {
            return Outcome.Err(AppError.InvalidParameter("pbkdf2Iterations"))
        }

        var vaultKey: ByteArray? = null
        var kek: ByteArray? = null
        var wrappedKey: ByteArray? = null
        var session: VaultSession? = null

        return try {
            val salt = randomBytes(random, CryptoDefaults.SALT_BYTES)
            val header = VaultFileHeader(
                formatVersion = VaultFormat.VERSION,
                kdfId = VaultFormat.KDF_PBKDF2_HMAC_SHA256,
                pbkdf2Iterations = options.pbkdf2Iterations,
                salt = salt,
                createdAtEpochMillis = clock(),
            )
            val key = randomBytes(random, CryptoDefaults.VAULT_KEY_BYTES)
            vaultKey = key
            val derivedKek = Pbkdf2.deriveKey(
                password = password,
                salt = salt,
                iterations = options.pbkdf2Iterations,
                keyBytes = CryptoDefaults.VAULT_KEY_BYTES,
            )
            kek = derivedKek

            val nonce = randomBytes(random, CryptoDefaults.GCM_NONCE_BYTES)
            val wrapped = AesGcm.encrypt(
                key = derivedKek,
                nonce = nonce,
                plaintext = key,
                aad = VaultFileCodec.aadFor(header),
            )
            wrappedKey = wrapped
            val fileBytes = VaultFileCodec.encode(header, nonce, wrapped)

            val newSession = createSession(header, key)
            session = newSession
            store.writeNew(fileBytes)
            Outcome.Ok(newSession)
        } catch (_: FileAlreadyExistsException) {
            session?.close()
            Outcome.Err(AppError.VaultAlreadyExists)
        } catch (e: VaultFormatException) {
            session?.close()
            Outcome.Err(e.error)
        } catch (e: IOException) {
            session?.close()
            Outcome.Err(AppError.Io("Vault konnte nicht geschrieben werden: ${e.message}"))
        } catch (_: SecurityException) {
            session?.close()
            Outcome.Err(AppError.Io("Kein Zugriff auf das Vault-Verzeichnis"))
        } catch (_: GeneralSecurityException) {
            session?.close()
            Outcome.Err(AppError.CryptoFailure)
        } catch (_: IllegalArgumentException) {
            session?.close()
            Outcome.Err(AppError.CryptoFailure)
        } finally {
            vaultKey?.wipe()
            kek?.wipe()
            wrappedKey?.wipe()
        }
    }

    override fun unlock(password: CharArray): Outcome<VaultSession> {
        if (!store.exists()) return Outcome.Err(AppError.VaultNotInitialized)

        val parsed = try {
            VaultFileCodec.decode(store.read())
        } catch (_: NoSuchFileException) {
            return Outcome.Err(AppError.VaultNotInitialized)
        } catch (e: VaultFormatException) {
            return Outcome.Err(e.error)
        } catch (e: IOException) {
            return Outcome.Err(AppError.Io("Vault konnte nicht gelesen werden: ${e.message}"))
        } catch (_: SecurityException) {
            return Outcome.Err(AppError.Io("Kein Zugriff auf das Vault-Verzeichnis"))
        }

        var kek: ByteArray? = null
        var vaultKey: ByteArray? = null
        return try {
            val derivedKek = Pbkdf2.deriveKey(
                password = password,
                salt = parsed.header.salt,
                iterations = parsed.header.pbkdf2Iterations,
                keyBytes = CryptoDefaults.VAULT_KEY_BYTES,
            )
            kek = derivedKek

            val key = try {
                AesGcm.decrypt(
                    key = derivedKek,
                    nonce = parsed.nonce,
                    ciphertext = parsed.wrappedKey,
                    aad = parsed.aad,
                )
            } catch (_: AEADBadTagException) {
                return Outcome.Err(AppError.WrongPassword)
            }
            vaultKey = key
            Outcome.Ok(createSession(parsed.header, key))
        } catch (_: GeneralSecurityException) {
            Outcome.Err(AppError.CryptoFailure)
        } catch (_: IllegalArgumentException) {
            Outcome.Err(AppError.CryptoFailure)
        } finally {
            kek?.wipe()
            vaultKey?.wipe()
        }
    }

    override fun changePassword(
        currentPassword: CharArray,
        newPassword: CharArray,
    ): Outcome<Unit> {
        if (!store.exists()) return Outcome.Err(AppError.VaultNotInitialized)
        if (newPassword.size < CryptoDefaults.MIN_PASSWORD_LENGTH) {
            return Outcome.Err(AppError.PasswordTooShort(CryptoDefaults.MIN_PASSWORD_LENGTH))
        }

        val parsed = try {
            VaultFileCodec.decode(store.read())
        } catch (_: NoSuchFileException) {
            return Outcome.Err(AppError.VaultNotInitialized)
        } catch (e: VaultFormatException) {
            return Outcome.Err(e.error)
        } catch (e: IOException) {
            return Outcome.Err(AppError.Io("Vault konnte nicht gelesen werden: ${e.message}"))
        } catch (_: SecurityException) {
            return Outcome.Err(AppError.Io("Kein Zugriff auf das Vault-Verzeichnis"))
        }

        var currentKek: ByteArray? = null
        var vaultKey: ByteArray? = null
        var newKek: ByteArray? = null
        var newWrappedKey: ByteArray? = null

        return try {
            val derivedCurrentKek = Pbkdf2.deriveKey(
                password = currentPassword,
                salt = parsed.header.salt,
                iterations = parsed.header.pbkdf2Iterations,
                keyBytes = CryptoDefaults.VAULT_KEY_BYTES,
            )
            currentKek = derivedCurrentKek

            val key = try {
                AesGcm.decrypt(
                    key = derivedCurrentKek,
                    nonce = parsed.nonce,
                    ciphertext = parsed.wrappedKey,
                    aad = parsed.aad,
                )
            } catch (_: AEADBadTagException) {
                return Outcome.Err(AppError.WrongPassword)
            }
            vaultKey = key

            val newSalt = randomBytes(random, CryptoDefaults.SALT_BYTES)
            val newHeader = VaultFileHeader(
                formatVersion = VaultFormat.VERSION,
                kdfId = VaultFormat.KDF_PBKDF2_HMAC_SHA256,
                pbkdf2Iterations = parsed.header.pbkdf2Iterations,
                salt = newSalt,
                createdAtEpochMillis = parsed.header.createdAtEpochMillis,
            )
            val derivedNewKek = Pbkdf2.deriveKey(
                password = newPassword,
                salt = newSalt,
                iterations = parsed.header.pbkdf2Iterations,
                keyBytes = CryptoDefaults.VAULT_KEY_BYTES,
            )
            newKek = derivedNewKek

            val newNonce = randomBytes(random, CryptoDefaults.GCM_NONCE_BYTES)
            val wrapped = AesGcm.encrypt(
                key = derivedNewKek,
                nonce = newNonce,
                plaintext = key,
                aad = VaultFileCodec.aadFor(newHeader),
            )
            newWrappedKey = wrapped

            store.writeReplace(VaultFileCodec.encode(newHeader, newNonce, wrapped))
            Outcome.Ok(Unit)
        } catch (_: NoSuchFileException) {
            Outcome.Err(AppError.VaultNotInitialized)
        } catch (e: VaultFormatException) {
            Outcome.Err(e.error)
        } catch (e: IOException) {
            Outcome.Err(AppError.Io("Vault konnte nicht aktualisiert werden: ${e.message}"))
        } catch (_: SecurityException) {
            Outcome.Err(AppError.Io("Kein Zugriff auf das Vault-Verzeichnis"))
        } catch (_: GeneralSecurityException) {
            Outcome.Err(AppError.CryptoFailure)
        } catch (_: IllegalArgumentException) {
            Outcome.Err(AppError.CryptoFailure)
        } finally {
            currentKek?.wipe()
            vaultKey?.wipe()
            newKek?.wipe()
            newWrappedKey?.wipe()
        }
    }

    private fun createSession(header: VaultFileHeader, vaultKey: ByteArray): VaultSession {
        val noteKey = VaultKeyDerivation.deriveNoteKey(vaultKey)
        val searchKey = VaultKeyDerivation.deriveSearchKey(vaultKey)
        return VaultSessionImpl(
            metadata = VaultMetadata(
                formatVersion = header.formatVersion,
                pbkdf2Iterations = header.pbkdf2Iterations,
                createdAtEpochMillis = header.createdAtEpochMillis,
            ),
            noteKey = noteKey,
            searchKey = searchKey,
            random = random,
        )
    }
}
