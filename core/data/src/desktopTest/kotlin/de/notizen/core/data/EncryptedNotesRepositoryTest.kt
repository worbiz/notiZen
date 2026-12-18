package de.notizen.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.notizen.core.crypto.CryptoDefaults
import de.notizen.core.crypto.FileVaultService
import de.notizen.core.crypto.VaultCreateOptions
import de.notizen.core.crypto.VaultSession
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import de.notizen.db.NotizenDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions
import java.util.Comparator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

class EncryptedNotesRepositoryTest {
    @Test
    fun createListAndGetRoundTrip() {
        withHarness { harness ->
            val note = ok(harness.repository.create("Einkauf", "Milch und Brot\nZweite Zeile"))

            assertEquals(1L, note.revision)
            assertEquals("Einkauf", note.title)
            assertEquals(harness.now, note.createdAtEpochMillis)
            assertEquals(harness.now, note.updatedAtEpochMillis)

            assertEquals(listOf(note), ok(harness.repository.list()))
            assertEquals(note, ok(harness.repository.get(note.id)))
        }
    }

    @Test
    fun ciphertextAtRestDoesNotContainPlaintext() {
        withHarness { harness ->
            val note = ok(
                harness.repository.create(
                    "Titel",
                    "Streng geheimes Klartext-Merkmal",
                ),
            )

            val row = harness.database.notesQueries.selectById(note.id).executeAsOne()
            assertEquals(1L, row.revision)
            assertEquals(CryptoDefaults.GCM_NONCE_BYTES, row.nonce.size)
            assertFalse(
                row.ciphertext.decodeToString().contains("geheim"),
                "SQLite row must not contain note plaintext",
            )
            assertFalse(row.nonce.decodeToString().contains("geheim"))
        }
    }

    @Test
    fun pinnedNotesSortFirstAndUpdatesMoveNoteUp() {
        withHarness { harness ->
            harness.now = 1_000L
            val older = ok(harness.repository.create("B", "beta"))
            harness.now = 2_000L
            val newer = ok(harness.repository.create("A", "alpha"))
            harness.now = 500L
            val pinned = ok(harness.repository.create("C", "gamma", pinned = true))

            assertEquals(
                listOf(pinned.id, newer.id, older.id),
                ok(harness.repository.list()).map { it.id },
            )

            harness.now = 3_000L
            val refreshed = ok(harness.repository.update(older, markdown = "beta neu"))
            assertEquals(
                listOf(pinned.id, refreshed.id, newer.id),
                ok(harness.repository.list()).map { it.id },
            )
        }
    }

    @Test
    fun updateBumpsRevisionAndKeepsCreatedAt() {
        withHarness { harness ->
            val note = ok(harness.repository.create("Titel", "Version 1"))
            harness.now = note.updatedAtEpochMillis + 500

            val updated = ok(harness.repository.update(note, markdown = "Version 2"))

            assertEquals(2L, updated.revision)
            assertEquals(note.createdAtEpochMillis, updated.createdAtEpochMillis)
            assertEquals("Version 2", updated.markdown)
            assertEquals(harness.now, updated.updatedAtEpochMillis)
            assertEquals(updated, ok(harness.repository.get(note.id)))
        }
    }

    @Test
    fun staleUpdateIsRejectedWithCurrentRevision() {
        withHarness { harness ->
            val note = ok(harness.repository.create("Titel", "Version 1"))
            ok(harness.repository.update(note, markdown = "Version 2"))

            val stale = harness.repository.update(note, markdown = "Stale")

            assertEquals(AppError.Conflict(2L), error(stale))
            assertEquals("Version 2", ok(harness.repository.get(note.id)).markdown)
        }
    }

    @Test
    fun updateAfterDeleteReportsNoteNotFound() {
        withHarness { harness ->
            val note = ok(harness.repository.create("Titel", "Inhalt"))
            ok(harness.repository.delete(note.id, note.revision))

            assertEquals(
                AppError.NoteNotFound(note.id),
                error(harness.repository.update(note, markdown = "zu spät")),
            )
        }
    }

    @Test
    fun deleteRequiresCurrentRevision() {
        withHarness { harness ->
            val note = ok(harness.repository.create("Wegwerf", "Inhalt"))

            assertEquals(AppError.Conflict(1L), error(harness.repository.delete(note.id, 0L)))

            ok(harness.repository.delete(note.id, note.revision))

            assertTrue(ok(harness.repository.list()).isEmpty())
            assertEquals(AppError.NoteNotFound(note.id), error(harness.repository.get(note.id)))
            assertEquals(
                AppError.NoteNotFound(note.id),
                error(harness.repository.delete(note.id, note.revision)),
            )
        }
    }

    @Test
    fun searchMatchesTitleAndContent() {
        withHarness { harness ->
            val shopping = ok(harness.repository.create("Einkauf", "Milch, Brot und Käse"))
            val ideas = ok(harness.repository.create("Ideen", "Markdown preview with **Fettschrift**"))

            val contentHit = ok(harness.repository.search("milch"))
            assertEquals(1, contentHit.size)
            assertEquals(shopping.id, contentHit.single().note.id)
            assertTrue(contentHit.single().snippet.contains("Milch"))

            val titleHit = ok(harness.repository.search("ideen"))
            assertEquals(ideas.id, titleHit.single().note.id)

            assertTrue(ok(harness.repository.search("   ")).isEmpty())
            assertTrue(ok(harness.repository.search("gibt-es-nicht")).isEmpty())
        }
    }

