package de.notizen.app.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.notizen.core.crypto.CryptoDefaults
import de.notizen.core.crypto.VaultService
import de.notizen.core.crypto.VaultSession
import de.notizen.core.data.NotesRepository
import de.notizen.core.data.NotesRepositoryFactory
import de.notizen.core.data.PgpKeyRepository
import de.notizen.core.data.PgpKeyRepositoryFactory
import de.notizen.core.data.SettingsRepository
import de.notizen.core.platform.OsKeyStore
import de.notizen.core.platform.VAULT_PASSWORD_ALIAS
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface VaultUiState {
    data class Setup(
        val busy: Boolean = false,
        val error: AppError? = null,
    ) : VaultUiState

    data class Locked(
        val busy: Boolean = false,
        val error: AppError? = null,
    ) : VaultUiState

    data class Unlocked(
        val repository: NotesRepository,
        val keys: PgpKeyRepository,
    ) : VaultUiState
}

/**
 * Owns the locked/unlocked lifecycle. PBKDF2 runs on a background dispatcher so
 * the Compose UI remains responsive while the vault is created or unlocked.
 */
class VaultController(
    private val vaultService: VaultService,
    private val repositoryFactory: NotesRepositoryFactory,
    private val keyRepositoryFactory: PgpKeyRepositoryFactory,
    private val settingsRepository: SettingsRepository,
    private val osKeyStore: OsKeyStore,
    private val scope: CoroutineScope,
) {
    var state by mutableStateOf(initialState())
        private set

    val appLockEnabled: Boolean
        get() = settingsRepository.getAppLockEnabled()

    val osKeyStoreAvailable: Boolean
        get() = osKeyStore.isAvailable()

    private var session: VaultSession? = null
    private var operationInFlight = false

    fun createVault(password: String, confirmation: String, accepted: Boolean) {
        val setup = state as? VaultUiState.Setup ?: return
        if (setup.busy || operationInFlight) return
        validateNewVault(password, confirmation, accepted)?.let { error ->
            state = VaultUiState.Setup(error = error)
            return
        }

        state = VaultUiState.Setup(busy = true)
        operationInFlight = true
        scope.launch {
            val chars = password.toCharArray()
            val result = try {
                withContext(Dispatchers.Default) { vaultService.create(chars) }
            } finally {
                chars.fill('\u0000')
                operationInFlight = false
            }
            when (result) {
                is Outcome.Ok -> open(result.value)
                is Outcome.Err -> state = VaultUiState.Setup(error = result.error)
            }
        }
    }

    fun unlock(password: String) {
        val locked = state as? VaultUiState.Locked ?: return
        if (locked.busy || operationInFlight) return
        if (password.isEmpty()) {
            state = VaultUiState.Locked(error = AppError.InvalidParameter("password"))
            return
        }

        state = VaultUiState.Locked(busy = true)
        operationInFlight = true
        scope.launch {
            val chars = password.toCharArray()
            val result = try {
                withContext(Dispatchers.Default) { vaultService.unlock(chars) }
            } finally {
                chars.fill('\u0000')
                operationInFlight = false
            }
            when (result) {
                is Outcome.Ok -> open(result.value)
                is Outcome.Err -> state = VaultUiState.Locked(error = result.error)
            }
        }
    }

    fun lock() {
        val current = session
        session = null
        current?.close()
        state = VaultUiState.Locked()
    }

    fun close() {
        lock()
    }

    fun changeVaultPassword(
        currentPassword: String,
        newPassword: String,
        onResult: (Outcome<Unit>) -> Unit,
    ) {
        if (currentPassword.isEmpty() || newPassword.isEmpty()) {
            onResult(Outcome.Err(AppError.InvalidParameter("password")))
            return
        }
        if (newPassword.length < CryptoDefaults.MIN_PASSWORD_LENGTH) {
            onResult(Outcome.Err(AppError.PasswordTooShort(CryptoDefaults.MIN_PASSWORD_LENGTH)))
            return
        }
        scope.launch {
            val currentChars = currentPassword.toCharArray()
            val newChars = newPassword.toCharArray()
            val result = try {
                withContext(Dispatchers.Default) {
                    vaultService.changePassword(currentChars, newChars)
                }
            } finally {
                currentChars.fill('\u0000')
            }
            when (result) {
                is Outcome.Ok -> {
                    if (!appLockEnabled && osKeyStore.isAvailable()) {
                        val storeResult = try {
                            withContext(Dispatchers.Default) {
                                osKeyStore.storeSecret(VAULT_PASSWORD_ALIAS, newChars)
                            }
                        } finally {
                            newChars.fill('\u0000')
                        }
                        when (storeResult) {
                            is Outcome.Ok -> onResult(Outcome.Ok(Unit))
                            is Outcome.Err -> {
                                osKeyStore.deleteSecret(VAULT_PASSWORD_ALIAS)
                                settingsRepository.setAppLockEnabled(true)
                                onResult(
                                    Outcome.Err(
                                        AppError.Io(
                                            "Passwort geändert, aber OS-Speicher fehlgeschlagen: ${storeResult.error}",
                                        ),
                                    ),
                                )
                            }
                        }
                    } else {
                        newChars.fill('\u0000')
                        onResult(Outcome.Ok(Unit))
                    }
                }

                is Outcome.Err -> {
                    newChars.fill('\u0000')
                    onResult(result)
                }
            }
        }
    }

    private fun autoUnlock() {
        scope.launch {
            when (val secret = osKeyStore.loadSecret(VAULT_PASSWORD_ALIAS)) {
                is Outcome.Ok -> {
                    val chars = secret.value
                    if (chars == null) {
                        state = VaultUiState.Locked(error = AppError.SecureStorageUnavailable)
                        return@launch
                    }
                    val result = try {
                        withContext(Dispatchers.Default) { vaultService.unlock(chars) }
                    } finally {
                        chars.fill('\u0000')
                    }
                    when (result) {
                        is Outcome.Ok -> open(result.value)
                        is Outcome.Err -> {
                            osKeyStore.deleteSecret(VAULT_PASSWORD_ALIAS)
                            settingsRepository.setAppLockEnabled(true)
                            state = VaultUiState.Locked(error = result.error)
                        }
                    }
                }

                is Outcome.Err -> state = VaultUiState.Locked(error = secret.error)
            }
        }
    }

    fun disableAppLock(password: String, onResult: (Outcome<Unit>) -> Unit) {
        if (password.isEmpty()) {
            onResult(Outcome.Err(AppError.InvalidParameter("password")))
            return
        }
        scope.launch {
            val chars = password.toCharArray()
            val verified = try {
                withContext(Dispatchers.Default) { vaultService.unlock(chars) }
            } finally {
                chars.fill('\u0000')
            }
            val result = when (verified) {
                is Outcome.Ok -> {
                    verified.value.close()
                    val secretChars = password.toCharArray()
                    val storeResult = try {
                        withContext(Dispatchers.Default) {
                            osKeyStore.storeSecret(VAULT_PASSWORD_ALIAS, secretChars)
                        }
                    } finally {
                        secretChars.fill('\u0000')
                    }
                    when (storeResult) {
                        is Outcome.Ok -> settingsRepository.setAppLockEnabled(false)
                        is Outcome.Err -> storeResult
                    }
                }

                is Outcome.Err -> Outcome.Err(verified.error)
            }
            onResult(result)
        }
    }

    fun enableAppLock(onResult: (Outcome<Unit>) -> Unit) {
        scope.launch {
            withContext(Dispatchers.Default) { osKeyStore.deleteSecret(VAULT_PASSWORD_ALIAS) }
            onResult(settingsRepository.setAppLockEnabled(true))
        }
    }

    private fun open(newSession: VaultSession) {
        session?.close()
        session = newSession
        state = VaultUiState.Unlocked(
            repository = repositoryFactory.create(newSession),
            keys = keyRepositoryFactory.create(newSession),
        )
    }

    private fun initialState(): VaultUiState =
        try {
            if (!vaultService.exists()) {
                VaultUiState.Setup()
            } else if (settingsRepository.getAppLockEnabled()) {
                VaultUiState.Locked()
            } else if (osKeyStore.isAvailable()) {
                autoUnlock()
                VaultUiState.Locked(busy = true)
            } else {
                VaultUiState.Locked(
                    error = AppError.SecureStorageUnavailable,
                )
            }
        } catch (e: Exception) {
            VaultUiState.Locked(
                error = AppError.Io("Vault-Status konnte nicht gelesen werden: ${e.message}"),
            )
        }

    private fun validateNewVault(
        password: String,
        confirmation: String,
        accepted: Boolean,
    ): AppError? = when {
        password.length < CryptoDefaults.MIN_PASSWORD_LENGTH ->
            AppError.PasswordTooShort(CryptoDefaults.MIN_PASSWORD_LENGTH)
        password != confirmation -> AppError.InvalidParameter("passwordConfirmation")
        !accepted -> AppError.InvalidParameter("recoveryNotAcknowledged")
        else -> null
    }
}
