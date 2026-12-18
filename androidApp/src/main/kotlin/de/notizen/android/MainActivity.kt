package de.notizen.android

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import de.notizen.app.App
import de.notizen.core.archive.CommonsArchiveService
import de.notizen.core.crypto.FileVaultService
import de.notizen.core.crypto.pgp.BouncyCastlePgpEngine
import de.notizen.core.data.DatabaseHandle
import de.notizen.core.data.NotesRepositoryFactory
import de.notizen.core.data.PgpKeyRepositoryFactory
import de.notizen.core.data.SettingsRepository
import de.notizen.core.data.createAndroidDatabase
import de.notizen.core.platform.createOsKeyStore
import de.notizen.core.export.DefaultNoteExporter
import de.notizen.core.platform.appDataDirectory
import java.util.UUID

class MainActivity : ComponentActivity() {
    private lateinit var databaseHandle: DatabaseHandle
    private lateinit var documentAccess: AndroidDocumentAccess

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val dataDirectory = appDataDirectory(applicationContext)
        val vaultService = FileVaultService(dataDirectory.resolve("vault"))
        databaseHandle = createAndroidDatabase(applicationContext)
        val repositoryFactory = NotesRepositoryFactory(
            database = databaseHandle.database,
            clock = System::currentTimeMillis,
            newId = { UUID.randomUUID().toString() },
        )
        val keyRepositoryFactory = PgpKeyRepositoryFactory(
            database = databaseHandle.database,
            engine = BouncyCastlePgpEngine(
                onFailure = { error ->
                    // Technical diagnostics only; never log passphrases or key material.
                    Log.w(
                        "notiZen.pgp",
                        "PGP-Vorgang fehlgeschlagen: ${error.javaClass.simpleName}: ${error.message}",
                    )
                },
            ),
            clock = System::currentTimeMillis,
        )
        val settingsRepository = SettingsRepository(databaseHandle.database)
        documentAccess = AndroidDocumentAccess(this)
        val osKeyStore = createOsKeyStore(applicationContext)

        setContent {
            App(
                vaultService = vaultService,
                repositoryFactory = repositoryFactory,
                keyRepositoryFactory = keyRepositoryFactory,
                settingsRepository = settingsRepository,
                archiveService = CommonsArchiveService(),
                noteExporter = DefaultNoteExporter(),
                documentAccess = documentAccess,
                osKeyStore = osKeyStore,
            )
        }
    }

    override fun onDestroy() {
        if (::documentAccess.isInitialized) documentAccess.cancelPending()
        if (::databaseHandle.isInitialized) {
            databaseHandle.close()
        }
        super.onDestroy()
    }
}
