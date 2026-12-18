package de.notizen.core.crypto.pgp

import de.notizen.core.model.KeyInfo
import de.notizen.core.model.Outcome
import de.notizen.core.model.SignatureVerification

/**
 * Supported OpenPGP key algorithms.
 *
 * RSA keys are generated as a single primary key that can sign and encrypt.
 * ECDSA keys always receive a dedicated ECDH encryption subkey.
 */
enum class PgpAlgorithm(
    val displayName: String,
    val rsaBits: Int = 0,
    val curveName: String? = null,
    val expertOnly: Boolean = false,
) {
    RSA_2048("RSA 2048", rsaBits = 2048),
    RSA_4096("RSA 4096", rsaBits = 4096),
    RSA_8192("RSA 8192", rsaBits = 8192, expertOnly = true),
    RSA_16384("RSA 16384", rsaBits = 16384, expertOnly = true),
    ECDSA_P256("ECDSA P-256 + ECDH", curveName = "secp256r1"),
    ECDSA_P384("ECDSA P-384 + ECDH", curveName = "secp384r1"),
    ECDSA_P521("ECDSA P-521 + ECDH", curveName = "secp521r1"),
    ;

    val isRsa: Boolean get() = rsaBits > 0
}

/** Everything needed to generate one OpenPGP key pair. */
data class PgpKeySpec(
    val userId: String,
    val algorithm: PgpAlgorithm,
    val passphrase: CharArray,
)

/** ASCII-armored key material produced by [PgpEngine.generateKey]. */
class GeneratedPgpKey(
    val publicArmor: String,
    val secretArmor: String,
)

/** Result of decrypting an OpenPGP message. */
class PgpDecryption(
    val plaintext: ByteArray,
    /**
     * Claimed signer key ID from an embedded one-pass signature packet.
     * This is not cryptographic verification.
     */
    val signerKeyId: String? = null,
    /**
     * Claimed signer fingerprint from an embedded one-pass signature packet.
     * This is not cryptographic verification.
     */
    val signerFingerprint: String? = null,
    /** Original file name from the literal-data packet, if present. */
    val fileName: String? = null,
)

/**
 * Local OpenPGP engine. All operations are synchronous and must be invoked on
 * a background dispatcher; they never touch the network.
 */
interface PgpEngine {
    fun generateKey(spec: PgpKeySpec): Outcome<GeneratedPgpKey>

    /** Parses a public key (also accepts secret keys and returns their public part). */
    fun parsePublicKey(armor: String): Outcome<KeyInfo>

    /** Parses a secret key. The passphrase is not needed to inspect metadata. */
    fun parseSecretKey(armor: String): Outcome<KeyInfo>

    /** Extracts the public part of a secret key without private key material. */
    fun extractPublicArmor(armor: String): Outcome<String>

    fun encryptText(recipientArmors: List<String>, plaintext: String): Outcome<String>

    fun decryptText(
        secretArmor: String,
        passphrase: CharArray,
        ciphertext: String,
    ): Outcome<PgpDecryption>

    /** Creates an ASCII-armored, detached binary-document signature. */
    fun signText(
        secretArmor: String,
        passphrase: CharArray,
        text: String,
    ): Outcome<String>

    /** Verifies an ASCII-armored detached signature over [text]. */
    fun verifyText(
        publicArmor: String,
        text: String,
        signatureArmor: String,
    ): Outcome<SignatureVerification>

    /**
     * Encrypts raw bytes as a binary OpenPGP message (used for files).
     *
     * [fileName] is stored in the literal-data packet so decryption can
     * restore the original name. Only the base name is kept; directories and
     * control characters are removed.
     */
    fun encryptBytes(
        recipientArmors: List<String>,
        plaintext: ByteArray,
        fileName: String? = null,
    ): Outcome<ByteArray>

    /** Decrypts a binary or ASCII-armored OpenPGP message. */
    fun decryptBytes(
        secretArmor: String,
        passphrase: CharArray,
        ciphertext: ByteArray,
    ): Outcome<PgpDecryption>
}
