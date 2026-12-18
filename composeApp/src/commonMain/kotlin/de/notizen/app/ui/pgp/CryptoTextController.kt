package de.notizen.app.ui.pgp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.notizen.core.crypto.pgp.PgpDecryption
import de.notizen.core.data.PgpKeyRepository
import de.notizen.core.model.Outcome
import de.notizen.core.model.SignatureVerification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State of the "Verschlüsseln" tab. */
data class EncryptTextState(
    val recipientFingerprint: String? = null,
    val input: String = "",
    val output: String = "",
    val busy: Boolean = false,
)

/** State of the "Entschlüsseln" tab. */
data class DecryptTextState(
    val keyFingerprint: String? = null,
    val passphrase: String = "",
    val ciphertext: String = "",
    val plaintext: String = "",
    val signerInfo: String? = null,
    val busy: Boolean = false,
)

/** State of the "Signieren" tab. */
data class SignTextState(
    val keyFingerprint: String? = null,
    val passphrase: String = "",
    val text: String = "",
    val signature: String = "",
    val busy: Boolean = false,
)

/** State of the "Prüfen" tab. */
data class VerifyTextState(
    val keyFingerprint: String? = null,
    val text: String = "",
    val signature: String = "",
    val verification: SignatureVerification? = null,
    val busy: Boolean = false,
)

/** Text based OpenPGP operations for [CryptoScreen]. */
class CryptoTextController(
    private val repository: PgpKeyRepository,
    private val scope: CoroutineScope,
    private val onNotice: (String) -> Unit,
) {
    var encrypt by mutableStateOf(EncryptTextState())
        private set
    var decrypt by mutableStateOf(DecryptTextState())
        private set
    var sign by mutableStateOf(SignTextState())
        private set
    var verify by mutableStateOf(VerifyTextState())
        private set

    fun setEncryptRecipient(fingerprint: String) {
        encrypt = encrypt.copy(recipientFingerprint = fingerprint)
    }

    fun setEncryptInput(value: String) {
        encrypt = encrypt.copy(input = value)
    }

    fun encryptText() {
        val state = encrypt
        if (state.busy) return
        val recipient = state.recipientFingerprint
        if (recipient == null) {
            onNotice("Bitte einen Empfänger wählen.")
            return
        }
        if (state.input.isEmpty()) {
            onNotice("Bitte einen Text eingeben.")
            return
        }
        encrypt = state.copy(busy = true)
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                repository.encryptText(listOf(recipient), state.input)
            }
            encrypt = when (result) {
                is Outcome.Ok -> encrypt.copy(busy = false, output = result.value)
                is Outcome.Err -> {
                    onNotice(pgpErrorText(result.error))
                    encrypt.copy(busy = false)
                }
            }
        }
    }

    fun setDecryptKey(fingerprint: String) {
        decrypt = decrypt.copy(keyFingerprint = fingerprint)
    }

    fun setDecryptPassphrase(value: String) {
        decrypt = decrypt.copy(passphrase = value)
    }

    fun setDecryptCiphertext(value: String) {
        decrypt = decrypt.copy(ciphertext = value)
    }

    fun decryptText() {
        val state = decrypt
        if (state.busy) return
        val key = state.keyFingerprint
        if (key == null) {
            onNotice("Bitte einen privaten Schlüssel wählen.")
            return
        }
        if (state.ciphertext.isBlank()) {
            onNotice("Bitte die verschlüsselte Nachricht einfügen.")
            return
        }
        val chars = state.passphrase.toCharArray()
        decrypt = state.copy(busy = true)
        scope.launch {
            val result = try {
                withContext(Dispatchers.Default) {
                    repository.decryptText(key, chars, state.ciphertext.trim())
                }
            } finally {
                chars.fill('\u0000')
            }
            decrypt = when (result) {
                is Outcome.Ok -> decrypt.copy(
                    busy = false,
                    passphrase = "",
                    plaintext = result.value.plaintext.toString(Charsets.UTF_8),
                    signerInfo = signerInfo(result.value),
                )

                is Outcome.Err -> {
                    onNotice(pgpErrorText(result.error))
                    decrypt.copy(busy = false)
                }
            }
        }
    }

    fun setSignKey(fingerprint: String) {
        sign = sign.copy(keyFingerprint = fingerprint)
    }

    fun setSignPassphrase(value: String) {
        sign = sign.copy(passphrase = value)
    }

    fun setSignText(value: String) {
        sign = sign.copy(text = value)
    }

    fun signText() {
        val state = sign
        if (state.busy) return
        val key = state.keyFingerprint
        if (key == null) {
            onNotice("Bitte einen privaten Schlüssel wählen.")
            return
        }
        if (state.text.isEmpty()) {
            onNotice("Bitte einen Text eingeben.")
            return
        }
        val chars = state.passphrase.toCharArray()
        sign = state.copy(busy = true)
        scope.launch {
            val result = try {
                withContext(Dispatchers.Default) { repository.signText(key, chars, state.text) }
            } finally {
                chars.fill('\u0000')
            }
            sign = when (result) {
                is Outcome.Ok -> sign.copy(busy = false, passphrase = "", signature = result.value)
                is Outcome.Err -> {
                    onNotice(pgpErrorText(result.error))
                    sign.copy(busy = false)
                }
            }
        }
    }

    fun setVerifyKey(fingerprint: String) {
        verify = verify.copy(keyFingerprint = fingerprint)
    }

    fun setVerifyText(value: String) {
        verify = verify.copy(text = value)
    }

    fun setVerifySignature(value: String) {
        verify = verify.copy(signature = value)
    }

    fun verifyText() {
        val state = verify
        if (state.busy) return
        val key = state.keyFingerprint
        if (key == null) {
            onNotice("Bitte den Schlüssel des Absenders wählen.")
            return
        }
        if (state.text.isEmpty() || state.signature.isBlank()) {
            onNotice("Bitte Text und Signatur angeben.")
            return
        }
        verify = state.copy(busy = true)
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                repository.verifyText(key, state.text, state.signature.trim())
            }
            verify = when (result) {
                is Outcome.Ok -> verify.copy(busy = false, verification = result.value)
                is Outcome.Err -> {
                    onNotice(pgpErrorText(result.error))
                    verify.copy(busy = false)
                }
            }
        }
    }

    fun clearEncryptOutput() {
        encrypt = encrypt.copy(output = "")
    }

    fun clearDecryptResult() {
        decrypt = decrypt.copy(plaintext = "", signerInfo = null)
    }

    fun clearSignOutput() {
        sign = sign.copy(signature = "")
    }

    fun clearVerifyResult() {
        verify = verify.copy(verification = null)
    }

    private fun signerInfo(decryption: PgpDecryption): String? {
        val keyId = decryption.signerKeyId ?: return null
        val fingerprint = decryption.signerFingerprint
        return if (fingerprint != null) {
            "Signaturhinweis (ungeprüft): ${fingerprintShort(fingerprint)}"
        } else {
            "Signaturhinweis (ungeprüft): Schlüssel-ID $keyId"
        }
    }
}
