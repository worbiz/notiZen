package de.notizen.core.data

import de.notizen.core.crypto.EncryptedPayload
import de.notizen.core.crypto.VaultSession
import de.notizen.core.crypto.pgp.GeneratedPgpKey
import de.notizen.core.crypto.pgp.PgpDecryption
import de.notizen.core.crypto.pgp.PgpEngine
import de.notizen.core.crypto.pgp.PgpKeySpec
import de.notizen.core.model.AppError
import de.notizen.core.model.KeyAlgorithm
import de.notizen.core.model.KeyInfo
import de.notizen.core.model.Outcome
import de.notizen.core.model.SignatureVerification
import de.notizen.core.model.TrustLevel
import de.notizen.db.Keys
import de.notizen.db.NotizenDatabase

/**
 * Stores OpenPGP keys in the app-private database.
 *
 * Public armor is stored verbatim; secret armor is encrypted with the vault
 * key through [VaultSession] before it touches the database. Trust levels and
 * usage timestamps are local metadata and are never exported.
 */
class PgpKeyRepository(
    private val database: NotizenDatabase,
    private val session: VaultSession,
    private val engine: PgpEngine,
    private val clock: () -> Long,
) {
    fun list(): Outcome<List<KeyInfo>> {
        val rows = try {
            database.keysQueries.selectAll().executeAsList()
        } catch (e: Exception) {
            return failure("Schlüssel konnten nicht gelesen werden", e)
        }
        val keys = ArrayList<KeyInfo>(rows.size)
        var corrupt = false
        for (row in rows) {
            try {
                keys += toKeyInfo(row)
            } catch (_: Exception) {
                corrupt = true
            }
        }
        if (keys.isEmpty() && corrupt && rows.isNotEmpty()) {
            return Outcome.Err(AppError.DatabaseCorrupt)
        }
        return Outcome.Ok(keys)
    }

    fun find(fingerprint: String): Outcome<KeyInfo> {
        val row = try {
            database.keysQueries.selectByFingerprint(normalize(fingerprint)).executeAsOneOrNull()
        } catch (e: Exception) {
            return failure("Schlüssel konnte nicht gelesen werden", e)
        }
        return if (row == null) {
            Outcome.Err(AppError.KeyNotFound(normalize(fingerprint)))
        } else {
            try {
                Outcome.Ok(toKeyInfo(row))
            } catch (_: Exception) {
                Outcome.Err(AppError.DatabaseCorrupt)
            }
        }
    }

    fun generate(spec: PgpKeySpec): Outcome<KeyInfo> {
        val generated = when (val result = engine.generateKey(spec)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return storeGenerated(generated, secret = true)
    }

    fun importPublic(armor: String): Outcome<KeyInfo> {
        val info = when (val result = engine.parsePublicKey(armor)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return store(info.copy(isSecret = false), publicArmor = armor, secretArmor = null)
    }

    fun importSecret(armor: String): Outcome<KeyInfo> {
        val info = when (val result = engine.parseSecretKey(armor)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        val publicArmor = when (val result = engine.extractPublicArmor(armor)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return store(info.copy(isSecret = true), publicArmor = publicArmor, secretArmor = armor)
    }

    fun publicArmor(fingerprint: String): Outcome<String> {
        val row = when (val result = rowOrOutcome(fingerprint)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return Outcome.Ok(row.public_key_armor)
    }

    /** Returns the passphrase-protected secret armor, decrypted from the vault. */
    fun secretArmor(fingerprint: String): Outcome<String> {
        val row = when (val result = rowOrOutcome(fingerprint)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        val nonce = row.secret_nonce
        val ciphertext = row.secret_ciphertext
        val revision = row.secret_revision
        if (nonce == null || ciphertext == null || revision == null) {
            return Outcome.Err(AppError.InvalidParameter("secretKey"))
        }
        return when (
            val result = session.decryptNotePayload(
                noteId = secretPurposeId(row.fingerprint),
                revision = revision,
                payload = EncryptedPayload(nonce, ciphertext),
            )
        ) {
            is Outcome.Ok -> {
                val armor = result.value.toString(Charsets.UTF_8)
                result.value.fill(0)
                Outcome.Ok(armor)
            }

            is Outcome.Err -> result
        }
    }

    fun setTrust(fingerprint: String, trust: TrustLevel): Outcome<Unit> {
        val key = normalize(fingerprint)
        return try {
            val changed = database.keysQueries.updateTrust(trust.name, key).value
            if (changed == 1L) Outcome.Ok(Unit) else Outcome.Err(AppError.KeyNotFound(key))
        } catch (e: Exception) {
            failure("Vertrauensstufe konnte nicht gespeichert werden", e)
        }
    }

    fun delete(fingerprint: String): Outcome<Unit> {
        val key = normalize(fingerprint)
        return try {
            val deleted = database.keysQueries.deleteByFingerprint(key).value
            if (deleted == 1L) Outcome.Ok(Unit) else Outcome.Err(AppError.KeyNotFound(key))
        } catch (e: Exception) {
            failure("Schlüssel konnte nicht gelöscht werden", e)
        }
    }

    fun encryptText(
        recipientFingerprints: List<String>,
        plaintext: String,
    ): Outcome<String> {
        val recipients = recipientFingerprints.map(::normalize).distinct()
        if (recipients.isEmpty()) return Outcome.Err(AppError.NoRecipients)

        val armors = ArrayList<String>(recipients.size)
        for (fingerprint in recipients) {
            when (val result = publicArmor(fingerprint)) {
                is Outcome.Ok -> armors += result.value
                is Outcome.Err -> return result
            }
        }
        return when (val result = engine.encryptText(armors, plaintext)) {
            is Outcome.Ok -> {
                recipients.forEach(::touch)
                Outcome.Ok(result.value)
            }

            is Outcome.Err -> result
        }
    }

    fun decryptText(
        fingerprint: String,
        passphrase: CharArray,
        ciphertext: String,
    ): Outcome<PgpDecryption> {
        val armor = when (val result = secretArmor(fingerprint)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return when (val result = engine.decryptText(armor, passphrase, ciphertext)) {
            is Outcome.Ok -> {
                touch(fingerprint)
                Outcome.Ok(result.value)
            }

            is Outcome.Err -> result
        }
    }

    fun encryptBytes(
        recipientFingerprints: List<String>,
        plaintext: ByteArray,
        fileName: String? = null,
    ): Outcome<ByteArray> {
        val recipients = recipientFingerprints.map(::normalize).distinct()
        if (recipients.isEmpty()) return Outcome.Err(AppError.NoRecipients)

        val armors = ArrayList<String>(recipients.size)
        for (fingerprint in recipients) {
            when (val result = publicArmor(fingerprint)) {
                is Outcome.Ok -> armors += result.value
                is Outcome.Err -> return result
            }
        }
        return when (val result = engine.encryptBytes(armors, plaintext, fileName)) {
            is Outcome.Ok -> {
                recipients.forEach(::touch)
                Outcome.Ok(result.value)
            }

            is Outcome.Err -> result
        }
    }

    fun decryptBytes(
        fingerprint: String,
        passphrase: CharArray,
        ciphertext: ByteArray,
    ): Outcome<PgpDecryption> {
        val armor = when (val result = secretArmor(fingerprint)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return when (val result = engine.decryptBytes(armor, passphrase, ciphertext)) {
            is Outcome.Ok -> {
                touch(fingerprint)
                Outcome.Ok(result.value)
            }

            is Outcome.Err -> result
        }
    }

    fun signText(
        fingerprint: String,
        passphrase: CharArray,
        text: String,
    ): Outcome<String> {
        val armor = when (val result = secretArmor(fingerprint)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return when (val result = engine.signText(armor, passphrase, text)) {
            is Outcome.Ok -> {
                touch(fingerprint)
                Outcome.Ok(result.value)
            }

            is Outcome.Err -> result
        }
    }

    fun verifyText(
        signerFingerprint: String,
        text: String,
        signature: String,
    ): Outcome<SignatureVerification> {
        val row = when (val result = rowOrOutcome(signerFingerprint)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return when (val result = engine.verifyText(row.public_key_armor, text, signature)) {
            is Outcome.Ok -> {
                val trust = trustOf(row)
                touch(row.fingerprint)
                Outcome.Ok(result.value.copy(trust = trust))
            }

            is Outcome.Err -> result
        }
    }

    // ------------------------------------------------------------- internals

    private fun storeGenerated(
        generated: GeneratedPgpKey,
        secret: Boolean,
    ): Outcome<KeyInfo> {
        val info = when (val result = engine.parseSecretKey(generated.secretArmor)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return store(
            info = info.copy(isSecret = secret),
            publicArmor = generated.publicArmor,
            secretArmor = generated.secretArmor,
        )
    }

    private fun store(
        info: KeyInfo,
        publicArmor: String,
        secretArmor: String?,
    ): Outcome<KeyInfo> {
        return try {
            val existing = database.keysQueries
                .selectByFingerprint(info.fingerprint)
                .executeAsOneOrNull()
            if (existing == null) {
                val secret = if (secretArmor != null) {
                    when (val result = encryptSecret(info.fingerprint, secretArmor, revision = 1L)) {
                        is Outcome.Ok -> result.value
                        is Outcome.Err -> return result
                    }
                } else {
                    null
                }
                database.keysQueries.insert(
                    fingerprint = info.fingerprint,
                    key_id = info.keyId,
                    is_secret = if (secret != null) 1L else 0L,
                    algorithm = info.algorithm.name,
                    parameter = info.parameter,
                    user_ids = encodeUserIds(info.userIds),
                    can_sign = info.canSign.oneOrZero(),
                    can_encrypt = info.canEncrypt.oneOrZero(),
                    can_certify = info.canCertify.oneOrZero(),
                    has_encryption_subkey = info.hasEncryptionSubkey.oneOrZero(),
                    created_at = info.createdAtEpochMillis,
                    expires_at = info.expiresAtEpochMillis,
                    revoked_at = info.revokedAtEpochMillis,
                    trust = info.trust.name,
                    public_key_armor = publicArmor,
                    secret_nonce = secret?.nonce,
                    secret_ciphertext = secret?.ciphertext,
                    secret_revision = secret?.revision,
                    last_used_at = null,
                )
            } else {
                database.keysQueries.updateMetadata(
                    key_id = info.keyId,
                    algorithm = info.algorithm.name,
                    parameter = info.parameter,
                    user_ids = encodeUserIds(info.userIds),
                    can_sign = info.canSign.oneOrZero(),
                    can_encrypt = info.canEncrypt.oneOrZero(),
                    can_certify = info.canCertify.oneOrZero(),
                    has_encryption_subkey = info.hasEncryptionSubkey.oneOrZero(),
                    created_at = info.createdAtEpochMillis,
                    expires_at = info.expiresAtEpochMillis,
                    revoked_at = info.revokedAtEpochMillis,
                    public_key_armor = publicArmor,
                    fingerprint = info.fingerprint,
                )
                if (secretArmor != null) {
                    val revision = (existing.secret_revision ?: 0L) + 1L
                    val secret = when (val result = encryptSecret(info.fingerprint, secretArmor, revision)) {
                        is Outcome.Ok -> result.value
                        is Outcome.Err -> return result
                    }
                    database.keysQueries.updateSecret(
                        nonce = secret.nonce,
                        ciphertext = secret.ciphertext,
                        revision = secret.revision,
                        fingerprint = info.fingerprint,
                    )
                }
            }

            val stored = database.keysQueries
                .selectByFingerprint(info.fingerprint)
                .executeAsOneOrNull()
            if (stored == null) {
                Outcome.Err(AppError.DatabaseCorrupt)
            } else {
                Outcome.Ok(toKeyInfo(stored))
            }
        } catch (e: Exception) {
            failure("Schlüssel konnte nicht gespeichert werden", e)
        }
    }

    private fun encryptSecret(
        fingerprint: String,
        armor: String,
        revision: Long,
    ): Outcome<SecretPayload> {
        val bytes = armor.toByteArray(Charsets.UTF_8)
        return try {
            when (
                val result = session.encryptNotePayload(
                    noteId = secretPurposeId(fingerprint),
                    revision = revision,
                    plaintext = bytes,
                )
            ) {
                is Outcome.Ok -> Outcome.Ok(
                    SecretPayload(
                        nonce = result.value.nonce,
                        ciphertext = result.value.ciphertext,
                        revision = revision,
                    ),
                )

                is Outcome.Err -> result
            }
        } finally {
            bytes.fill(0)
        }
    }

    private fun rowOrOutcome(fingerprint: String): Outcome<Keys> {
        val row = try {
            database.keysQueries.selectByFingerprint(normalize(fingerprint)).executeAsOneOrNull()
        } catch (e: Exception) {
            return failure("Schlüssel konnte nicht gelesen werden", e)
        }
        return if (row == null) {
            Outcome.Err(AppError.KeyNotFound(normalize(fingerprint)))
        } else {
            Outcome.Ok(row)
        }
    }

    private fun touch(fingerprint: String) {
        try {
            database.keysQueries.updateLastUsed(
                last_used_at = clock(),
                fingerprint = normalize(fingerprint),
            )
        } catch (_: Exception) {
            // Usage metadata is best effort and must never fail an operation.
        }
    }

    private fun toKeyInfo(row: Keys): KeyInfo = KeyInfo(
        fingerprint = row.fingerprint,
        keyId = row.key_id,
        algorithm = when (row.algorithm) {
            KeyAlgorithm.RSA.name -> KeyAlgorithm.RSA
            KeyAlgorithm.ECDSA_ECDH.name -> KeyAlgorithm.ECDSA_ECDH
            else -> throw IllegalArgumentException("Unknown algorithm: ${row.algorithm}")
        },
        parameter = row.parameter,
        userIds = decodeUserIds(row.user_ids),
        canSign = row.can_sign == 1L,
        canEncrypt = row.can_encrypt == 1L,
        canCertify = row.can_certify == 1L,
        hasEncryptionSubkey = row.has_encryption_subkey == 1L,
        isSecret = row.is_secret == 1L,
        createdAtEpochMillis = row.created_at,
        expiresAtEpochMillis = row.expires_at,
        revokedAtEpochMillis = row.revoked_at,
        trust = trustOf(row),
    )

    private fun trustOf(row: Keys): TrustLevel =
        TrustLevel.entries.firstOrNull { it.name == row.trust } ?: TrustLevel.UNKNOWN

    private fun normalize(fingerprint: String): String = fingerprint.trim().uppercase()

    private fun secretPurposeId(fingerprint: String): String =
        SECRET_PURPOSE_PREFIX + fingerprint

    private fun encodeUserIds(userIds: List<String>): String =
        userIds.joinToString(SEPARATOR) { hex(it.encodeToByteArray()) }

    private fun decodeUserIds(encoded: String): List<String> {
        if (encoded.isEmpty()) return emptyList()
        return encoded.split(SEPARATOR).map { String(unhex(it), Charsets.UTF_8) }
    }

    private fun hex(bytes: ByteArray): String {
        val digits = "0123456789abcdef"
        val out = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            out.append(digits[value ushr 4])
            out.append(digits[value and 0x0F])
        }
        return out.toString()
    }

    private fun unhex(text: String): ByteArray {
        if (text.length % 2 != 0) throw IllegalArgumentException("odd hex length")
        val out = ByteArray(text.length / 2)
        for (index in out.indices) {
            val high = hexDigit(text[index * 2])
            val low = hexDigit(text[index * 2 + 1])
            if (high < 0 || low < 0) throw IllegalArgumentException("invalid hex")
            out[index] = ((high shl 4) or low).toByte()
        }
        return out
    }

    private fun hexDigit(char: Char): Int = when (char) {
        in '0'..'9' -> char - '0'
        in 'a'..'f' -> char - 'a' + 10
        in 'A'..'F' -> char - 'A' + 10
        else -> -1
    }

    private fun Boolean.oneOrZero(): Long = if (this) 1L else 0L

    private fun <T> failure(message: String, error: Exception): Outcome<T> =
        Outcome.Err(AppError.Io("$message: ${error.message}"))

    private class SecretPayload(
        val nonce: ByteArray,
        val ciphertext: ByteArray,
        val revision: Long,
    )

    private companion object {
        const val SECRET_PURPOSE_PREFIX = "pgp-key/"
        const val SEPARATOR = ","
    }
}
