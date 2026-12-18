package de.notizen.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.notizen.app.platform.DocumentAccess
import de.notizen.app.ui.files.FilesController
import de.notizen.app.ui.files.FilesScreen
import de.notizen.app.session.VaultController
import de.notizen.app.ui.notes.NotesController
import de.notizen.app.ui.notes.NotesScreen
import de.notizen.app.ui.pgp.CryptoTextController
import de.notizen.app.ui.pgp.CryptoScreen
import de.notizen.app.ui.pgp.KeysController
import de.notizen.app.ui.pgp.KeysScreen
import de.notizen.core.archive.ArchiveService
import de.notizen.core.data.NotesRepository
import de.notizen.core.data.PgpKeyRepository
import de.notizen.core.export.NoteExporter
import de.notizen.core.model.ThemeMode
import kotlinx.coroutines.launch

enum class Destination(
    val label: String,
    val icon: ImageVector,
) {
    NOTES("Notizen", Icons.Outlined.Description),
    FILES("Dateien", Icons.Outlined.Folder),
    CRYPTO("Krypto", Icons.Outlined.Lock),
    KEYS("Schlüssel", Icons.Outlined.VpnKey),
    SETTINGS("Einstellungen", Icons.Outlined.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShell(
    vaultController: VaultController,
    repository: NotesRepository,
    keyRepository: PgpKeyRepository,
    archiveService: ArchiveService,
    noteExporter: NoteExporter,
    documentAccess: DocumentAccess,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLock: () -> Unit,
) {
    var destination by remember { mutableStateOf(Destination.NOTES) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun notify(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    val notesController = remember(repository, noteExporter, documentAccess) {
        NotesController(
            repository = repository,
            exporter = noteExporter,
            documents = documentAccess,
            scope = scope,
            onNotice = { message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
            },
        )
    }
    val keysController = remember(keyRepository) {
        KeysController(
            repository = keyRepository,
            scope = scope,
            onNotice = ::notify,
        )
    }
    val cryptoTextController = remember(keyRepository) {
        CryptoTextController(
            repository = keyRepository,
            scope = scope,
            onNotice = ::notify,
        )
    }
    val filesController = remember(keyRepository, archiveService, documentAccess) {
        FilesController(
            keys = keyRepository,
            archive = archiveService,
            documents = documentAccess,
            scope = scope,
            onNotice = ::notify,
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wideLayout = maxWidth >= 840.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "notiZen",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = destination.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { notesController.flushAndThen(onLock) }) {
                            Icon(Icons.Outlined.Lock, contentDescription = "Vault sperren")
                        }
                    },
                )
            },
            bottomBar = {
                if (!wideLayout) {
                    NavigationBar {
                        Destination.entries.forEach { item ->
                            NavigationBarItem(
                                selected = destination == item,
                                onClick = { destination = item },
                                icon = { Icon(item.icon, contentDescription = null) },
                                label = { Text(item.label) },
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (wideLayout) {
                    NavigationRail(Modifier.width(104.dp)) {
                        Destination.entries.forEach { item ->
                            NavigationRailItem(
                                selected = destination == item,
                                onClick = { destination = item },
                                icon = { Icon(item.icon, contentDescription = null) },
                                label = { Text(item.label) },
                            )
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when (destination) {
                        Destination.NOTES -> NotesScreen(controller = notesController)
                        Destination.FILES -> FilesScreen(
                            controller = filesController,
                            keys = keysController.keys,
                            keysLoading = keysController.isLoading,
                        )

                        Destination.CRYPTO -> CryptoScreen(
                            keys = keysController.keys,
                            keysLoading = keysController.isLoading,
                            controller = cryptoTextController,
                        )

                        Destination.KEYS -> KeysScreen(controller = keysController)
                        Destination.SETTINGS -> SettingsScreen(
                            vaultController = vaultController,
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            onLock = { notesController.flushAndThen(onLock) },
                        )
                    }
                }
            }
        }
    }
}
