package de.notizen.core.model

enum class KeyAlgorithm {
    RSA,
    ECDSA_ECDH,
}

enum class TrustLevel {
    UNKNOWN,
    TRUSTED,
    DISTRUSTED,
}

enum class SignatureStatus {
    VALID,
    INVALID,
    UNKNOWN_KEY,
    EXPIRED_KEY,
    REVOKED_KEY,
    UNSUPPORTED_ALGORITHM,
}

data class KeyInfo(
    val fingerprint: String,
    val keyId: String,
    val algorithm: KeyAlgorithm,
    val parameter: String,
    val userIds: List<String>,
    val canSign: Boolean,
    val canEncrypt: Boolean,
    val canCertify: Boolean,
    val hasEncryptionSubkey: Boolean,
    val isSecret: Boolean,
    val createdAtEpochMillis: Long,
    val expiresAtEpochMillis: Long?,
    val revokedAtEpochMillis: Long?,
    val trust: TrustLevel,
)

data class SignatureVerification(
    val status: SignatureStatus,
    val signerFingerprint: String?,
    val keyId: String?,
    val signerUserId: String?,
    val trust: TrustLevel?,
    val hashAlgorithm: String?,
    val claimedSignedAtEpochMillis: Long?,
)
