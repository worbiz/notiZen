package de.notizen.core.crypto.pgp

import de.notizen.core.model.AppError
import de.notizen.core.model.KeyAlgorithm
import de.notizen.core.model.Outcome
import de.notizen.core.model.SignatureStatus
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.fail
import org.bouncycastle.bcpg.BCPGOutputStream
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPSignatureGenerator
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPContentSignerBuilder
import java.io.ByteArrayOutputStream

class BouncyCastlePgpEngineTest {

    @Test
    fun rsaKeyGenerationProducesUsableMetadata() {
        val public = ok(engine.parsePublicKey(rsaKey.publicArmor))
        val secret = ok(engine.parseSecretKey(rsaKey.secretArmor))

        assertEquals(KeyAlgorithm.RSA, public.algorithm)
        assertEquals("RSA 2048", public.parameter)
        assertEquals(listOf(IDENTITY_RSA), public.userIds)
        assertTrue(public.canSign)
        assertTrue(public.canEncrypt)
        assertTrue(public.canCertify)
        assertTrue(!public.hasEncryptionSubkey)
        assertTrue(!public.isSecret)
        assertNull(public.expiresAtEpochMillis)
        assertNull(public.revokedAtEpochMillis)
        assertEquals(40, public.fingerprint.length)

        assertEquals(public.fingerprint, secret.fingerprint)
        assertEquals(public.keyId, secret.keyId)
        assertTrue(secret.isSecret)
    }

    @Test
    fun ecdsaKeyGenerationAddsEncryptionSubkey() {
        val public = ok(engine.parsePublicKey(ecKey.publicArmor))

        assertEquals(KeyAlgorithm.ECDSA_ECDH, public.algorithm)
        assertEquals("ECDSA P-256", public.parameter)
        assertTrue(public.canSign)
        assertTrue(public.canEncrypt)
        assertTrue(public.hasEncryptionSubkey)
        assertTrue(!public.isSecret)
    }

    @Test
    fun secretArmorIsRejectedWhenParsedAsPublicOnlyUseCase() {
        val error = error(engine.parseSecretKey(rsaKey.publicArmor))
        assertIs<AppError.InvalidParameter>(error)
        assertEquals("secretKey", error.name)
    }

    @Test
    fun publicPartCanBeExtractedFromSecretArmor() {
        val fromSecret = ok(engine.parsePublicKey(rsaKey.secretArmor))
        val fromPublic = ok(engine.parsePublicKey(rsaKey.publicArmor))
        assertEquals(fromPublic.fingerprint, fromSecret.fingerprint)
    }

    @Test
    fun textEncryptionRoundTripWithRsa() {
        val plaintext = "Vertraulich: äöü ß €"
        val ciphertext = ok(engine.encryptText(listOf(rsaKey.publicArmor), plaintext))
        assertTrue(ciphertext.startsWith("-----BEGIN PGP MESSAGE-----"))

        val decrypted = ok(engine.decryptText(rsaKey.secretArmor, PASSPHRASE, ciphertext))
        assertEquals(plaintext, decrypted.plaintext.toString(Charsets.UTF_8))
    }

    @Test
    fun textEncryptionRoundTripWithEcdsa() {
        val plaintext = "ECDSA nutzt den ECDH-Subkey"
        val ciphertext = ok(engine.encryptText(listOf(ecKey.publicArmor), plaintext))

        val decrypted = ok(engine.decryptText(ecKey.secretArmor, PASSPHRASE, ciphertext))
        assertEquals(plaintext, decrypted.plaintext.toString(Charsets.UTF_8))
    }

    @Test
    fun encryptionWithoutRecipientsFails() {
        assertEquals(AppError.NoRecipients, error(engine.encryptText(emptyList(), "Hallo")))
    }

    @Test
    fun wrongPassphraseIsReported() {
        val ciphertext = ok(engine.encryptText(listOf(rsaKey.publicArmor), "Hallo"))
        val result = engine.decryptText(rsaKey.secretArmor, "falsch falsch".toCharArray(), ciphertext)
        assertEquals(AppError.WrongPassphrase, error(result))
    }

    @Test
    fun ciphertextForAnotherKeyIsRejected() {
        val ciphertext = ok(engine.encryptText(listOf(rsaKey.publicArmor), "Hallo"))
        assertEquals(
            AppError.NoMatchingSecretKey,
            error(engine.decryptText(ecKey.secretArmor, PASSPHRASE, ciphertext)),
        )
    }

