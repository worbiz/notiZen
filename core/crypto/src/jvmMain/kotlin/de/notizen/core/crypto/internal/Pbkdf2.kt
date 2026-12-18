package de.notizen.core.crypto.internal

import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.PKCS5S2ParametersGenerator
import org.bouncycastle.crypto.params.KeyParameter
import java.nio.CharBuffer

/**
 * PBKDF2-HMAC-SHA256. Bouncy Castle is used directly so the result does not
 * depend on the JCA provider installed on the device.
 */
internal object Pbkdf2 {
    fun deriveKey(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        keyBytes: Int,
    ): ByteArray {
        require(iterations > 0) { "iterations must be positive" }
        require(keyBytes > 0) { "keyBytes must be positive" }

        val passwordBytes = encodeUtf8(password)
        try {
            val generator = PKCS5S2ParametersGenerator(SHA256Digest())
            generator.init(passwordBytes, salt, iterations)
            val parameters = generator.generateDerivedParameters(keyBytes * 8) as KeyParameter
            val derived = parameters.key
            return derived.copyOf().also { derived.fill(0) }
        } finally {
            passwordBytes.wipe()
        }
    }

    private fun encodeUtf8(password: CharArray): ByteArray {
        val buffer = Charsets.UTF_8.newEncoder().encode(CharBuffer.wrap(password))
        return try {
            ByteArray(buffer.remaining()).also { buffer.get(it) }
        } finally {
            if (buffer.hasArray()) buffer.array().fill(0)
        }
    }
}
