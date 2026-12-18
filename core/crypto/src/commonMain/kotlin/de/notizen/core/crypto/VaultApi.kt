package de.notizen.core.crypto

import de.notizen.core.model.Outcome

/** Options used when creating a new vault. */
data class VaultCreateOptions(
    val pbkdf2Iterations: Int = CryptoDefaults.PBKDF2_ITERATIONS,
)

/** Non-secret metadata of an opened vault. */
data class VaultMetadata(
    val formatVersion: Int,
    val pbkdf2Iterations: Int,
    val createdAtEpochMillis: Long,
)

/**
 * Authenticated ciphertext for one note revision.
 *
 * The nonce is stored separately next to the ciphertext. AES-GCM authenticates
 * the note id and revision through additional authenticated data.
 */
class EncryptedPayload(
    val nonce: ByteArray,
    val ciphertext: ByteArray,
)

/**
 * An unlocked vault. A session owns the derived note and search keys and must
 * be closed as soon as the app goes to the background or the user locks it.
 */
interface VaultSession : AutoCloseable {
    val metadata: VaultMetadata

    fun encryptNotePayload(
        noteId: String,
        revision: Long,
        plaintext: ByteArray,
    ): Outcome<EncryptedPayload>

    fun decryptNotePayload(
        noteId: String,
        revision: Long,
        payload: EncryptedPayload,
    ): Outcome<ByteArray>
}

/** Creates and opens vaults. Implementations never retain passwords. */
interface VaultService {
    fun exists(): Boolean

    fun create(
        password: CharArray,
        options: VaultCreateOptions = VaultCreateOptions(),
    ): Outcome<VaultSession>

    fun unlock(password: CharArray): Outcome<VaultSession>

    /**
     * Re-wraps the random vault key with a new password and fresh salt/nonce.
     * The vault content itself is not re-encrypted.
     */
    fun changePassword(
        currentPassword: CharArray,
        newPassword: CharArray,
    ): Outcome<Unit>
}
