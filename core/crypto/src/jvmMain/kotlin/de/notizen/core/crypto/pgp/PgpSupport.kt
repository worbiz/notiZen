package de.notizen.core.crypto.pgp

import de.notizen.core.model.AppError
import de.notizen.core.model.KeyAlgorithm
import de.notizen.core.model.KeyInfo
import de.notizen.core.model.TrustLevel
import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openpgp.PGPException
import org.bouncycastle.openpgp.PGPKeyRing
import org.bouncycastle.openpgp.PGPObjectFactory
import org.bouncycastle.openpgp.PGPPublicKey
import org.bouncycastle.openpgp.PGPPublicKeyRing
import org.bouncycastle.openpgp.PGPPublicKeyRingCollection
import org.bouncycastle.openpgp.PGPSecretKey
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.bouncycastle.openpgp.PGPSecretKeyRingCollection
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPUtil
import org.bouncycastle.openpgp.PGPPrivateKey
import org.bouncycastle.openpgp.operator.PBESecretKeyDecryptor
import org.bouncycastle.openpgp.operator.jcajce.JcaKeyFingerprintCalculator
import org.bouncycastle.openpgp.operator.jcajce.JcePBESecretKeyDecryptorBuilder
import org.bouncycastle.util.encoders.Hex
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.Provider
import java.security.Security

/** Internal control-flow error that carries the public [AppError] to report. */
internal class PgpFailure(val error: AppError) : Exception(error.toString())

/** Public and secret keys parsed from one OpenPGP key ring. */
internal class PgpKeyMaterial(
    val publicKeys: List<PGPPublicKey>,
    val secretKeys: List<PGPSecretKey>,
) {
    val primary: PGPPublicKey get() = publicKeys.first()
    val isSecret: Boolean get() = secretKeys.isNotEmpty()
}

internal object PgpSupport {
    /**
     * Android ships its own provider named "BC". It only contains a small
     * subset of the JCA services and, for example, lacks EC key generation
     * and SHA digests. Registering the bundled Bouncy Castle under the same
     * name would therefore be a silent no-op, so we use a dedicated name and
     * delegate every lookup to the bundled provider instance.
     */
    const val PROVIDER = "NotiZenBC"

    private const val BC_VERSION = 1.83
    private const val BC_INFO = "notiZen bundled Bouncy Castle"

    private val signingAlgorithms = setOf(
        PublicKeyAlgorithmTags.RSA_GENERAL,
        PublicKeyAlgorithmTags.RSA_SIGN,
        PublicKeyAlgorithmTags.ECDSA,
    )
    private val encryptionAlgorithms = setOf(
        PublicKeyAlgorithmTags.RSA_GENERAL,
        PublicKeyAlgorithmTags.RSA_ENCRYPT,
        PublicKeyAlgorithmTags.ECDH,
    )

    fun ensureProvider() {
        if (Security.getProvider(PROVIDER) != null) return
        synchronized(this) {
            if (Security.getProvider(PROVIDER) == null) {
                Security.addProvider(BundledBcProvider(BouncyCastleProvider()))
            }
        }
    }

    /**
     * [BouncyCastleProvider] is final, so it cannot be extended to change its
     * provider name. This thin provider delegates all service lookups to a
     * bundled Bouncy Castle instance that is intentionally not registered
     * under the platform-provider name "BC".
     */
    private class BundledBcProvider(
        private val delegate: BouncyCastleProvider,
    ) : Provider(PROVIDER, BC_VERSION, BC_INFO) {
        override fun getService(type: String, algorithm: String): Provider.Service? =
            delegate.getService(type, algorithm)

        override fun getServices(): MutableSet<Provider.Service> = delegate.services

        override fun getProperty(key: String): String? = delegate.getProperty(key)
    }

    fun armor(block: (OutputStream) -> Unit): String {
        val bytes = ByteArrayOutputStream()
        val armored = ArmoredOutputStream(bytes)
        armored.setHeader(ArmoredOutputStream.VERSION_HDR, null)
        block(armored)
        armored.close()
        return bytes.toString(Charsets.UTF_8)
    }

    fun armor(keyRing: PGPKeyRing): String = armor { out -> keyRing.encode(out) }

    /** Decodes ASCII-armored or binary OpenPGP data. */
    fun decoder(input: InputStream): InputStream = PGPUtil.getDecoderStream(input)

