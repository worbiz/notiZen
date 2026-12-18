package de.notizen.core.crypto

/**
 * On-disk vault format. Bump [VERSION] for any incompatible layout change.
 *
 * The format is intentionally small and fixed-size so parsing can reject
 * malformed or oversized files before any key derivation happens.
 */
object VaultFormat {
    const val VERSION = 1
    const val KDF_PBKDF2_HMAC_SHA256 = 1

    /** Magic + version + KDF id + iterations + salt + createdAt. */
    const val AAD_BYTES = 8 + 4 + 4 + 4 + CryptoDefaults.SALT_BYTES + 8

    /** AAD + nonce + wrapped-key length + wrapped key. */
    const val MIN_FILE_BYTES = AAD_BYTES + CryptoDefaults.GCM_NONCE_BYTES + 4 +
        CryptoDefaults.WRAPPED_VAULT_KEY_BYTES

    const val MAX_FILE_BYTES = 4 * 1024
}
