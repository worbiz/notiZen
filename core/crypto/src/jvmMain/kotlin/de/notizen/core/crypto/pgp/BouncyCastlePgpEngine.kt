package de.notizen.core.crypto.pgp

import de.notizen.core.crypto.CryptoDefaults
import de.notizen.core.model.AppError
import de.notizen.core.model.KeyInfo
import de.notizen.core.model.Outcome
import de.notizen.core.model.SignatureStatus
import de.notizen.core.model.SignatureVerification
import de.notizen.core.model.TrustLevel
import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.bcpg.BCPGOutputStream
import org.bouncycastle.bcpg.CompressionAlgorithmTags
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags
import org.bouncycastle.openpgp.PGPCompressedData
import org.bouncycastle.openpgp.PGPCompressedDataGenerator
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator
import org.bouncycastle.openpgp.PGPEncryptedDataList
import org.bouncycastle.openpgp.PGPException
import org.bouncycastle.openpgp.PGPKeyPair
import org.bouncycastle.openpgp.PGPKeyRingGenerator
import org.bouncycastle.openpgp.PGPLiteralData
import org.bouncycastle.openpgp.PGPLiteralDataGenerator
import org.bouncycastle.openpgp.PGPObjectFactory
import org.bouncycastle.openpgp.PGPOnePassSignatureList
import org.bouncycastle.openpgp.PGPPublicKey
import org.bouncycastle.openpgp.PGPPublicKeyRing
import org.bouncycastle.openpgp.PGPPublicKeyEncryptedData
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPSignatureGenerator
import org.bouncycastle.openpgp.PGPSignatureList
import org.bouncycastle.openpgp.operator.jcajce.JcaKeyFingerprintCalculator
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPContentSignerBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPContentVerifierBuilderProvider
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPDigestCalculatorProviderBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPKeyPair
import org.bouncycastle.openpgp.operator.jcajce.JcePBESecretKeyEncryptorBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcePGPDataEncryptorBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcePublicKeyDataDecryptorFactoryBuilder
import org.bouncycastle.openpgp.operator.jcajce.JcePublicKeyKeyEncryptionMethodGenerator
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.GeneralSecurityException
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.util.Date
import java.util.concurrent.CancellationException

/**
 * Bouncy Castle based OpenPGP engine. Every operation is local and
 * synchronous; callers run it on a background dispatcher.
 */
