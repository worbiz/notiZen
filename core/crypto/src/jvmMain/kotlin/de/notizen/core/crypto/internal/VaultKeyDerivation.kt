package de.notizen.core.crypto.internal

import de.notizen.core.crypto.CryptoDefaults

/** Domain-separated subkeys derived from the random vault key. */
internal object VaultKeyDerivation {
    private val NOTE_INFO = "notizen/note-key/v1".encodeToByteArray()
    private val SEARCH_INFO = "notizen/search-key/v1".encodeToByteArray()
    private val ZERO_SALT = ByteArray(32)

    fun deriveNoteKey(vaultKey: ByteArray): ByteArray =
        Hkdf.derive(
            ikm = vaultKey,
            salt = ZERO_SALT,
            info = NOTE_INFO,
            length = CryptoDefaults.NOTE_KEY_BYTES,
        )

    fun deriveSearchKey(vaultKey: ByteArray): ByteArray =
        Hkdf.derive(
            ikm = vaultKey,
            salt = ZERO_SALT,
            info = SEARCH_INFO,
            length = CryptoDefaults.SEARCH_KEY_BYTES,
        )
}
