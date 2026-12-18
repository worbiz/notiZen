package de.notizen.app

import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import de.notizen.core.platform.OsKeyStore

/** In-memory OS key store for UI and controller tests. */
class FakeOsKeyStore : OsKeyStore {
    private val secrets = linkedMapOf<String, CharArray>()

    override fun isAvailable(): Boolean = true

    override fun storeSecret(alias: String, secret: CharArray): Outcome<Unit> {
        secrets[alias] = secret.copyOf()
        return Outcome.Ok(Unit)
    }

    override fun loadSecret(alias: String): Outcome<CharArray?> =
        Outcome.Ok(secrets[alias]?.copyOf())

    override fun deleteSecret(alias: String): Outcome<Unit> {
        secrets.remove(alias)
        return Outcome.Ok(Unit)
    }
}