class BouncyCastlePgpEngine(
    private val random: SecureRandom = SecureRandom(),
    private val clock: () -> Date = { Date() },
    private val onFailure: (Throwable) -> Unit = {},
) : PgpEngine {

    init {
        PgpSupport.ensureProvider()
    }

    override fun generateKey(spec: PgpKeySpec): Outcome<GeneratedPgpKey> = attempt {
        val userId = spec.userId.trim()
        if (userId.isEmpty()) throw PgpFailure(AppError.InvalidParameter("userId"))
        if (userId.length > CryptoDefaults.PGP_MAX_USER_ID_LENGTH) {
            throw PgpFailure(AppError.InvalidParameter("userId"))
        }
        if (spec.passphrase.size < CryptoDefaults.PGP_MIN_PASSPHRASE_LENGTH) {
            throw PgpFailure(AppError.PasswordTooShort(CryptoDefaults.PGP_MIN_PASSPHRASE_LENGTH))
        }

        val date = clock()
        val masterKeyPair = generateMasterKeyPair(spec.algorithm, date)
        val digestProvider = JcaPGPDigestCalculatorProviderBuilder()
            .setProvider(PgpSupport.PROVIDER)
            .build()
        val secretEncryptor = JcePBESecretKeyEncryptorBuilder(
            SymmetricKeyAlgorithmTags.AES_256,
            digestProvider.get(HashAlgorithmTags.SHA256),
        )
            .setProvider(PgpSupport.PROVIDER)
            .setSecureRandom(random)
            .build(spec.passphrase)

        val generator = PGPKeyRingGenerator(
            PGPSignature.POSITIVE_CERTIFICATION,
            masterKeyPair,
            userId,
            digestProvider.get(HashAlgorithmTags.SHA1),
            null,
            null,
            JcaPGPContentSignerBuilder(masterKeyPair.publicKey.algorithm, HashAlgorithmTags.SHA256)
                .setProvider(PgpSupport.PROVIDER),
            secretEncryptor,
        )
        if (!spec.algorithm.isRsa) {
            generator.addSubKey(generateEncryptionSubKeyPair(spec.algorithm, date))
        }

        GeneratedPgpKey(
            publicArmor = PgpSupport.armor(generator.generatePublicKeyRing()),
            secretArmor = PgpSupport.armor(generator.generateSecretKeyRing()),
        )
    }

    override fun parsePublicKey(armor: String): Outcome<KeyInfo> = attempt {
        requireArmorSize(armor)
        PgpSupport.toKeyInfo(PgpSupport.parseKeyMaterial(armor))
    }

    override fun parseSecretKey(armor: String): Outcome<KeyInfo> = attempt {
        requireArmorSize(armor)
        val material = PgpSupport.parseKeyMaterial(armor)
        if (!material.isSecret) throw PgpFailure(AppError.InvalidParameter("secretKey"))
        PgpSupport.toKeyInfo(material)
    }

    override fun extractPublicArmor(armor: String): Outcome<String> = attempt {
        requireArmorSize(armor)
        val material = PgpSupport.parseKeyMaterial(armor)
        if (!material.isSecret) throw PgpFailure(AppError.InvalidParameter("secretKey"))
        val ring = PGPPublicKeyRing(material.publicKeys)
        PgpSupport.armor(ring)
    }

    override fun encryptText(
        recipientArmors: List<String>,
        plaintext: String,
    ): Outcome<String> = attempt {
        val bytes = plaintext.toByteArray(Charsets.UTF_8)
        if (bytes.size > CryptoDefaults.PGP_TEXT_MAX_BYTES) throw PgpFailure(AppError.PayloadTooLarge)
        val data = encrypt(
            recipientArmors,
            bytes,
            PGPLiteralData.UTF8,
            armored = true,
            fileName = "",
        )
        data.toString(Charsets.UTF_8)
    }

    override fun decryptText(
        secretArmor: String,
        passphrase: CharArray,
        ciphertext: String,
    ): Outcome<PgpDecryption> = attempt {
        requireArmorSize(ciphertext)
        decrypt(
            secretArmor,
            passphrase,
            ciphertext.toByteArray(Charsets.UTF_8),
            maxPlaintextBytes = CryptoDefaults.PGP_TEXT_MAX_BYTES.toLong(),
        )
    }

    override fun signText(
        secretArmor: String,
        passphrase: CharArray,
        text: String,
    ): Outcome<String> = attempt {
        requireArmorSize(secretArmor)
        val material = PgpSupport.parseKeyMaterial(secretArmor)
        val signingKey = material.secretKeys.firstOrNull { it.isSigningKey }
            ?: throw PgpFailure(AppError.NoSigningKey)
        val privateKey = PgpSupport.extractPrivateKey(signingKey, passphrase)
        val generator = PGPSignatureGenerator(
            JcaPGPContentSignerBuilder(signingKey.publicKey.algorithm, HashAlgorithmTags.SHA256)
                .setProvider(PgpSupport.PROVIDER),
        )
        generator.init(PGPSignature.BINARY_DOCUMENT, privateKey)
        generator.update(text.toByteArray(Charsets.UTF_8))
        val signature = generator.generate()
        PgpSupport.armor { out -> BCPGOutputStream(out).use { signature.encode(it) } }
    }

    override fun verifyText(
        publicArmor: String,
        text: String,
        signatureArmor: String,
    ): Outcome<SignatureVerification> = attempt {
        requireArmorSize(publicArmor)
        requireArmorSize(signatureArmor)
        val signature = parseSignature(signatureArmor)
        val hashName = PgpSupport.hashAlgorithmName(signature.hashAlgorithm)
        val signedAt = signature.creationTime?.time
        if (signature.signatureType != PGPSignature.BINARY_DOCUMENT &&
            signature.signatureType != PGPSignature.CANONICAL_TEXT_DOCUMENT
        ) {
            throw PgpFailure(AppError.UnsupportedFormat("signatureType"))
        }

        val material = PgpSupport.parseKeyMaterial(publicArmor)
        val key = material.publicKeys.firstOrNull { it.keyID == signature.keyID }
            ?: return@attempt SignatureVerification(
                status = SignatureStatus.UNKNOWN_KEY,
                signerFingerprint = null,
                keyId = PgpSupport.keyIdHex(signature.keyID),
                signerUserId = null,
                trust = null,
                hashAlgorithm = hashName,
                claimedSignedAtEpochMillis = signedAt,
            )

        val fingerprint = PgpSupport.fingerprintHex(key)
        val userId = key.userIDs.asSequence().firstOrNull()
        val expired = isExpired(key)

        if (key.isRevoked) {
            return@attempt SignatureVerification(
                status = SignatureStatus.REVOKED_KEY,
                signerFingerprint = fingerprint,
                keyId = PgpSupport.keyIdHex(key.keyID),
                signerUserId = userId,
                trust = TrustLevel.UNKNOWN,
                hashAlgorithm = hashName,
                claimedSignedAtEpochMillis = signedAt,
            )
        }
        if (expired) {
            return@attempt SignatureVerification(
                status = SignatureStatus.EXPIRED_KEY,
                signerFingerprint = fingerprint,
                keyId = PgpSupport.keyIdHex(key.keyID),
                signerUserId = userId,
                trust = TrustLevel.UNKNOWN,
                hashAlgorithm = hashName,
                claimedSignedAtEpochMillis = signedAt,
            )
        }

        signature.init(
            JcaPGPContentVerifierBuilderProvider().setProvider(PgpSupport.PROVIDER),
            key,
        )
        signature.update(signaturePayload(signature, text))
        val valid = signature.verify()

        SignatureVerification(
            status = if (valid) SignatureStatus.VALID else SignatureStatus.INVALID,
            signerFingerprint = fingerprint,
            keyId = PgpSupport.keyIdHex(key.keyID),
            signerUserId = userId,
            trust = TrustLevel.UNKNOWN,
            hashAlgorithm = hashName,
            claimedSignedAtEpochMillis = signedAt,
        )
    }

    override fun encryptBytes(
        recipientArmors: List<String>,
        plaintext: ByteArray,
        fileName: String?,
    ): Outcome<ByteArray> = attempt {
        if (plaintext.size > CryptoDefaults.PGP_BINARY_MAX_BYTES) {
            throw PgpFailure(AppError.PayloadTooLarge)
        }
        encrypt(
            recipientArmors,
            plaintext,
            PGPLiteralData.BINARY,
            armored = false,
            fileName = literalFileName(fileName),
        )
    }

    override fun decryptBytes(
        secretArmor: String,
        passphrase: CharArray,
        ciphertext: ByteArray,
    ): Outcome<PgpDecryption> = attempt {
        decrypt(
            secretArmor,
            passphrase,
            ciphertext,
            maxPlaintextBytes = CryptoDefaults.PGP_BINARY_MAX_BYTES,
        )
    }

    // ---------------------------------------------------------------- internals

    private fun encrypt(
        recipientArmors: List<String>,
        plaintext: ByteArray,
        literalType: Char,
        armored: Boolean,
        fileName: String,
    ): ByteArray {
        if (recipientArmors.isEmpty()) throw PgpFailure(AppError.NoRecipients)
        val recipients = recipientArmors.map { armor ->
            val material = PgpSupport.parseKeyMaterial(armor)
            encryptionKey(material)
        }

        val output = ByteArrayOutputStream()
        val target = if (armored) ArmoredOutputStream(output).also {
            it.setHeader(ArmoredOutputStream.VERSION_HDR, null)
        } else {
            output
        }

        val generator = PGPEncryptedDataGenerator(
            JcePGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256)
                .setWithIntegrityPacket(true)
                .setSecureRandom(random)
                .setProvider(PgpSupport.PROVIDER),
        )
        recipients.forEach { key ->
            generator.addMethod(
                JcePublicKeyKeyEncryptionMethodGenerator(key)
                    .setProvider(PgpSupport.PROVIDER)
                    .setSecureRandom(random),
            )
        }

        generator.open(target, ByteArray(BUFFER_BYTES)).use { encrypted ->
            PGPCompressedDataGenerator(CompressionAlgorithmTags.ZLIB).open(encrypted).use { compressed ->
                PGPLiteralDataGenerator().open(
                    compressed,
                    literalType,
                    fileName,
                    plaintext.size.toLong(),
                    clock(),
                ).use { literal ->
                    literal.write(plaintext)
                }
            }
        }
        if (target is ArmoredOutputStream) target.close()
        return output.toByteArray()
    }

    private fun decrypt(
        secretArmor: String,
        passphrase: CharArray,
        input: ByteArray,
        maxPlaintextBytes: Long,
    ): PgpDecryption {
        val material = PgpSupport.parseKeyMaterial(secretArmor)
        val factory = PGPObjectFactory(
            PgpSupport.decoder(ByteArrayInputStream(input)),
            JcaKeyFingerprintCalculator(),
        )
        val encryptedList = nextEncryptedDataList(factory)
            ?: throw PgpFailure(AppError.InvalidParameter("ciphertext"))

        val matching = encryptedList.encryptedDataObjects.asSequence()
            .filterIsInstance<PGPPublicKeyEncryptedData>()
            .firstOrNull { data -> material.secretKeys.any { it.keyID == data.keyID } }
            ?: throw PgpFailure(AppError.NoMatchingSecretKey)
        val secretKey = material.secretKeys.first { it.keyID == matching.keyID }
        val privateKey = PgpSupport.extractPrivateKey(secretKey, passphrase)
        val clearStream = try {
            matching.getDataStream(
                JcePublicKeyDataDecryptorFactoryBuilder()
                    .setProvider(PgpSupport.PROVIDER)
                    .build(privateKey),
            )
        } catch (e: PGPException) {
            throw PgpFailure(AppError.CryptoFailure)
        }

        var contentFactory = PGPObjectFactory(clearStream, JcaKeyFingerprintCalculator())
        var plaintext: ByteArray? = null
        var signerKeyId: String? = null
        var signerFingerprint: String? = null
        var originalFileName: String? = null

        var obj = contentFactory.nextObject()
        while (obj != null) {
            when (obj) {
                is PGPCompressedData -> {
                    contentFactory = PGPObjectFactory(obj.dataStream, JcaKeyFingerprintCalculator())
                    obj = contentFactory.nextObject()
                    continue
                }

                is PGPOnePassSignatureList -> {
                    // Hint only: one-pass header is not cryptographic signature verification.
                    val onePass = if (obj.size() > 0) obj[0] else null
                    if (onePass != null) {
                        signerKeyId = PgpSupport.keyIdHex(onePass.keyID)
                        signerFingerprint = onePass.fingerprint?.let(PgpSupport::fingerprintHex)
                    }
                }

                is PGPLiteralData -> {
                    originalFileName = obj.fileName?.takeIf { it.isNotBlank() }
                    plaintext = obj.inputStream.use { readBounded(it, maxPlaintextBytes) }
                }
            }
            obj = contentFactory.nextObject()
        }

        if (matching.isIntegrityProtected && !matching.verify()) {
            throw PgpFailure(AppError.IntegrityFailure)
        }
        val data = plaintext ?: throw PgpFailure(AppError.InvalidParameter("ciphertext"))
        return PgpDecryption(
            plaintext = data,
            signerKeyId = signerKeyId,
            signerFingerprint = signerFingerprint,
            fileName = originalFileName,
        )
    }

    private fun parseSignature(armor: String): PGPSignature {
        val factory = PGPObjectFactory(
            PgpSupport.decoder(ByteArrayInputStream(armor.toByteArray(Charsets.UTF_8))),
            JcaKeyFingerprintCalculator(),
        )
        var obj = factory.nextObject()
        while (obj != null) {
            when (obj) {
                is PGPSignatureList -> if (obj.size() > 0) return obj[0]

                is PGPCompressedData -> {
                    val nested = PGPObjectFactory(obj.dataStream, JcaKeyFingerprintCalculator())
                    var inner = nested.nextObject()
                    while (inner != null) {
                        if (inner is PGPSignatureList && inner.size() > 0) return inner[0]
                        inner = nested.nextObject()
                    }
                }
            }
            obj = factory.nextObject()
        }
        throw PgpFailure(AppError.InvalidParameter("signature"))
    }

    private fun nextEncryptedDataList(factory: PGPObjectFactory): PGPEncryptedDataList? {
        var obj = factory.nextObject()
        while (obj != null) {
            if (obj is PGPEncryptedDataList) return obj
            obj = factory.nextObject()
        }
        return null
    }

    private fun encryptionKey(material: PgpKeyMaterial): PGPPublicKey {
        val subkey = material.publicKeys
            .drop(1)
            .lastOrNull { it.algorithm in ENCRYPTION_ALGORITHMS }
        return subkey
            ?: material.publicKeys.firstOrNull { it.algorithm in ENCRYPTION_ALGORITHMS }
            ?: throw PgpFailure(AppError.NoEncryptionSubkey)
    }

    private fun isExpired(key: PGPPublicKey): Boolean {
        val seconds = key.validSeconds
        if (seconds <= 0) return false
        val expiresAt = key.creationTime.time + seconds * 1000L
        return expiresAt < clock().time
    }

    private fun generateMasterKeyPair(algorithm: PgpAlgorithm, date: Date): PGPKeyPair =
        if (algorithm.isRsa) {
            val generator = KeyPairGenerator.getInstance("RSA", PgpSupport.PROVIDER)
            generator.initialize(algorithm.rsaBits, random)
            JcaPGPKeyPair(
                PublicKeyAlgorithmTags.RSA_GENERAL,
                generator.generateKeyPair(),
                date,
            )
        } else {
            val generator = KeyPairGenerator.getInstance("EC", PgpSupport.PROVIDER)
            generator.initialize(ECGenParameterSpec(requireNotNull(algorithm.curveName)), random)
            JcaPGPKeyPair(PublicKeyAlgorithmTags.ECDSA, generator.generateKeyPair(), date)
        }

    private fun generateEncryptionSubKeyPair(algorithm: PgpAlgorithm, date: Date): PGPKeyPair {
        val generator = KeyPairGenerator.getInstance("EC", PgpSupport.PROVIDER)
        generator.initialize(ECGenParameterSpec(requireNotNull(algorithm.curveName)), random)
        return JcaPGPKeyPair(PublicKeyAlgorithmTags.ECDH, generator.generateKeyPair(), date)
    }

    private fun readBounded(input: InputStream, maxBytes: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw PgpFailure(AppError.PayloadTooLarge)
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    /**
     * Keeps only the base name and truncates it to the one-octet literal
     * filename limit of OpenPGP (255 UTF-8 bytes).
     */
    private fun signaturePayload(signature: PGPSignature, text: String): ByteArray =
        when (signature.signatureType) {
            PGPSignature.CANONICAL_TEXT_DOCUMENT -> canonicalSignatureText(text)
            else -> text.toByteArray(Charsets.UTF_8)
        }

    /**
     * OpenPGP canonical text form for signature verification (RFC 4880):
     * line endings become CRLF and trailing spaces/tabs are removed per line.
     */
    private fun canonicalSignatureText(text: String): ByteArray {
        val normalized = text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\n", "\r\n")
        return normalized
            .split("\r\n")
            .joinToString("\r\n") { it.trimEnd(' ', '\t') }
            .toByteArray(Charsets.UTF_8)
    }

    private fun literalFileName(raw: String?): String {
        if (raw == null) return ""
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
        val builder = StringBuilder()
        for (char in base) {
            if (char.code < 0x20 || char.code == 0x7F) continue
            val candidate = builder.toString() + char
            if (candidate.encodeToByteArray().size > CryptoDefaults.PGP_LITERAL_FILE_NAME_BYTES) break
            builder.append(char)
        }
        return builder.toString()
    }

    private fun requireArmorSize(text: String) {
        if (text.length > CryptoDefaults.PGP_ARMOR_MAX_CHARS) {
            throw PgpFailure(AppError.PayloadTooLarge)
        }
    }

    private inline fun <T> attempt(block: () -> T): Outcome<T> = try {
        Outcome.Ok(block())
    } catch (e: PgpFailure) {
        Outcome.Err(e.error)
    } catch (e: PGPException) {
        cryptoFailure(e)
    } catch (e: GeneralSecurityException) {
        cryptoFailure(e)
    } catch (e: IOException) {
        cryptoFailure(e)
    } catch (e: RuntimeException) {
        // Cancellation must reach the surrounding coroutine untouched.
        if (e is CancellationException) throw e
        cryptoFailure(e)
    }

    private fun cryptoFailure(cause: Throwable): Outcome.Err {
        onFailure(cause)
        return Outcome.Err(AppError.CryptoFailure)
    }

    private companion object {
        const val BUFFER_BYTES = 1 shl 16

        val ENCRYPTION_ALGORITHMS = setOf(
            PublicKeyAlgorithmTags.RSA_GENERAL,
            PublicKeyAlgorithmTags.RSA_ENCRYPT,
            PublicKeyAlgorithmTags.ECDH,
        )
    }
}
