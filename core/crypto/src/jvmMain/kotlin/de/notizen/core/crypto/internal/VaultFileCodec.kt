package de.notizen.core.crypto.internal

import de.notizen.core.crypto.CryptoDefaults
import de.notizen.core.crypto.VaultFormat
import de.notizen.core.model.AppError
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal data class VaultFileHeader(
    val formatVersion: Int,
    val kdfId: Int,
    val pbkdf2Iterations: Int,
    val salt: ByteArray,
    val createdAtEpochMillis: Long,
)

internal data class ParsedVaultFile(
    val header: VaultFileHeader,
    val nonce: ByteArray,
    val wrappedKey: ByteArray,
    val aad: ByteArray,
)

internal class VaultFormatException(val error: AppError) : Exception(error.toString())

/**
 * Fixed-size, versioned vault container.
 *
 * Layout (all integers big-endian):
 * magic[8], formatVersion:Int, kdfId:Int, iterations:Int, salt[32],
 * createdAt:Long, nonce[12], wrappedKeyLength:Int, wrappedKey[48].
 *
 * The bytes from magic through createdAt are used as AES-GCM additional
 * authenticated data. This binds the KDF parameters and creation time to the
 * wrapped vault key.
 */
internal object VaultFileCodec {
    private val MAGIC = byteArrayOf(
        0x4E, 0x5A, 0x56, 0x41, 0x55, 0x4C, 0x54, 0x00, // "NZVAULT\0"
    )

    fun aadFor(header: VaultFileHeader): ByteArray {
        require(header.formatVersion == VaultFormat.VERSION)
        require(header.kdfId == VaultFormat.KDF_PBKDF2_HMAC_SHA256)
        require(
            header.pbkdf2Iterations in
                CryptoDefaults.PBKDF2_MIN_ITERATIONS..CryptoDefaults.PBKDF2_MAX_ITERATIONS,
        )
        require(header.salt.size == CryptoDefaults.SALT_BYTES)
        require(header.createdAtEpochMillis > 0)

        return ByteBuffer.allocate(VaultFormat.AAD_BYTES)
            .order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC)
            .putInt(header.formatVersion)
            .putInt(header.kdfId)
            .putInt(header.pbkdf2Iterations)
            .put(header.salt)
            .putLong(header.createdAtEpochMillis)
            .array()
    }

    fun encode(
        header: VaultFileHeader,
        nonce: ByteArray,
        wrappedKey: ByteArray,
    ): ByteArray {
        require(header.formatVersion == VaultFormat.VERSION)
        require(header.kdfId == VaultFormat.KDF_PBKDF2_HMAC_SHA256)
        require(
            header.pbkdf2Iterations in
                CryptoDefaults.PBKDF2_MIN_ITERATIONS..CryptoDefaults.PBKDF2_MAX_ITERATIONS,
        )
        require(header.salt.size == CryptoDefaults.SALT_BYTES)
        require(header.createdAtEpochMillis > 0)
        require(nonce.size == CryptoDefaults.GCM_NONCE_BYTES)
        require(wrappedKey.size == CryptoDefaults.WRAPPED_VAULT_KEY_BYTES)

        val buffer = ByteBuffer.allocate(VaultFormat.MIN_FILE_BYTES)
            .order(ByteOrder.BIG_ENDIAN)
        buffer.put(MAGIC)
        buffer.putInt(header.formatVersion)
        buffer.putInt(header.kdfId)
        buffer.putInt(header.pbkdf2Iterations)
        buffer.put(header.salt)
        buffer.putLong(header.createdAtEpochMillis)
        buffer.put(nonce)
        buffer.putInt(wrappedKey.size)
        buffer.put(wrappedKey)
        check(!buffer.hasRemaining()) { "vault file size mismatch" }
        return buffer.array()
    }

    fun decode(bytes: ByteArray): ParsedVaultFile {
        if (bytes.size != VaultFormat.MIN_FILE_BYTES) {
            throw VaultFormatException(AppError.InvalidVaultFormat)
        }

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val magic = ByteArray(MAGIC.size)
        buffer.get(magic)
        if (!magic.contentEquals(MAGIC)) {
            throw VaultFormatException(AppError.InvalidVaultFormat)
        }

        val formatVersion = buffer.int
        if (formatVersion != VaultFormat.VERSION) {
            throw VaultFormatException(AppError.UnsupportedVaultVersion(formatVersion))
        }

        val kdfId = buffer.int
        if (kdfId != VaultFormat.KDF_PBKDF2_HMAC_SHA256) {
            throw VaultFormatException(AppError.InvalidVaultFormat)
        }

        val iterations = buffer.int
        if (iterations !in CryptoDefaults.PBKDF2_MIN_ITERATIONS..CryptoDefaults.PBKDF2_MAX_ITERATIONS) {
            throw VaultFormatException(AppError.InvalidVaultFormat)
        }

        val salt = ByteArray(CryptoDefaults.SALT_BYTES)
        buffer.get(salt)
        val createdAt = buffer.long
        if (createdAt <= 0) {
            throw VaultFormatException(AppError.InvalidVaultFormat)
        }

        val nonce = ByteArray(CryptoDefaults.GCM_NONCE_BYTES)
        buffer.get(nonce)
        val wrappedKeyLength = buffer.int
        if (wrappedKeyLength != CryptoDefaults.WRAPPED_VAULT_KEY_BYTES ||
            buffer.remaining() != wrappedKeyLength
        ) {
            throw VaultFormatException(AppError.InvalidVaultFormat)
        }

        val wrappedKey = ByteArray(wrappedKeyLength)
        buffer.get(wrappedKey)
        val header = VaultFileHeader(
            formatVersion = formatVersion,
            kdfId = kdfId,
            pbkdf2Iterations = iterations,
            salt = salt,
            createdAtEpochMillis = createdAt,
        )
        val aad = bytes.copyOfRange(0, VaultFormat.AAD_BYTES)
        return ParsedVaultFile(header, nonce, wrappedKey, aad)
    }
}
