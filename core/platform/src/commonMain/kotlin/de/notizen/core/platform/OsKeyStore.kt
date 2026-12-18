package de.notizen.core.platform

import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome

/**
 * Stores a small secret in the operating system's credential store.
 *
 * Implementations must keep the secret out of the app-private database and
 * out of ordinary files. [loadSecret] returns `null` when no secret is stored.
 */
interface OsKeyStore {
    /** Whether this platform can store and retrieve secrets. */
    fun isAvailable(): Boolean

    fun storeSecret(alias: String, secret: CharArray): Outcome<Unit>

    fun loadSecret(alias: String): Outcome<CharArray?>

    fun deleteSecret(alias: String): Outcome<Unit>
}

/** Alias used for the optional, OS-protected vault password. */
const val VAULT_PASSWORD_ALIAS = "de.notizen.app/vault-password"
