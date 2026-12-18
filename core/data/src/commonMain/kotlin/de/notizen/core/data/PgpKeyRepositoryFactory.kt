package de.notizen.core.data

import de.notizen.core.crypto.VaultSession
import de.notizen.core.crypto.pgp.PgpEngine
import de.notizen.db.NotizenDatabase

/**
 * Creates the OpenPGP key repository for an unlocked vault session. The
 * engine and database handle are owned by the platform entry point.
 */
class PgpKeyRepositoryFactory(
    private val database: NotizenDatabase,
    private val engine: PgpEngine,
    private val clock: () -> Long,
) {
    fun create(session: VaultSession): PgpKeyRepository =
        PgpKeyRepository(
            database = database,
            session = session,
            engine = engine,
            clock = clock,
        )
}
