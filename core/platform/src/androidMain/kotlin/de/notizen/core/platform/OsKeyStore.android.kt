package de.notizen.core.platform

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore backed implementation. The AES key never leaves the
 * secure hardware/TEE; only the encrypted password is stored in an
 * app-private file.
 */
class AndroidOsKeyStore(
    private val context: Context,
) : OsKeyStore {

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    private val secretFile: File =
        File(context.noBackupFilesDir, "notizen/os-keystore.bin")

    override fun isAvailable(): Boolean = true

    override fun storeSecret(alias: String, secret: CharArray): Outcome<Unit> {
        return try {
            val key = getOrCreateKey(alias)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(String(secret).toByteArray(Charsets.UTF_8))
            secretFile.parentFile?.mkdirs()
            secretFile.writeBytes(iv + ciphertext)
            wipe(ciphertext)
            Outcome.Ok(Unit)
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Geheimnis konnte nicht gespeichert werden: ${e.message}"))
        } finally {
            // Best effort: the caller owns the CharArray and wipes it.
        }
    }

    override fun loadSecret(alias: String): Outcome<CharArray?> {
        if (!secretFile.exists()) return Outcome.Ok(null)
        return try {
            val key = keyStore.getKey(alias, null) as? SecretKey
                ?: return Outcome.Err(AppError.SecureStorageUnavailable)
            val data = secretFile.readBytes()
            if (data.size <= IV_SIZE) return Outcome.Err(AppError.InvalidVaultFormat)
            val iv = data.copyOfRange(0, IV_SIZE)
            val ciphertext = data.copyOfRange(IV_SIZE, data.size)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plaintext = cipher.doFinal(ciphertext)
            val chars = plaintext.toString(Charsets.UTF_8).toCharArray()
            wipe(plaintext)
            wipe(ciphertext)
            Outcome.Ok(chars)
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Geheimnis konnte nicht gelesen werden: ${e.message}"))
        }
    }

    override fun deleteSecret(alias: String): Outcome<Unit> {
        return try {
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
            secretFile.delete()
            Outcome.Ok(Unit)
        } catch (e: Exception) {
            Outcome.Err(AppError.Io("Geheimnis konnte nicht gelöscht werden: ${e.message}"))
        }
    }

    private fun getOrCreateKey(alias: String): SecretKey {
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(false)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun wipe(bytes: ByteArray) {
        bytes.fill(0)
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val AES_GCM = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val GCM_TAG_BITS = 128
    }
}

fun createOsKeyStore(context: android.content.Context): OsKeyStore =
    AndroidOsKeyStore(context)
