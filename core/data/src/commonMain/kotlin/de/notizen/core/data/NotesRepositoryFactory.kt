package de.notizen.core.data

import de.notizen.core.crypto.VaultSession
import de.notizen.db.NotizenDatabase

/**
 * Creates repositories for an unlocked vault session. The database handle stays
 * owned by the platform entry point; this factory only binds it to a session.
 */
class NotesRepositoryFactory(
    private val database: NotizenDatabase,
    private val clock: () -> Long,
    private val newId: () -> String,
) {
    fun create(session: VaultSession): NotesRepository =
        EncryptedNotesRepository(
            database = database,
            session = session,
            clock = clock,
            newId = newId,
        )
}
