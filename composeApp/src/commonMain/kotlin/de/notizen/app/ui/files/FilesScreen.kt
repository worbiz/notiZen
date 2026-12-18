package de.notizen.app.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.notizen.core.archive.ArchiveEntryInfo
import de.notizen.core.model.KeyInfo

@Composable
fun FilesScreen(
    controller: FilesController,
    keys: List<KeyInfo>,
    keysLoading: Boolean,
) {
    var tab by remember { mutableStateOf(0) }
    val titles = listOf("Dateien", "Entschlüsseln", "Archiv")

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
            Text(
                text = "Dateien & Archive",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Verschlüsselung, Entschlüsselung und sicheres Entpacken " +
                    "laufen ausschließlich lokal.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 24.dp) {
            titles.forEachIndexed { index, title ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(title) },
                    modifier = Modifier.testTag("files-tab-$index"),
                )
            }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> EncryptFilesSection(controller, keys, keysLoading)
                1 -> DecryptFileSection(controller, keys, keysLoading)
                else -> ArchiveSection(controller)
            }
        }
    }
}

@Composable
private fun EncryptFilesSection(
    controller: FilesController,
    keys: List<KeyInfo>,
    keysLoading: Boolean,
) {
    var asArchive by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = controller::pickFiles,
                enabled = !controller.busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("pick-files-action"),
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Dateien wählen")
            }
            OutlinedButton(
                onClick = controller::pickFolder,
                enabled = !controller.busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("pick-folder-action"),
            ) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Ordner wählen")
            }
        }

        if (controller.pickedFiles.isNotEmpty()) {
            SelectionCard(controller)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = asArchive,
                    onCheckedChange = { asArchive = it },
                )
                Column {
                    Text("Als ZIP-Archiv verschlüsseln", fontWeight = FontWeight.Medium)
                    Text(
                        text = "Empfohlen für Ordner und mehrere Dateien. " +
                            "Der Dateiname bleibt erhalten.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = controller::clearSelection,
                enabled = !controller.busy,
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Auswahl leeren")
            }
        }

        RecipientSelector(
            keys = keys.filter { it.canEncrypt },
            keysLoading = keysLoading,
            selected = controller.recipients,
            onToggle = controller::toggleRecipient,
        )

        Button(
            onClick = { controller.encrypt(asArchive) },
            enabled = !controller.busy && controller.pickedFiles.isNotEmpty() &&
                controller.recipients.isNotEmpty(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("encrypt-files-action"),
        ) {
            if (controller.busy) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            } else {
                Icon(Icons.Outlined.Lock, contentDescription = null)
                Spacer(Modifier.width(8.dp))
            }
            Text("Verschlüsseln & speichern")
        }

        InfoText(
            "Dateien werden mit AES-256 und Integritätsschutz verschlüsselt. " +
                "Die Ausgabe erhält die Endung .pgp. Einzelne Dateien behalten ihren " +
                "Namen im OpenPGP-Datenpaket; Ordner und Mehrfachauswahlen werden zuerst " +
                "als ZIP gepackt. Limit: 64 MiB pro Datei, 256 MiB gesamt.",
        )
    }
}

