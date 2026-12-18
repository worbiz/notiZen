package de.notizen.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import de.notizen.app.platform.DocumentAccess
import de.notizen.core.platform.OsKeyStore
import de.notizen.app.session.VaultController
import de.notizen.app.session.VaultUiState
import de.notizen.app.theme.NotiZenTheme
import de.notizen.app.ui.MainShell
import de.notizen.app.ui.VaultAccessMode
import de.notizen.app.ui.VaultAccessScreen
import de.notizen.core.archive.ArchiveService
import de.notizen.core.crypto.VaultService
import de.notizen.core.data.NotesRepositoryFactory
import de.notizen.core.data.PgpKeyRepositoryFactory
import de.notizen.core.data.SettingsRepository
import de.notizen.core.export.NoteExporter

@Composable
fun App(
    vaultService: VaultService,
    repositoryFactory: NotesRepositoryFactory,
    keyRepositoryFactory: PgpKeyRepositoryFactory,
    settingsRepository: SettingsRepository,
    archiveService: ArchiveService,
    noteExporter: NoteExporter,
    documentAccess: DocumentAccess,
    osKeyStore: OsKeyStore,
) {
    val scope = rememberCoroutineScope()
    var themeMode by remember(settingsRepository) {
        mutableStateOf(settingsRepository.getTheme())
    }
    val controller = remember(vaultService, repositoryFactory, keyRepositoryFactory) {
        VaultController(
            vaultService = vaultService,
            repositoryFactory = repositoryFactory,
            keyRepositoryFactory = keyRepositoryFactory,
            settingsRepository = settingsRepository,
            osKeyStore = osKeyStore,
            scope = scope,
        )
    }
    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    NotiZenTheme(themeMode = themeMode) {
        when (val state = controller.state) {
            is VaultUiState.Setup -> VaultAccessScreen(
                mode = VaultAccessMode.SETUP,
                busy = state.busy,
                error = state.error,
                onSubmit = { password, confirmation, accepted ->
                    controller.createVault(password, confirmation, accepted)
                },
            )

            is VaultUiState.Locked -> VaultAccessScreen(
                mode = VaultAccessMode.UNLOCK,
                busy = state.busy,
                error = state.error,
                onSubmit = { password, _, _ ->
                    controller.unlock(password)
                },
            )

            is VaultUiState.Unlocked -> MainShell(
                vaultController = controller,
                repository = state.repository,
                keyRepository = state.keys,
                archiveService = archiveService,
                noteExporter = noteExporter,
                documentAccess = documentAccess,
                themeMode = themeMode,
                onThemeModeChange = { mode ->
                    themeMode = mode
                    settingsRepository.setTheme(mode)
                },
                onLock = controller::lock,
            )
        }
    }
}
