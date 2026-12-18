package de.notizen.core.model

sealed interface Outcome<out T> {
    data class Ok<T>(val value: T) : Outcome<T>
    data class Err(val error: AppError) : Outcome<Nothing>
}

sealed interface AppError {
    data object VaultLocked : AppError
    data object VaultNotInitialized : AppError
    data object VaultAlreadyExists : AppError
    data object WrongPassword : AppError
    data class PasswordTooShort(val minimumLength: Int) : AppError
    data object SecureStorageUnavailable : AppError
    data object DatabaseCorrupt : AppError
    data class UnsupportedVaultVersion(val version: Int) : AppError
    data object InvalidVaultFormat : AppError
    data class InvalidParameter(val name: String) : AppError
    data object CryptoFailure : AppError
    data class KeyNotFound(val fingerprint: String) : AppError
    data class NoteNotFound(val id: String) : AppError
    data object NoMatchingSecretKey : AppError
    data object NoEncryptionSubkey : AppError
    data object WrongPassphrase : AppError
    data object IntegrityFailure : AppError
    data object NoRecipients : AppError
    data object NoSigningKey : AppError
    data class UnsupportedFormat(val name: String) : AppError
    data class Conflict(val currentRevision: Long) : AppError
    data object PayloadTooLarge : AppError
    data object ArchiveLimitExceeded : AppError
    data object ArchiveEncryptedUnsupported : AppError
    data object Cancelled : AppError
    data class Io(val message: String) : AppError
}