    @Test
    fun tamperedCiphertextFails() {
        val ciphertext = ok(engine.encryptText(listOf(rsaKey.publicArmor), "Hallo"))
        val tampered = tamperArmor(ciphertext)
        val result = engine.decryptText(rsaKey.secretArmor, PASSPHRASE, tampered)
        assertIs<Outcome.Err>(result)
    }

    @Test
    fun signAndVerifyRoundTrip() {
        val text = "notiZen Signaturtest"
        val signature = ok(engine.signText(rsaKey.secretArmor, PASSPHRASE, text))
        assertTrue(signature.startsWith("-----BEGIN PGP SIGNATURE-----"))

        val verification = ok(engine.verifyText(rsaKey.publicArmor, text, signature))
        assertEquals(SignatureStatus.VALID, verification.status)
        assertEquals(ok(engine.parsePublicKey(rsaKey.publicArmor)).fingerprint, verification.signerFingerprint)
        assertEquals("SHA-256", verification.hashAlgorithm)
        assertEquals(IDENTITY_RSA, verification.signerUserId)
    }

    @Test
    fun modifiedTextInvalidatesSignature() {
        val signature = ok(engine.signText(rsaKey.secretArmor, PASSPHRASE, "Original"))
        val verification = ok(engine.verifyText(rsaKey.publicArmor, "Manipuliert", signature))
        assertEquals(SignatureStatus.INVALID, verification.status)
    }

    @Test
    fun canonicalTextSignatureAcceptsUnixLineEndings() {
        val signed = "Hallo\r\nWelt \t\r\n"
        val verifyAs = "Hallo\nWelt\n"
        val signature = signCanonicalText(rsaKey.secretArmor, PASSPHRASE, signed)
        val verification = ok(engine.verifyText(rsaKey.publicArmor, verifyAs, signature))
        assertEquals(SignatureStatus.VALID, verification.status)
    }

    @Test
    fun signatureWithoutMatchingKeyReportsUnknownKey() {
        val signature = ok(engine.signText(rsaKey.secretArmor, PASSPHRASE, "Original"))
        val verification = ok(engine.verifyText(ecKey.publicArmor, "Original", signature))
        assertEquals(SignatureStatus.UNKNOWN_KEY, verification.status)
        assertNull(verification.signerFingerprint)
        assertEquals(ok(engine.parsePublicKey(rsaKey.publicArmor)).keyId, verification.keyId)
    }

    @Test
    fun binaryRoundTripProducesBinaryMessage() {
        val payload = ByteArray(4096) { (it % 251).toByte() }
        val encrypted = ok(engine.encryptBytes(listOf(ecKey.publicArmor), payload))
        assertTrue(encrypted.isNotEmpty())
        assertTrue(encrypted[0] != '-'.code.toByte())

        val decrypted = ok(engine.decryptBytes(ecKey.secretArmor, PASSPHRASE, encrypted))
        assertContentEquals(payload, decrypted.plaintext)
    }

    @Test
    fun binaryFileNameSurvivesRoundTrip() {
        val payload = "Dateiinhalt äöü".encodeToByteArray()
        val encrypted = ok(
            engine.encryptBytes(listOf(ecKey.publicArmor), payload, "bericht 2026.pdf"),
        )
        val decrypted = ok(engine.decryptBytes(ecKey.secretArmor, PASSPHRASE, encrypted))
        assertEquals("bericht 2026.pdf", decrypted.fileName)
        assertContentEquals(payload, decrypted.plaintext)
    }

    @Test
    fun binaryFileNameIsReducedToBaseName() {
        val encrypted = ok(
            engine.encryptBytes(listOf(ecKey.publicArmor), ByteArray(3), "../../etc/passwd"),
        )
        val decrypted = ok(engine.decryptBytes(ecKey.secretArmor, PASSPHRASE, encrypted))
        assertEquals("passwd", decrypted.fileName)
    }

    @Test
    fun textDecryptionHasNoFileName() {
        val encrypted = ok(engine.encryptText(listOf(ecKey.publicArmor), "Hallo"))
        val decrypted = ok(engine.decryptText(ecKey.secretArmor, PASSPHRASE, encrypted))
        assertNull(decrypted.fileName)
    }

    @Test
    fun extractPublicArmorRemovesPrivateMaterial() {
        val public = ok(engine.extractPublicArmor(ecKey.secretArmor))
        assertTrue(public.contains("PUBLIC KEY"))
        assertFalse(public.contains("PRIVATE KEY"))
        ok(engine.parsePublicKey(public))
    }