    @Test
    fun oversizedNoteIsRejectedWithoutPersisting() {
        withHarness { harness ->
            val tooLarge = "a".repeat(CryptoDefaults.NOTE_MAX_BYTES)

            assertEquals(
                AppError.PayloadTooLarge,
                error(harness.repository.create("Zu groß", tooLarge)),
            )
            assertTrue(ok(harness.repository.list()).isEmpty())
        }
    }

    @Test
    fun operationsFailAfterSessionIsClosed() {
        withHarness { harness ->
            val note = ok(harness.repository.create("Titel", "Inhalt"))
            harness.session.close()

            assertEquals(AppError.VaultLocked, error(harness.repository.list()))
            assertEquals(AppError.VaultLocked, error(harness.repository.get(note.id)))
            assertEquals(
                AppError.VaultLocked,
                error(harness.repository.create("Neu", "Inhalt")),
            )
        }
    }

    @Test
    fun tamperedCiphertextIsRejected() {
        withHarness { harness ->
            val note = ok(harness.repository.create("Titel", "Inhalt"))
            val row = harness.database.notesQueries.selectById(note.id).executeAsOne()
            val tampered = row.ciphertext.copyOf()
            tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0x01).toByte()
            harness.database.notesQueries.updateIfRevision(
                revision = row.revision,
                nonce = row.nonce,
                ciphertext = tampered,
                id = note.id,
                revision_ = row.revision,
            )

            assertEquals(AppError.IntegrityFailure, error(harness.repository.get(note.id)))
            assertEquals(AppError.IntegrityFailure, error(harness.repository.list()))
        }
    }

    @Test
    fun notesSurviveDatabaseReopenAndVaultUnlock() {
        val directory = Files.createTempDirectory("notizen-data-e2e-")
        try {
            val databasePath = directory.resolve("data").resolve("notizen.db")
            val service = FileVaultService(directory.resolve("vault"))
            val password = TEST_PASSWORD.copyOf()

            var handle = createDesktopDatabase(databasePath)
            var session = ok(
                service.create(
                    password.copyOf(),
                    VaultCreateOptions(CryptoDefaults.PBKDF2_MIN_ITERATIONS),
                ),
            )
            var repository = EncryptedNotesRepository(
                database = handle.database,
                session = session,
                clock = { 5_000L },
                newId = { "note-persist" },
            )
            val note = ok(repository.create("Persistenz", "Überlebt Schließen und Neuöffnen"))
            session.close()
            handle.close()

            assertTrue(Files.exists(databasePath))
            if (Files.getFileAttributeView(databasePath, PosixFileAttributeView::class.java) != null) {
                assertEquals(
                    "rw-------",
                    PosixFilePermissions.toString(Files.getPosixFilePermissions(databasePath)),
                )
                assertEquals(
                    "rwx------",
                    PosixFilePermissions.toString(Files.getPosixFilePermissions(databasePath.parent)),
                )
            }

            handle = createDesktopDatabase(databasePath)
            session = ok(service.unlock(password.copyOf()))
            repository = EncryptedNotesRepository(
                database = handle.database,
                session = session,
                clock = { 6_000L },
                newId = { "other-id" },
            )
            assertEquals(note, ok(repository.get(note.id)))
            assertEquals(listOf(note), ok(repository.list()))
            session.close()
            handle.close()
        } finally {
            deleteRecursively(directory)
        }
    }

    private fun withHarness(block: (Harness) -> Unit) {
        val directory = Files.createTempDirectory("notizen-data-test-")
        val service = FileVaultService(directory.resolve("vault"))
        val session = ok(
            service.create(
                TEST_PASSWORD.copyOf(),
                VaultCreateOptions(CryptoDefaults.PBKDF2_MIN_ITERATIONS),
            ),
        )
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        NotizenDatabase.Schema.create(driver)
        Harness(directory, session, NotizenDatabase(driver), driver).use(block)
    }

    private class Harness(
        private val directory: Path,
        val session: VaultSession,
        val database: NotizenDatabase,
        private val driver: JdbcSqliteDriver,
    ) : AutoCloseable {
        var now: Long = 1_000L
        var nextId: Int = 1

        val repository = NotesRepositoryFactory(
            database = database,
            clock = { now },
            newId = { "note-${nextId++}" },
        ).create(session)

        override fun close() {
            session.close()
            driver.close()
            deleteRecursively(directory)
        }
    }
}

private val TEST_PASSWORD = "correct horse battery staple".toCharArray()

private fun deleteRecursively(directory: Path) {
    if (!Files.exists(directory)) return
    Files.walk(directory).use { paths ->
        paths.sorted(Comparator.reverseOrder<Path>())
            .forEach { Files.deleteIfExists(it) }
    }
}

private fun <T> ok(outcome: Outcome<T>): T = when (outcome) {
    is Outcome.Ok -> outcome.value
    is Outcome.Err -> fail("Expected Ok but got ${outcome.error}")
}

private fun error(outcome: Outcome<*>): AppError = when (outcome) {
    is Outcome.Err -> outcome.error
    is Outcome.Ok -> fail("Expected Err but got Ok")
}
