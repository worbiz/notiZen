package de.notizen.core.crypto

object CryptoDefaults {
    const val PBKDF2_ITERATIONS = 600_000
    const val PBKDF2_MIN_ITERATIONS = 310_000
    const val PBKDF2_MAX_ITERATIONS = 2_000_000
    const val MIN_PASSWORD_LENGTH = 8

    const val SALT_BYTES = 32
    const val VAULT_KEY_BYTES = 32
    const val NOTE_KEY_BYTES = 32
    const val SEARCH_KEY_BYTES = 32
    const val GCM_NONCE_BYTES = 12
    const val GCM_TAG_BITS = 128
    const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
    const val WRAPPED_VAULT_KEY_BYTES = VAULT_KEY_BYTES + GCM_TAG_BYTES

    const val NOTE_MAX_BYTES = 2 * 1024 * 1024
    const val NOTE_ID_MAX_LENGTH = 128

    const val PGP_MIN_PASSPHRASE_LENGTH = 8
    const val PGP_MAX_USER_ID_LENGTH = 256
    const val PGP_TEXT_MAX_BYTES = 2 * 1024 * 1024
    const val PGP_BINARY_MAX_BYTES = 256L * 1024 * 1024
    const val PGP_LITERAL_FILE_NAME_BYTES = 255
    const val PGP_ARMOR_MAX_CHARS = 4 * 1024 * 1024
}
