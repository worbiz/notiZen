package de.notizen.core.crypto.internal

import de.notizen.core.crypto.CryptoDefaults
import de.notizen.core.crypto.EncryptedPayload
import de.notizen.core.crypto.VaultMetadata
import de.notizen.core.crypto.VaultSession
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException

internal class VaultSessionImpl(
    override val metadata: VaultMetadata,
    noteKey: ByteArray,
    searchKey: ByteArray,
    private val random: SecureRandom,
) : VaultSession {
    private val noteKey = noteKey
    private val searchKey = searchKey
    private var closed = false

    override fun encryptNotePayload(
        noteId: String,
        revision: Long,
        plaintext: ByteArray,
    ): Outcome<EncryptedPayload> {
        if (closed) return Outcome.Err(AppError.VaultLocked)
        validateNote(noteId, revision)?.let { return Outcome.Err(it) }
        if (plaintext.size > CryptoDefaults.NOTE_MAX_BYTES) {
            return Outcome.Err(AppError.PayloadTooLarge)
        }

        return try {
            val nonce = randomBytes(random, CryptoDefaults.GCM_NONCE_BYTES)
            val ciphertext = AesGcm.encrypt(
                key = noteKey,
                nonce = nonce,
                plaintext = plaintext,
                aad = noteAad(noteId, revision),
            )
            Outcome.Ok(EncryptedPayload(nonce, ciphertext))
        } catch (_: GeneralSecurityException) {
            Outcome.Err(AppError.CryptoFailure)
        }
    }

    override fun decryptNotePayload(
        noteId: String,
        revision: Long,
        payload: EncryptedPayload,
    ): Outcome<ByteArray> {
        if (closed) return Outcome.Err(AppError.VaultLocked)
        validateNote(noteId, revision)?.let { return Outcome.Err(it) }
        if (payload.nonce.size != CryptoDefaults.GCM_NONCE_BYTES ||
            payload.ciphertext.size < CryptoDefaults.GCM_TAG_BYTES
        ) {
            return Outcome.Err(AppError.IntegrityFailure)
        }

        return try {
            Outcome.Ok(
                AesGcm.decrypt(
                    key = noteKey,
                    nonce = payload.nonce,
                    ciphertext = payload.ciphertext,
                    aad = noteAad(noteId, revision),
                ),
            )
        } catch (_: AEADBadTagException) {
            Outcome.Err(AppError.IntegrityFailure)
        } catch (_: GeneralSecurityException) {
            Outcome.Err(AppError.CryptoFailure)
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        noteKey.wipe()
        searchKey.wipe()
    }

    private fun validateNote(noteId: String, revision: Long): AppError? {
        if (noteId.isBlank() || noteId.length > CryptoDefaults.NOTE_ID_MAX_LENGTH) {
            return AppError.InvalidParameter("noteId")
        }
        if (revision < 1) {
            return AppError.InvalidParameter("revision")
        }
        return null
    }

    private fun noteAad(noteId: String, revision: Long): ByteArray {
        val noteIdBytes = noteId.encodeToByteArray()
        return ByteBuffer.allocate(
            NOTE_AAD_PREFIX.size + 1 + noteIdBytes.size + Long.SIZE_BYTES,
        )
            .order(ByteOrder.BIG_ENDIAN)
            .put(NOTE_AAD_PREFIX)
            .put(0.toByte())
            .put(noteIdBytes)
            .putLong(revision)
            .array()
    }

    private companion object {
        val NOTE_AAD_PREFIX = "notizen/note/v1".encodeToByteArray()
    }
}
