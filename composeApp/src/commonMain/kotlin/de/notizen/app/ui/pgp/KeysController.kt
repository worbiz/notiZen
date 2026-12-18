package de.notizen.app.ui.pgp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.notizen.core.crypto.pgp.PgpAlgorithm
import de.notizen.core.crypto.pgp.PgpKeySpec
import de.notizen.core.data.PgpKeyRepository
import de.notizen.core.model.KeyInfo
import de.notizen.core.model.Outcome
import de.notizen.core.model.TrustLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Key list and key management around [PgpKeyRepository]. All engine work runs
 * on [Dispatchers.Default]; state updates return to the composition scope.
 */
class KeysController(
    private val repository: PgpKeyRepository,
    private val scope: CoroutineScope,
    private val onNotice: (String) -> Unit,
) {
    var keys by mutableStateOf<List<KeyInfo>>(emptyList())
        private set
    var isLoading by mutableStateOf(true)
        private set
    var isGenerating by mutableStateOf(false)
        private set
    var isImporting by mutableStateOf(false)
        private set
    var pendingDelete by mutableStateOf<KeyInfo?>(null)
        private set

    init {
        reload()
    }

    fun reload() {
        scope.launch {
            isLoading = true
            when (val result = withContext(Dispatchers.Default) { repository.list() }) {
                is Outcome.Ok -> keys = result.value
                is Outcome.Err -> onNotice(pgpErrorText(result.error))
            }
            isLoading = false
        }
    }

    fun generate(
        userId: String,
        algorithm: PgpAlgorithm,
        passphrase: String,
        onDone: () -> Unit = {},
    ) {
        if (isGenerating) return
        if (userId.isBlank()) {
            onNotice("Bitte einen Namen oder eine E-Mail-Adresse angeben.")
            return
        }
        isGenerating = true
        scope.launch {
            val chars = passphrase.toCharArray()
            val result = try {
                withContext(Dispatchers.Default) {
                    repository.generate(PgpKeySpec(userId.trim(), algorithm, chars))
                }
            } finally {
                chars.fill('\u0000')
            }
            isGenerating = false
            when (result) {
                is Outcome.Ok -> {
                    val key = result.value
                    onNotice("Schlüssel ${fingerprintShort(key.fingerprint)} erzeugt.")
                    reload()
                    onDone()
                }

                is Outcome.Err -> onNotice(pgpErrorText(result.error))
            }
        }
    }

    fun importKey(armor: String, onDone: () -> Unit = {}) {
        if (isImporting) return
        val trimmed = armor.trim()
        if (trimmed.isEmpty()) {
            onNotice("Bitte einen OpenPGP-Schlüssel einfügen.")
            return
        }
        isImporting = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                if (trimmed.contains("PRIVATE KEY")) {
                    repository.importSecret(trimmed)
                } else {
                    repository.importPublic(trimmed)
                }
            }
            isImporting = false
            when (result) {
                is Outcome.Ok -> {
                    val key = result.value
                    val kind = if (key.isSecret) "Privater Schlüssel" else "Öffentlicher Schlüssel"
                    onNotice("$kind ${fingerprintShort(key.fingerprint)} importiert.")
                    reload()
                    onDone()
                }

                is Outcome.Err -> onNotice(pgpErrorText(result.error))
            }
        }
    }

    fun exportArmor(key: KeyInfo, secret: Boolean, onReady: (String) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                if (secret) repository.secretArmor(key.fingerprint) else repository.publicArmor(key.fingerprint)
            }
            when (result) {
                is Outcome.Ok -> onReady(result.value)
                is Outcome.Err -> onNotice(pgpErrorText(result.error))
            }
        }
    }

    fun setTrust(key: KeyInfo, trust: TrustLevel) {
        if (key.trust == trust) return
        scope.launch {
            when (val result = withContext(Dispatchers.Default) { repository.setTrust(key.fingerprint, trust) }) {
                is Outcome.Ok -> {
                    keys = keys.map { if (it.fingerprint == key.fingerprint) it.copy(trust = trust) else it }
                }

                is Outcome.Err -> onNotice(pgpErrorText(result.error))
            }
        }
    }

    fun requestDelete(key: KeyInfo) {
        pendingDelete = key
    }

    fun cancelDelete() {
        pendingDelete = null
    }

    fun confirmDelete() {
        val target = pendingDelete ?: return
        pendingDelete = null
        scope.launch {
            when (val result = withContext(Dispatchers.Default) { repository.delete(target.fingerprint) }) {
                is Outcome.Ok -> {
                    keys = keys.filterNot { it.fingerprint == target.fingerprint }
                    onNotice("Schlüssel ${fingerprintShort(target.fingerprint)} gelöscht.")
                }

                is Outcome.Err -> onNotice(pgpErrorText(result.error))
            }
        }
    }

    fun secretKeys(): List<KeyInfo> = keys.filter { it.isSecret }
}
