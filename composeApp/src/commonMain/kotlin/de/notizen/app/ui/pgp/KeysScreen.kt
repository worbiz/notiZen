package de.notizen.app.ui.pgp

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.notizen.core.crypto.pgp.PgpAlgorithm
import de.notizen.core.model.KeyInfo
import de.notizen.core.model.TrustLevel

@Composable
fun KeysScreen(controller: KeysController) {
    var showGenerate by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var exportTarget by remember { mutableStateOf<ExportTarget?>(null) }

    fun startExport(key: KeyInfo, secret: Boolean) {
        val target = ExportTarget(key, secret, armor = null)
        exportTarget = target
        controller.exportArmor(key, secret) { armor ->
            exportTarget = target.copy(armor = armor)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Text(
            text = "Schlüssel",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Private Schlüssel bleiben passphrasegeschützt und werden zusätzlich " +
                "mit dem Vault-Schlüssel verschlüsselt.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { showGenerate = true },
                enabled = !controller.isGenerating,
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Schlüssel erzeugen")
            }
            OutlinedButton(
                onClick = { showImport = true },
                enabled = !controller.isImporting,
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Outlined.Upload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Importieren")
            }
        }
        Spacer(Modifier.height(20.dp))

        when {
            controller.isLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Schlüssel werden geladen…", style = MaterialTheme.typography.bodyMedium)
            }

            controller.keys.isEmpty() -> EmptyKeysCard()

            else -> {
                Text(
                    text = "${controller.keys.size} Schlüssel im Vault",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(10.dp))
                controller.keys.forEach { key ->
                    KeyCard(
                        key = key,
                        onTrustChange = controller::setTrust,
                        onExport = ::startExport,
                        onDelete = controller::requestDelete,
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        InfoCard(
            title = "Algorithmen",
            body = "RSA 2048 / 4096 / 8192 / 16384 Bit (Expertenmodus) · " +
                "ECDSA P-256 / P-384 / P-521 mit ECDH-Subkey. " +
                "ECDSA-Schlüssel erhalten immer einen Verschlüsselungs-Subkey.",
        )
        Spacer(Modifier.height(12.dp))
        InfoCard(
            title = "Lokal & ohne Cloud",
            body = "Schlüssel verlassen das Gerät nur über den ausdrücklichen Export. " +
                "Es gibt keine Schlüsselserver, keine Synchronisation und keine Telemetrie.",
        )
    }

    if (showGenerate) {
        GenerateKeyDialog(
            busy = controller.isGenerating,
            onDismiss = { showGenerate = false },
            onGenerate = { userId, algorithm, passphrase ->
                controller.generate(userId, algorithm, passphrase) { showGenerate = false }
            },
        )
    }

    if (showImport) {
        ImportKeyDialog(
            busy = controller.isImporting,
            onDismiss = { showImport = false },
            onImport = { armor ->
                controller.importKey(armor) { showImport = false }
            },
        )
    }

    exportTarget?.let { target ->
        ExportKeyDialog(
            target = target,
            onDismiss = { exportTarget = null },
        )
    }

    controller.pendingDelete?.let { key ->
        DeleteKeyDialog(
            key = key,
            onConfirm = controller::confirmDelete,
            onDismiss = controller::cancelDelete,
        )
    }
}

private data class ExportTarget(
    val key: KeyInfo,
    val secret: Boolean,
    val armor: String?,
)

@Composable
private fun KeyCard(
    key: KeyInfo,
    onTrustChange: (KeyInfo, TrustLevel) -> Unit,
    onExport: (KeyInfo, Boolean) -> Unit,
    onDelete: (KeyInfo) -> Unit,
) {
    var trustMenu by remember { mutableStateOf(false) }
    var exportMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.VpnKey,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = keyDisplayName(key),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = buildString {
                            append(key.parameter)
                            append(" · ")
                            append(if (key.isSecret) "privater Schlüssel" else "öffentlicher Schlüssel")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    TextButton(onClick = { trustMenu = true }) {
                        Text(trustLabel(key.trust))
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Vertrauen ändern")
                    }
                    DropdownMenu(expanded = trustMenu, onDismissRequest = { trustMenu = false }) {
                        TrustLevel.entries.forEach { trust ->
                            DropdownMenuItem(
                                text = { Text(trustLabel(trust)) },
                                onClick = {
                                    trustMenu = false
                                    onTrustChange(key, trust)
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SelectionContainer {
                Text(
                    text = fingerprintGrouped(key.fingerprint),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    OutlinedButton(
                        onClick = { exportMenu = true },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Exportieren")
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Öffentlichen Schlüssel exportieren") },
                            onClick = {
                                exportMenu = false
                                onExport(key, false)
                            },
                        )
                        if (key.isSecret) {
                            DropdownMenuItem(
                                text = { Text("Privaten Schlüssel exportieren") },
                                onClick = {
                                    exportMenu = false
                                    onExport(key, true)
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onDelete(key) }) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Schlüssel löschen",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyKeysCard() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.VpnKey,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Noch kein Schlüssel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Erzeuge ein OpenPGP-Schlüsselpaar oder importiere einen vorhandenen " +
                    "öffentlichen bzw. privaten Schlüssel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(18.dp)) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GenerateKeyDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (String, PgpAlgorithm, String) -> Unit,
) {
    var userId by remember { mutableStateOf("") }
    var algorithm by remember { mutableStateOf(PgpAlgorithm.RSA_4096) }
    var passphrase by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var acknowledged by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val expert = algorithm.expertOnly
    val canSubmit = !busy &&
        userId.isNotBlank() &&
        passphrase.length >= 8 &&
        passphrase == confirmation &&
        (!expert || acknowledged)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Schlüssel erzeugen") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = userId,
                    onValueChange = { userId = it },
                    label = { Text("Name und E-Mail") },
                    placeholder = { Text("Anna Beispiel <anna@example.org>") },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box {
                    OutlinedButton(
                        onClick = { menuOpen = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            text = algorithm.displayName,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Start,
                        )
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Algorithmus wählen")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        PgpAlgorithm.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.displayName) },
                                onClick = {
                                    algorithm = option
                                    menuOpen = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = { Text("Passphrase wiederholen") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (expert) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = acknowledged,
                            onCheckedChange = { acknowledged = it },
                            enabled = !busy,
                        )
                        Text(
                            text = "Expertenmodus: ${algorithm.displayName} kann mehrere Minuten " +
                                "(RSA 16384 ca. 5 Minuten) und mehrere Megabyte Speicher benötigen.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Text(
                    text = "Die Passphrase schützt den privaten Schlüssel. Es gibt keine " +
                        "Wiederherstellung, wenn Passphrase oder Schlüssel verloren gehen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(userId, algorithm, passphrase) },
                enabled = canSubmit,
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Wird erzeugt…")
                } else {
                    Text("Erzeugen")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Abbrechen")
            }
        },
    )
}

@Composable
private fun ImportKeyDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    var armor by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Schlüssel importieren") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = armor,
                    onValueChange = { armor = it },
                    label = { Text("OpenPGP-Schlüssel (Armor)") },
                    placeholder = { Text("-----BEGIN PGP PUBLIC KEY BLOCK-----") },
                    enabled = !busy,
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Öffentliche und private Schlüssel werden automatisch erkannt. " +
                        "Private Schlüssel werden mit dem Vault-Schlüssel verschlüsselt gespeichert.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(armor) },
                enabled = !busy && armor.isNotBlank(),
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Wird importiert…")
                } else {
                    Text("Importieren")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Abbrechen")
            }
        },
    )
}

@Composable
private fun ExportKeyDialog(
    target: ExportTarget,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(target) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (target.secret) "Privaten Schlüssel exportieren" else "Öffentlichen Schlüssel exportieren")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (target.armor == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Schlüssel wird vorbereitet…")
                    }
                } else {
                    OutlinedTextField(
                        value = target.armor,
                        onValueChange = {},
                        readOnly = true,
                        minLines = 6,
                        maxLines = 12,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp),
                    )
                    if (target.secret) {
                        Text(
                            text = "Der private Schlüssel ist weiterhin mit seiner Passphrase " +
                                "geschützt. Bewahre die Exportdatei sicher auf.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val armor = target.armor ?: return@Button
                    clipboard.setText(AnnotatedString(armor))
                    copied = true
                },
                enabled = target.armor != null,
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (copied) "Kopiert" else "Kopieren")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        },
    )
}

@Composable
private fun DeleteKeyDialog(
    key: KeyInfo,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schlüssel löschen?") },
        text = {
            Column {
                Text(
                    text = "Der Schlüssel „${keyDisplayName(key)}“ wird endgültig aus dem Vault entfernt.",
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = fingerprintGrouped(key.fingerprint),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (key.isSecret) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Ohne den privaten Schlüssel können verschlüsselte Nachrichten " +
                            "nicht mehr entschlüsselt werden. Exportiere ihn vorher, falls nötig.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text("Endgültig löschen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        },
    )
}
