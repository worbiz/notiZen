package de.notizen.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.notizen.app.session.VaultController
import de.notizen.core.common.AppConstants
import de.notizen.core.export.ExportFormat
import de.notizen.core.model.Outcome
import de.notizen.core.model.ThemeMode
import de.notizen.core.platform.platformDisplayName

@Composable
fun SettingsScreen(
    vaultController: VaultController,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLock: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        PreviewBanner()
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Einstellungen",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(16.dp))

        SectionCard(title = "Darstellung", icon = Icons.Outlined.Palette) {
            Text(
                text = "Design",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(mode.label()) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Die Auswahl wird lokal in der app-privaten Datenbank gespeichert. " +
                    "„System“ folgt automatisch dem Betriebssystem.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "App-Lock", icon = Icons.Outlined.Security) {
            val appLockEnabled = vaultController.appLockEnabled
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Vault-Entsperrung",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (appLockEnabled) {
                            "Der Vault wird beim Start und nach dem Sperren mit deinem " +
                                "Passwort entsperrt."
                        } else {
                            "Der Vault wird beim Start automatisch über den OS-Speicher " +
                                "entsperrt. Du kannst den App-Lock unten wieder einschalten."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(if (appLockEnabled) "Aktiv" else "Aus")
            }
            Spacer(Modifier.height(12.dp))
            if (appLockEnabled) {
                OutlinedButton(
                    onClick = onLock,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Jetzt sperren")
                }
            } else {
                Text(
                    text = "Manuelles Sperren ist bei deaktiviertem App-Lock nicht verfügbar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Es gibt keine Wiederherstellung des Passworts und keinen " +
                    "Cloud-Schlüssel.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "Daten & Datenschutz", icon = Icons.Outlined.Storage) {
            SettingRow(
                icon = Icons.Outlined.CheckCircle,
                title = "Kein Konto, keine Cloud",
                subtitle = "Alle Notizen und Schlüssel bleiben im app-privaten Vault.",
            )
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SettingRow(
                icon = Icons.Outlined.CheckCircle,
                title = "Keine Telemetrie",
                subtitle = "Keine Analyse-SDKs, keine Netzwerkberechtigung für Android.",
            )
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SettingRow(
                icon = Icons.Outlined.CheckCircle,
                title = "Kein Papierkorb",
                subtitle = "Löschen erfordert eine Bestätigung und ist endgültig.",
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "Vault-Passwort", icon = Icons.Outlined.Lock) {
            var showChangeDialog by remember { mutableStateOf(false) }
            var currentPassword by remember { mutableStateOf("") }
            var newPassword by remember { mutableStateOf("") }
            var confirmPassword by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf<String?>(null) }

            Text(
                text = "Ändert das Passwort des Vaults. Der Vault-Inhalt wird nicht neu " +
                    "verschlüsselt; nur die Schlüsselverpackung wird aktualisiert.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showChangeDialog = true },
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Passwort ändern")
            }
            message?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (it.startsWith("Passwort geändert")) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
            if (showChangeDialog) {
                AlertDialog(
                    onDismissRequest = {
                        showChangeDialog = false
                        currentPassword = ""
                        newPassword = ""
                        confirmPassword = ""
                    },
                    title = { Text("Vault-Passwort ändern") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = currentPassword,
                                onValueChange = { currentPassword = it },
                                label = { Text("Aktuelles Passwort") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                label = { Text("Neues Passwort") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = { Text("Neues Passwort wiederholen") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (newPassword != confirmPassword) {
                                    message = "Die neuen Passwörter stimmen nicht überein."
                                    return@TextButton
                                }
                                busy = true
                                vaultController.changeVaultPassword(currentPassword, newPassword) { result ->
                                    busy = false
                                    when (result) {
                                        is Outcome.Ok<*> -> {
                                            showChangeDialog = false
                                            currentPassword = ""
                                            newPassword = ""
                                            confirmPassword = ""
                                            message = "Passwort geändert."
                                        }
                                        is Outcome.Err -> {
                                            message = "Änderung fehlgeschlagen: ${result.error}"
                                        }
                                    }
                                }
                            },
                            enabled = !busy &&
                                currentPassword.isNotEmpty() &&
                                newPassword.isNotEmpty() &&
                                confirmPassword.isNotEmpty(),
                        ) {
                            Text("Ändern")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showChangeDialog = false
                            currentPassword = ""
                            newPassword = ""
                            confirmPassword = ""
                        }) {
                            Text("Abbrechen")
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "App-Lock", icon = Icons.Outlined.Lock) {
            var showDisableDialog by remember { mutableStateOf(false) }
            var password by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf<String?>(null) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (vaultController.appLockEnabled) {
                            "App-Lock aktiv"
                        } else {
                            "App-Lock deaktiviert"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (vaultController.appLockEnabled) {
                            "Passwort beim Start erforderlich"
                        } else {
                            "Automatische Entsperrung über OS-Speicher"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (vaultController.osKeyStoreAvailable) {
                    Switch(
                        checked = vaultController.appLockEnabled,
                        enabled = !busy,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                busy = true
                                vaultController.enableAppLock { result ->
                                    busy = false
                                    if (result is Outcome.Err) {
                                        message = "Aktivierung fehlgeschlagen: ${result.error}"
                                    } else {
                                        message = null
                                    }
                                }
                            } else {
                                showDisableDialog = true
                            }
                        },
                    )
                } else {
                    Text(
                        text = "OS-Speicher nicht verfügbar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            message?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (showDisableDialog) {
                AlertDialog(
                    onDismissRequest = {
                        showDisableDialog = false
                        password = ""
                    },
                    title = { Text("App-Lock deaktivieren") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Gib das aktuelle Vault-Passwort ein. Es wird geschützt im " +
                                    "OS-Speicher abgelegt, damit die App ohne Passwort startet.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Vault-Passwort") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                busy = true
                                vaultController.disableAppLock(password) { result ->
                                    busy = false
                                    when (result) {
                                        is Outcome.Ok<*> -> {
                                            showDisableDialog = false
                                            password = ""
                                            message = null
                                        }
                                        is Outcome.Err -> {
                                            message = "Deaktivierung fehlgeschlagen: ${result.error}"
                                        }
                                    }
                                }
                            },
                            enabled = !busy && password.isNotEmpty(),
                        ) {
                            Text("Deaktivieren")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showDisableDialog = false
                            password = ""
                        }) {
                            Text("Abbrechen")
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "Export", icon = Icons.Outlined.Description) {
            Text(
                text = "Notizen exportieren als:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = ExportFormat.entries.joinToString(" · ") { it.displayName },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionCard(title = "Über notiZen", icon = Icons.Outlined.Info) {
            SettingRow(
                icon = Icons.Outlined.Info,
                title = "Version ${AppConstants.VERSION}",
                subtitle = "Vault, Notizen, OpenPGP, Dateien und Exporte sind aktiv.",
            )
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SettingRow(
                icon = Icons.Outlined.Info,
                title = "Plattform",
                subtitle = platformDisplayName(),
            )
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text(
                text = "notiZen ist lokal-first. Es gibt kein Benutzerkonto, keine " +
                    "Synchronisation und keine Wiederherstellung des App-Lock-Passworts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(28.dp))
        Text(
            text = "Paket-ID: ${AppConstants.PACKAGE_ID}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PreviewBanner() {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Vault, Notizen, Krypto & Dateien aktiv",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "Alle Funktionen laufen lokal: Notizen, OpenPGP, Datei- und "
                        + "Ordner-Verschlüsselung, sichere Archive sowie Exporte nach "
                        + "TXT, PDF, DOCX, DOCM und ODT.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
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
        Column(Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusPill(label: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.LIGHT -> "Hell"
    ThemeMode.DARK -> "Dunkel"
}
