package de.notizen.core.crypto.internal

import de.notizen.core.crypto.CryptoDefaults
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal object AesGcm {
    fun encrypt(
        key: ByteArray,
        nonce: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray,
    ): ByteArray {
        require(key.size == CryptoDefaults.VAULT_KEY_BYTES) { "AES-256 key required" }
        require(nonce.size == CryptoDefaults.GCM_NONCE_BYTES) { "invalid GCM nonce" }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(CryptoDefaults.GCM_TAG_BITS, nonce),
        )
        cipher.updateAAD(aad)
        return cipher.doFinal(plaintext)
    }

    fun decrypt(
        key: ByteArray,
        nonce: ByteArray,
        ciphertext: ByteArray,
        aad: ByteArray,
    ): ByteArray {
        require(key.size == CryptoDefaults.VAULT_KEY_BYTES) { "AES-256 key required" }
        require(nonce.size == CryptoDefaults.GCM_NONCE_BYTES) { "invalid GCM nonce" }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(CryptoDefaults.GCM_TAG_BITS, nonce),
        )
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }
}

internal fun randomBytes(random: SecureRandom, size: Int): ByteArray =
    ByteArray(size).also(random::nextBytes)

internal fun ByteArray.wipe() {
    fill(0)
}