    @Test
    fun armoredBinaryMessageIsDecryptable() {
        val plaintext = "auch Armor geht"
        val armored = ok(engine.encryptText(listOf(ecKey.publicArmor), plaintext))
        val decrypted = ok(
            engine.decryptBytes(
                ecKey.secretArmor,
                PASSPHRASE,
                armored.toByteArray(Charsets.UTF_8),
            ),
        )
        assertEquals(plaintext, decrypted.plaintext.toString(Charsets.UTF_8))
    }

    @Test
    fun tooShortPassphraseIsRejected() {
        val result = engine.generateKey(
            PgpKeySpec("Kurz <kurz@example.org>", PgpAlgorithm.ECDSA_P256, "kurz".toCharArray()),
        )
        assertEquals(AppError.PasswordTooShort(8), error(result))
    }

    @Test
    fun emptyUserIdIsRejected() {
        val result = engine.generateKey(
            PgpKeySpec("   ", PgpAlgorithm.ECDSA_P256, PASSPHRASE),
        )
        assertIs<AppError.InvalidParameter>(error(result))
    }

    @Test
    fun malformedArmorFailsGracefully() {
        assertIs<Outcome.Err>(engine.parsePublicKey("kein Schlüssel"))
        assertIs<Outcome.Err>(engine.parsePublicKey(rsaKey.publicArmor.take(rsaKey.publicArmor.length / 3)))
    }

    private fun signCanonicalText(secretArmor: String, passphrase: CharArray, text: String): String {
        val material = PgpSupport.parseKeyMaterial(secretArmor)
        val signingKey = material.secretKeys.first { it.isSigningKey }
        val privateKey = PgpSupport.extractPrivateKey(signingKey, passphrase)
        val generator = PGPSignatureGenerator(
            JcaPGPContentSignerBuilder(signingKey.publicKey.algorithm, HashAlgorithmTags.SHA256)
                .setProvider(PgpSupport.PROVIDER),
        )
        generator.init(PGPSignature.CANONICAL_TEXT_DOCUMENT, privateKey)
        val canonical = text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\n", "\r\n")
            .split("\r\n")
            .joinToString("\r\n") { it.trimEnd(' ', '\t') }
            .toByteArray(Charsets.UTF_8)
        generator.update(canonical)
        val signature = generator.generate()
        return PgpSupport.armor { out -> BCPGOutputStream(out).use { signature.encode(it) } }
    }

    private fun tamperArmor(armor: String): String {
        val lines = armor.lines().toMutableList()
        val bodyIndex = lines.indexOfFirst { line ->
            line.isNotBlank() && !line.startsWith("-----") && !line.contains(':')
        }
        val line = lines[bodyIndex]
        val replacement = if (line.first() == 'A') 'B' else 'A'
        lines[bodyIndex] = replacement + line.drop(1)
        return lines.joinToString("\n")
    }

    private fun <T> ok(outcome: Outcome<T>): T = when (outcome) {
        is Outcome.Ok -> outcome.value
        is Outcome.Err -> fail("Erwartet Ok, war ${outcome.error}")
    }

    private fun <T> error(outcome: Outcome<T>): AppError = when (outcome) {
        is Outcome.Ok -> fail("Erwartet Fehler, war Ok")
        is Outcome.Err -> outcome.error
    }

    private companion object {
        const val IDENTITY_RSA = "Test RSA <rsa@example.org>"
        const val IDENTITY_EC = "Test EC <ec@example.org>"

        val PASSPHRASE = "streng geheim 123".toCharArray()

        val engine = BouncyCastlePgpEngine()

        val rsaKey: GeneratedPgpKey by lazy {
            when (val result = engine.generateKey(
                PgpKeySpec(IDENTITY_RSA, PgpAlgorithm.RSA_2048, PASSPHRASE),
            )) {
                is Outcome.Ok -> result.value
                is Outcome.Err -> fail("RSA-Testschlüssel konnte nicht erzeugt werden: ${result.error}")
            }
        }

        val ecKey: GeneratedPgpKey by lazy {
            when (val result = engine.generateKey(
                PgpKeySpec(IDENTITY_EC, PgpAlgorithm.ECDSA_P256, PASSPHRASE),
            )) {
                is Outcome.Ok -> result.value
                is Outcome.Err -> fail("ECDSA-Testschlüssel konnte nicht erzeugt werden: ${result.error}")
            }
        }
    }
}
