package de.notizen.core.crypto.internal

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import javax.crypto.AEADBadTagException

class CryptoPrimitivesTest {
    @Test
    fun pbkdf2MatchesKnownSha256Vector() {
        val derived = Pbkdf2.deriveKey(
            password = "password".toCharArray(),
            salt = "salt".encodeToByteArray(),
            iterations = 1,
            keyBytes = 32,
        )

        assertContentEquals(
            hex("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b"),
            derived,
        )
    }

    @Test
    fun hkdfMatchesRfc5869TestCaseOne() {
        val ikm = ByteArray(22) { 0x0b }
        val salt = hex("000102030405060708090a0b0c")
        val info = hex("f0f1f2f3f4f5f6f7f8f9")

        val okm = Hkdf.derive(ikm, salt, info, 42)

        assertContentEquals(
            hex(
                "3cb25f25faacd57a90434f64d0362f2a" +
                    "2d2d0a90cf1a5a4c5db02d56ecc4c5bf" +
                    "34007208d5b887185865",
            ),
            okm,
        )
    }

    @Test
    fun aesGcmRoundTripAndTamperDetection() {
        val key = ByteArray(32) { it.toByte() }
        val nonce = ByteArray(12) { (it + 1).toByte() }
        val aad = "vault-header".encodeToByteArray()
        val plaintext = "streng vertraulich".encodeToByteArray()

        val ciphertext = AesGcm.encrypt(key, nonce, plaintext, aad)
        assertContentEquals(plaintext, AesGcm.decrypt(key, nonce, ciphertext, aad))

        val tampered = ciphertext.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0x01).toByte()
        assertFailsWith<AEADBadTagException> {
            AesGcm.decrypt(key, nonce, tampered, aad)
        }
    }

    private fun hex(value: String): ByteArray {
        require(value.length % 2 == 0)
        return ByteArray(value.length / 2) { index ->
            value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}