@Composable
private fun SelectionCard(controller: FilesController) {
    val total = controller.pickedFiles.sumOf { it.bytes.size.toLong() }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = controller.pickedFolderName?.let { "Ordner: $it" }
                    ?: "${controller.pickedFiles.size} Datei(en)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${controller.pickedFiles.size} Dateien · ${formatBytes(total)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            controller.pickedFiles.take(8).forEach { file ->
                Text(
                    text = file.relativePath,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (controller.pickedFiles.size > 8) {
                Text(
                    text = "… und ${controller.pickedFiles.size - 8} weitere",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DecryptFileSection(
    controller: FilesController,
    keys: List<KeyInfo>,
    keysLoading: Boolean,
) {
    var passphrase by remember { mutableStateOf("") }
    var keyFingerprint by remember { mutableStateOf<String?>(null) }
    val secretKeys = keys.filter { it.isSecret }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Button(
            onClick = controller::pickEncryptedFile,
            enabled = !controller.busy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("pick-encrypted-action"),
        ) {
            Icon(Icons.Outlined.UploadFile, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Verschlüsselte Datei wählen")
        }

        controller.encryptedFile?.let { file ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.LockOpen, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatBytes(file.bytes.size.toLong()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = controller::clearEncryptedFile,
                        enabled = !controller.busy,
                    ) {
                        Text("Entfernen")
                    }
                }
            }
        }

        SingleKeySelector(
            tag = "decrypt-file-key",
            keys = secretKeys,
            keysLoading = keysLoading,
            selectedFingerprint = keyFingerprint,
            onSelect = { keyFingerprint = it },
        )
        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text("Passphrase des Schlüssels") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = {
                val fingerprint = keyFingerprint ?: return@Button
                val secret = passphrase
                passphrase = ""
                controller.decrypt(fingerprint, secret)
            },
            enabled = !controller.busy && controller.encryptedFile != null &&
                keyFingerprint != null && passphrase.isNotEmpty(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("decrypt-file-action"),
        ) {
            if (controller.busy) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            } else {
                Icon(Icons.Outlined.LockOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
            }
            Text("Entschlüsseln & speichern")
        }

        InfoText(
            "Der ursprüngliche Dateiname aus dem OpenPGP-Datenpaket wird " +
                "wiederhergestellt. Ist die Datei ein Archiv, kann sie anschließend im " +
                "Tab „Archiv“ sicher entpackt werden.",
        )
    }
}

@Composable
private fun ArchiveSection(controller: FilesController) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = controller::pickArchive,
                enabled = !controller.busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("pick-archive-action"),
            ) {
                Icon(Icons.Outlined.Archive, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Archiv wählen")
            }
            if (controller.archiveName != null) {
                OutlinedButton(
                    onClick = controller::clearArchive,
                    enabled = !controller.busy,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Schließen")
                }
            }
        }

        controller.archiveName?.let { name ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(name, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${controller.archiveFormat?.displayName ?: "?"} · " +
                            "${controller.archiveEntries.size} Einträge",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (controller.archiveName != null) {
            if (controller.archiveEntries.isEmpty()) {
                Text(
                    text = "Das Archiv enthält keine Einträge.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    LazyColumn(Modifier.fillMaxSize().padding(6.dp)) {
                        items(controller.archiveEntries) { entry ->
                            ArchiveEntryRow(entry)
                        }
                    }
                }
            }

            Button(
                onClick = controller::extractArchive,
                enabled = !controller.busy && controller.archiveEntries.isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("extract-archive-action"),
            ) {
                if (controller.busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Sicher entpacken")
            }

            if (controller.archiveSkipped > 0) {
                Text(
                    text = "${controller.archiveSkipped} unsichere oder nicht " +
                        "unterstützte Einträge wurden übersprungen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        } else {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.Archive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Kein Archiv ausgewählt",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Unterstützt: ZIP, 7z, TAR, TAR.GZ, TAR.BZ2, TAR.XZ, " +
                            "TAR.LZMA, TAR.7Z, GZ, BZ2, XZ und LZMA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }
        }

        InfoText(
            "Absolute Pfade, „..“-Segmente und symbolische Links werden abgewiesen. " +
                "Archive mit mehr als 10.000 Einträgen, 256 MiB Gesamtgröße oder 64 MiB " +
                "pro Eintrag werden nicht entpackt. Verschlüsselte Archive werden abgelehnt.",
        )
    }
}

@Composable
private fun ArchiveEntryRow(entry: ArchiveEntryInfo) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (entry.isDirectory) {
                Icons.Outlined.FolderOpen
            } else {
                Icons.Outlined.Description
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = entry.path,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        entry.uncompressedSizeBytes?.let {
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatBytes(it),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RecipientSelector(
    keys: List<KeyInfo>,
    keysLoading: Boolean,
    selected: Set<String>,
    onToggle: (String, Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Column {
        Text(
            text = "Empfänger",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Box {
            OutlinedButton(
                onClick = { open = true },
                enabled = keys.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("files-recipient-button"),
            ) {
                Text(
                    text = when {
                        keys.isEmpty() && keysLoading -> "Schlüssel werden geladen…"
                        keys.isEmpty() -> "Kein Verschlüsselungsschlüssel vorhanden"
                        selected.isEmpty() -> "Bitte Empfänger wählen"
                        else -> "${selected.size} Empfänger gewählt"
                    },
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                )
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Empfänger wählen")
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                modifier = Modifier.heightIn(max = 320.dp).widthIn(min = 300.dp),
            ) {
                keys.forEachIndexed { index, key ->
                    val checked = key.fingerprint in selected
                    DropdownMenuItem(
                        modifier = Modifier.testTag("files-recipient-option-$index"),
                        leadingIcon = {
                            Checkbox(checked = checked, onCheckedChange = null)
                        },
                        text = {
                            Column {
                                Text(
                                    text = keyDisplayName(key),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = fingerprintShort(key.fingerprint),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = {
                            open = false
                            onToggle(key.fingerprint, !checked)
                        },
                    )
                }
            }
        }
        if (selected.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            keys.filter { it.fingerprint in selected }.forEach { key ->
                Text(
                    text = "• ${keyDisplayName(key)}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SingleKeySelector(
    tag: String,
    keys: List<KeyInfo>,
    keysLoading: Boolean,
    selectedFingerprint: String?,
    onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val selected = keys.firstOrNull { it.fingerprint == selectedFingerprint }
    Column {
        Text(
            text = "Eigener privater Schlüssel",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Box {
            OutlinedButton(
                onClick = { open = true },
                enabled = keys.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("$tag-button"),
            ) {
                Text(
                    text = selected?.let(::keyDisplayName)
                        ?: if (keys.isEmpty()) {
                            if (keysLoading) "Schlüssel werden geladen…" else "Kein privater Schlüssel vorhanden"
                        } else {
                            "Bitte Schlüssel wählen"
                        },
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Schlüssel wählen")
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                modifier = Modifier.heightIn(max = 320.dp).widthIn(min = 280.dp),
            ) {
                keys.forEachIndexed { index, key ->
                    DropdownMenuItem(
                        modifier = Modifier.testTag("$tag-option-$index"),
                        text = {
                            Column {
                                Text(
                                    text = keyDisplayName(key),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = fingerprintShort(key.fingerprint),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = {
                            open = false
                            onSelect(key.fingerprint)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoText(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun keyDisplayName(key: KeyInfo): String =
    key.userIds.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Schlüssel ${key.keyId}"

private fun fingerprintShort(fingerprint: String): String =
    if (fingerprint.length <= 16) fingerprint else "…${fingerprint.takeLast(16)}"

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "${bytes / (1024L * 1024 * 1024)} GiB"
    bytes >= 1024L * 1024 -> "${bytes / (1024L * 1024)} MiB"
    bytes >= 1024L -> "${bytes / 1024L} KiB"
    else -> "$bytes B"
}
