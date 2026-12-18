package de.notizen.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.notizen.core.crypto.pgp.BouncyCastlePgpEngine
import de.notizen.core.crypto.pgp.GeneratedPgpKey
import de.notizen.core.crypto.pgp.PgpAlgorithm
import de.notizen.core.crypto.pgp.PgpKeySpec
import de.notizen.core.model.KeyAlgorithm
import de.notizen.core.model.KeyInfo
import de.notizen.core.model.Outcome
import de.notizen.core.model.SignatureStatus
import de.notizen.core.model.SignatureVerification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Regression tests for the Android platform provider collision. Android ships
 * its own provider named "BC" without EC key generation and SHA digests, so
 * these tests fail immediately if the bundled Bouncy Castle is not registered
 * under its own provider name.
 */
@RunWith(AndroidJUnit4::class)
class PgpKeyGenerationTest {
    private val engine = BouncyCastlePgpEngine()
    private val passphrase = "testpass"

    @Test
    fun rsa2048KeyGenerationSucceeds() = assertKeyGeneration(PgpAlgorithm.RSA_2048)

    @Test(timeout = 180_000)
    fun rsa4096KeyGenerationSucceeds() = assertKeyGeneration(PgpAlgorithm.RSA_4096)

    @Test
    fun ecdsaP256KeyGenerationSucceeds() =
        assertKeyGeneration(PgpAlgorithm.ECDSA_P256, signAndVerify = true)

    @Test
    fun ecdsaP384KeyGenerationSucceeds() = assertKeyGeneration(PgpAlgorithm.ECDSA_P384)

    @Test
    fun ecdsaP521KeyGenerationSucceeds() = assertKeyGeneration(PgpAlgorithm.ECDSA_P521)

    private fun assertKeyGeneration(algorithm: PgpAlgorithm, signAndVerify: Boolean = false) {
        val chars = passphrase.toCharArray()
        try {
            val generated = engine.generateKey(
                PgpKeySpec(
                    userId = "Android Keygen Test <android@example.invalid>",
                    algorithm = algorithm,
                    passphrase = chars,
                ),
            )
            assertTrue("$algorithm: $generated", generated is Outcome.Ok<*>)
            val key = (generated as Outcome.Ok<GeneratedPgpKey>).value

            assertTrue(key.publicArmor.startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----"))
            assertTrue(key.secretArmor.startsWith("-----BEGIN PGP PRIVATE KEY BLOCK-----"))

            val parsed = engine.parseSecretKey(key.secretArmor)
            assertTrue("$algorithm parse: $parsed", parsed is Outcome.Ok<*>)
            val info = (parsed as Outcome.Ok<KeyInfo>).value

            assertEquals(algorithm.isRsa, info.algorithm == KeyAlgorithm.RSA)
            if (!algorithm.isRsa) {
                assertTrue("$algorithm has no encryption subkey", info.hasEncryptionSubkey)
            }

            if (signAndVerify) {
                val signature = engine.signText(key.secretArmor, chars, "Android Provider-Test")
                assertTrue("sign: $signature", signature is Outcome.Ok<*>)

                val verification = engine.verifyText(
                    publicArmor = key.publicArmor,
                    text = "Android Provider-Test",
                    signatureArmor = (signature as Outcome.Ok<String>).value,
                )
                assertTrue("verify: $verification", verification is Outcome.Ok<*>)
                val result = (verification as Outcome.Ok<SignatureVerification>).value
                assertEquals(SignatureStatus.VALID, result.status)
            }
        } finally {
            chars.fill('\u0000')
        }
    }
}