    fun parseKeyMaterial(text: String): PgpKeyMaterial =
        parseKeyMaterial(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))

    fun parseKeyMaterial(input: InputStream): PgpKeyMaterial {
        val factory = PGPObjectFactory(decoder(input), JcaKeyFingerprintCalculator())
        var obj = factory.nextObject()
        while (obj != null) {
            when (obj) {
                is PGPPublicKeyRing ->
                    return PgpKeyMaterial(obj.publicKeys.asSequence().toList(), emptyList())

                is PGPSecretKeyRing -> return PgpKeyMaterial(
                    publicKeys = obj.publicKeys.asSequence().toList(),
                    secretKeys = obj.secretKeys.asSequence().toList(),
                )

                is PGPPublicKeyRingCollection -> {
                    val ring = obj.keyRings.asSequence().firstOrNull()
                    if (ring != null) {
                        return PgpKeyMaterial(ring.publicKeys.asSequence().toList(), emptyList())
                    }
                }

                is PGPSecretKeyRingCollection -> {
                    val ring = obj.keyRings.asSequence().firstOrNull()
                    if (ring != null) {
                        return PgpKeyMaterial(
                            publicKeys = ring.publicKeys.asSequence().toList(),
                            secretKeys = ring.secretKeys.asSequence().toList(),
                        )
                    }
                }
            }
            obj = factory.nextObject()
        }
        throw PgpFailure(AppError.InvalidParameter("keyRing"))
    }

    fun toKeyInfo(material: PgpKeyMaterial, trust: TrustLevel = TrustLevel.UNKNOWN): KeyInfo {
        val primary = material.primary
        val algorithm = when (primary.algorithm) {
            PublicKeyAlgorithmTags.RSA_GENERAL,
            PublicKeyAlgorithmTags.RSA_SIGN,
            PublicKeyAlgorithmTags.RSA_ENCRYPT,
            -> KeyAlgorithm.RSA

            PublicKeyAlgorithmTags.ECDSA,
            PublicKeyAlgorithmTags.ECDH,
            -> KeyAlgorithm.ECDSA_ECDH

            else -> throw PgpFailure(AppError.UnsupportedFormat(algorithmName(primary.algorithm)))
        }

        val parameter = when (algorithm) {
            KeyAlgorithm.RSA -> "RSA ${primary.bitStrength}"
            KeyAlgorithm.ECDSA_ECDH -> "ECDSA ${curveLabel(primary.bitStrength)}"
        }

        val canSign = material.publicKeys.any { it.algorithm in signingAlgorithms }
        val canEncrypt = material.publicKeys.any { it.algorithm in encryptionAlgorithms }
        val hasEncryptionSubkey = material.publicKeys
            .drop(1)
            .any { it.algorithm in encryptionAlgorithms }

        return KeyInfo(
            fingerprint = fingerprintHex(primary),
            keyId = keyIdHex(primary.keyID),
            algorithm = algorithm,
            parameter = parameter,
            userIds = primary.userIDs.asSequence().toList(),
            canSign = canSign,
            canEncrypt = canEncrypt,
            canCertify = primary.algorithm in signingAlgorithms,
            hasEncryptionSubkey = hasEncryptionSubkey,
            isSecret = material.isSecret,
            createdAtEpochMillis = primary.creationTime.time,
            expiresAtEpochMillis = validityEnd(primary),
            revokedAtEpochMillis = revocationTime(primary),
            trust = trust,
        )
    }

    fun fingerprintHex(key: PGPPublicKey): String =
        Hex.toHexString(key.fingerprint).uppercase()

    fun fingerprintHex(fingerprint: ByteArray): String =
        Hex.toHexString(fingerprint).uppercase()

    fun keyIdHex(keyId: Long): String =
        keyId.toString(16).padStart(16, '0').uppercase()

    fun hashAlgorithmName(tag: Int): String = when (tag) {
        HashAlgorithmTags.MD5 -> "MD5"
        HashAlgorithmTags.SHA1 -> "SHA1"
        HashAlgorithmTags.RIPEMD160 -> "RIPEMD160"
        HashAlgorithmTags.SHA224 -> "SHA-224"
        HashAlgorithmTags.SHA256 -> "SHA-256"
        HashAlgorithmTags.SHA384 -> "SHA-384"
        HashAlgorithmTags.SHA512 -> "SHA-512"
        HashAlgorithmTags.SHA3_256 -> "SHA3-256"
        HashAlgorithmTags.SHA3_512 -> "SHA3-512"
        else -> "Hash-ID $tag"
    }

    fun extractPrivateKey(secretKey: PGPSecretKey, passphrase: CharArray): PGPPrivateKey {
        val decryptor: PBESecretKeyDecryptor = try {
            JcePBESecretKeyDecryptorBuilder().setProvider(PROVIDER).build(passphrase)
        } catch (e: PGPException) {
            throw PgpFailure(AppError.CryptoFailure)
        }
        return try {
            secretKey.extractPrivateKey(decryptor)
        } catch (e: PGPException) {
            throw PgpFailure(AppError.WrongPassphrase)
        }
    }

    private fun curveLabel(bitStrength: Int): String = when {
        bitStrength >= 512 -> "P-521"
        bitStrength >= 384 -> "P-384"
        else -> "P-256"
    }

    private fun algorithmName(tag: Int): String = when (tag) {
        PublicKeyAlgorithmTags.RSA_GENERAL -> "RSA"
        PublicKeyAlgorithmTags.RSA_SIGN -> "RSA (Signatur)"
        PublicKeyAlgorithmTags.RSA_ENCRYPT -> "RSA (Verschlüsselung)"
        PublicKeyAlgorithmTags.ECDSA -> "ECDSA"
        PublicKeyAlgorithmTags.ECDH -> "ECDH"
        else -> "Algorithmus-ID $tag"
    }

    private fun validityEnd(key: PGPPublicKey): Long? {
        val seconds = key.validSeconds
        return if (seconds > 0) key.creationTime.time + seconds * 1000L else null
    }

    private fun revocationTime(key: PGPPublicKey): Long? {
        if (!key.isRevoked) return null
        return key.signatures.asSequence()
            .filter { PGPSignature.isRevocation(it.signatureType) }
            .map { it.creationTime }
            .minOrNull()
            ?.time
    }
}
