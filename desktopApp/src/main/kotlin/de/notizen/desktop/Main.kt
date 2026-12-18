package de.notizen.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import de.notizen.app.App
import de.notizen.core.archive.CommonsArchiveService
import de.notizen.core.crypto.FileVaultService
import de.notizen.core.crypto.pgp.BouncyCastlePgpEngine
import de.notizen.core.data.DatabaseContract
import de.notizen.core.data.NotesRepositoryFactory
import de.notizen.core.data.PgpKeyRepositoryFactory
import de.notizen.core.data.SettingsRepository
import de.notizen.core.data.createDesktopDatabase
import de.notizen.core.export.DefaultNoteExporter
import de.notizen.core.platform.appDataDirectory
import de.notizen.core.platform.createOsKeyStore
import java.util.UUID

fun main() {
    val dataDirectory = appDataDirectory()
    val vaultService = FileVaultService(dataDirectory.resolve("vault"))
    val databaseHandle = createDesktopDatabase(dataDirectory.resolve(DatabaseContract.FILE_NAME))
    val repositoryFactory = NotesRepositoryFactory(
        database = databaseHandle.database,
        clock = System::currentTimeMillis,
        newId = { UUID.randomUUID().toString() },
    )
    val keyRepositoryFactory = PgpKeyRepositoryFactory(
        database = databaseHandle.database,
        engine = BouncyCastlePgpEngine(),
        clock = System::currentTimeMillis,
    )
    val settingsRepository = SettingsRepository(databaseHandle.database)
    val documentAccess = DesktopDocumentAccess()
    val osKeyStore = createOsKeyStore(dataDirectory)

    try {
        application {
            Window(
                onCloseRequest = {
                    databaseHandle.close()
                    exitApplication()
                },
                title = "notiZen",
                state = rememberWindowState(width = 1200.dp, height = 820.dp),
            ) {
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
    } finally {
        databaseHandle.close()
    }
}
