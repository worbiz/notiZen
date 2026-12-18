package de.notizen.core.data

import de.notizen.core.crypto.EncryptedPayload
import de.notizen.core.crypto.VaultSession
import de.notizen.core.model.AppError
import de.notizen.core.model.Note
import de.notizen.core.model.NoteSummary
import de.notizen.core.model.Outcome
import de.notizen.core.model.SearchResult
import de.notizen.db.NotizenDatabase
import de.notizen.db.Notes

/**
 * Local repository for encrypted notes.
 *
 * Every write increases the revision and uses it as AES-GCM associated data.
 * Updates and deletes therefore only succeed if the caller still has the
 * current revision; stale writers receive [AppError.Conflict].
 */
interface NotesRepository {
    fun list(): Outcome<List<Note>>

    fun get(id: String): Outcome<Note>

    fun create(
        title: String,
        markdown: String,
        pinned: Boolean = false,
    ): Outcome<Note>

    fun update(
        note: Note,
        title: String = note.title,
        markdown: String = note.markdown,
        pinned: Boolean = note.pinned,
    ): Outcome<Note>

    fun delete(id: String, expectedRevision: Long): Outcome<Unit>

    fun search(query: String): Outcome<List<SearchResult>>
}

class EncryptedNotesRepository(
    private val database: NotizenDatabase,
    private val session: VaultSession,
    private val clock: () -> Long,
    private val newId: () -> String,
) : NotesRepository {
    override fun list(): Outcome<List<Note>> {
        val rows = try {
            database.notesQueries.selectAll().executeAsList()
        } catch (e: Exception) {
            return failure("Notizen konnten nicht gelesen werden", e)
        }

        val notes = ArrayList<Note>(rows.size)
        for (row in rows) {
            when (val result = decryptRow(row)) {
                is Outcome.Ok -> notes += result.value
                is Outcome.Err -> return Outcome.Err(result.error)
            }
        }
        return Outcome.Ok(sortNotes(notes))
    }

    override fun get(id: String): Outcome<Note> {
        val row = try {
            database.notesQueries.selectById(id).executeAsOneOrNull()
        } catch (e: Exception) {
            return failure("Notiz konnte nicht gelesen werden", e)
        }
        return if (row == null) {
            Outcome.Err(AppError.NoteNotFound(id))
        } else {
            decryptRow(row)
        }
    }

    override fun create(
        title: String,
        markdown: String,
        pinned: Boolean,
    ): Outcome<Note> {
        val now = clock()
        val id = try {
            newId()
        } catch (e: Exception) {
            return failure("Notiz-ID konnte nicht erzeugt werden", e)
        }
        if (id.isBlank()) return Outcome.Err(AppError.InvalidParameter("id"))

        val note = Note(
            id = id,
            title = title,
            markdown = markdown,
            pinned = pinned,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
            revision = 1,
        )
        val encrypted = when (val result = encrypt(note)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }
        return try {
            val inserted = database.notesQueries.insert(
                id = id,
                revision = 1,
                nonce = encrypted.nonce,
                ciphertext = encrypted.ciphertext,
            ).value
            if (inserted == 1L) {
                Outcome.Ok(note)
            } else {
                Outcome.Err(AppError.Io("Notiz konnte nicht gespeichert werden"))
            }
        } catch (e: Exception) {
            failure("Notiz konnte nicht gespeichert werden", e)
        }
    }

    override fun update(
        note: Note,
        title: String,
        markdown: String,
        pinned: Boolean,
    ): Outcome<Note> {
        if (note.revision == Long.MAX_VALUE) {
            return Outcome.Err(AppError.InvalidParameter("revision"))
        }
        val nextRevision = note.revision + 1
        val updated = note.copy(
            title = title,
            markdown = markdown,
            pinned = pinned,
            updatedAtEpochMillis = maxOf(clock(), note.updatedAtEpochMillis),
            revision = nextRevision,
        )
        val encrypted = when (val result = encrypt(updated)) {
            is Outcome.Ok -> result.value
            is Outcome.Err -> return result
        }

        return try {
            val changed = database.notesQueries.updateIfRevision(
                revision = nextRevision,
                nonce = encrypted.nonce,
                ciphertext = encrypted.ciphertext,
                id = note.id,
                revision_ = note.revision,
            ).value
            if (changed == 1L) {
                Outcome.Ok(updated)
            } else {
                conflict(note.id)
            }
        } catch (e: Exception) {
            failure("Notiz konnte nicht aktualisiert werden", e)
        }
    }

    override fun delete(id: String, expectedRevision: Long): Outcome<Unit> {
        return try {
            val deleted = database.notesQueries.deleteIfRevision(id, expectedRevision).value
            if (deleted == 1L) {
                Outcome.Ok(Unit)
            } else {
                conflict(id)
            }
        } catch (e: Exception) {
            failure("Notiz konnte nicht gelöscht werden", e)
        }
    }

    override fun search(query: String): Outcome<List<SearchResult>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Outcome.Ok(emptyList())

        return when (val all = list()) {
            is Outcome.Ok -> {
                val results = all.value
                    .filter {
                        it.title.contains(trimmed, ignoreCase = true) ||
                            it.markdown.contains(trimmed, ignoreCase = true)
                    }
                    .map { note ->
                        SearchResult(
                            note = NoteSummary(
                                id = note.id,
                                title = note.title,
                                pinned = note.pinned,
                                updatedAtEpochMillis = note.updatedAtEpochMillis,
                            ),
                            snippet = snippet(note.markdown, trimmed),
                        )
                    }
                Outcome.Ok(results)
            }
            is Outcome.Err -> Outcome.Err(all.error)
        }
    }

    private fun encrypt(note: Note): Outcome<EncryptedPayload> {
        val content = NoteContent(
            title = note.title,
            markdown = note.markdown,
            pinned = note.pinned,
            createdAtEpochMillis = note.createdAtEpochMillis,
            updatedAtEpochMillis = note.updatedAtEpochMillis,
        )
        val plaintext = try {
            NotePayloadCodec.encode(content)
        } catch (_: NotePayloadTooLargeException) {
            return Outcome.Err(AppError.PayloadTooLarge)
        } catch (_: Exception) {
            return Outcome.Err(AppError.InvalidParameter("note"))
        }

        return try {
            session.encryptNotePayload(note.id, note.revision, plaintext)
        } finally {
            plaintext.fill(0)
        }
    }

    private fun decryptRow(row: Notes): Outcome<Note> {
        val decrypted = session.decryptNotePayload(
            noteId = row.id,
            revision = row.revision,
            payload = EncryptedPayload(row.nonce, row.ciphertext),
        )
        return when (decrypted) {
            is Outcome.Err -> Outcome.Err(decrypted.error)
            is Outcome.Ok -> {
                val plaintext = decrypted.value
                try {
                    val content = NotePayloadCodec.decode(plaintext)
                    Outcome.Ok(
                        Note(
                            id = row.id,
                            title = content.title,
                            markdown = content.markdown,
                            pinned = content.pinned,
                            createdAtEpochMillis = content.createdAtEpochMillis,
                            updatedAtEpochMillis = content.updatedAtEpochMillis,
                            revision = row.revision,
                        ),
                    )
                } catch (_: NotePayloadFormatException) {
                    Outcome.Err(AppError.DatabaseCorrupt)
                } finally {
                    plaintext.fill(0)
                }
            }
        }
    }

    private fun conflict(id: String): Outcome<Nothing> {
        val current = try {
            database.notesQueries.selectById(id).executeAsOneOrNull()
        } catch (e: Exception) {
            return failure("Konflikt konnte nicht aufgelöst werden", e)
        }
        return if (current == null) {
            Outcome.Err(AppError.NoteNotFound(id))
        } else {
            Outcome.Err(AppError.Conflict(current.revision))
        }
    }

    private fun snippet(text: String, query: String): String {
        val match = text.indexOf(query, ignoreCase = true)
        if (match < 0) {
            return text.take(120).replace('\n', ' ').trim()
        }
        val start = (match - 40).coerceAtLeast(0)
        val end = (match + query.length + 60).coerceAtMost(text.length)
        return buildString {
            if (start > 0) append('…')
            append(text.substring(start, end).replace('\n', ' ').trim())
            if (end < text.length) append('…')
        }
    }

    private fun sortNotes(notes: List<Note>): List<Note> =
        notes.sortedWith(
            compareByDescending<Note> { it.pinned }
                .thenByDescending { it.updatedAtEpochMillis }
                .thenBy { it.title.lowercase() },
        )

    private fun failure(message: String, error: Exception): Outcome<Nothing> =
        Outcome.Err(AppError.Io("$message: ${error.message}"))
}
