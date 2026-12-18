package de.notizen.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.notizen.core.common.AppConstants
import de.notizen.core.model.AppError

enum class VaultAccessMode {
    SETUP,
    UNLOCK,
}

@Composable
fun VaultAccessScreen(
    mode: VaultAccessMode,
    busy: Boolean,
    error: AppError?,
    onSubmit: (password: String, confirmation: String, accepted: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isSetup = mode == VaultAccessMode.SETUP
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var accepted by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }

    val canSubmit = !busy && password.isNotEmpty() &&
        (!isSetup || (confirmation.isNotEmpty() && accepted))

    fun submit() {
        if (canSubmit) onSubmit(password, confirmation, accepted)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.primaryContainer.copy(alpha = 0.55f),
                        colors.background,
                    ),
                ),
            )
            .safeDrawingPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = colors.primary,
                modifier = Modifier.size(78.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "n",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onPrimary,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "notiZen",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
            )
            Text(
                text = if (isSetup) {
                    "Dein lokaler, verschlüsselter Vault."
                } else {
                    "Willkommen zurück."
                },
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = colors.surface.copy(alpha = 0.9f),
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (isSetup) "Vault einrichten" else "Vault entsperren",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isSetup) {
                            "Lege das App-Lock-Passwort fest. Es schützt Notizen und " +
                                "Schlüssel auf diesem Gerät."
                        } else {
                            "Gib dein App-Lock-Passwort ein, um den Vault zu öffnen."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        enabled = !busy,
                        singleLine = true,
                        label = { Text("App-Lock-Passwort") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (showPassword) {
                                        "Passwort verbergen"
                                    } else {
                                        "Passwort anzeigen"
                                    },
                                )
                            }
                        },
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            imeAction = if (isSetup) ImeAction.Next else ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (isSetup) {
                        OutlinedTextField(
                            value = confirmation,
                            onValueChange = { confirmation = it },
                            enabled = !busy,
                            singleLine = true,
                            label = { Text("Passwort wiederholen") },
                            leadingIcon = {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                            },
                            visualTransformation = if (showPassword) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !busy) { accepted = !accepted },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = accepted,
                                onCheckedChange = null,
                                enabled = !busy,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Mir ist bewusst, dass es keine Wiederherstellung " +
                                    "des Passworts gibt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        Text(
                            text = "Mindestens 8 Zeichen. Das Passwort verlässt dieses " +
                                "Gerät nicht und wird nicht gespeichert.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    error?.let { ErrorNotice(it) }

                    Button(
                        onClick = { submit() },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.onPrimary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (isSetup) "Vault wird angelegt…" else "Wird entsperrt…",
                            )
                        } else {
                            Text(
                                text = if (isSetup) "Vault anlegen" else "Entsperren",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }

                    if (!isSetup) {
                        Text(
                            text = "Kein Konto, keine Cloud, keine Passwort-Wiederherstellung.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AccessFeature(Icons.Outlined.Description, "Notizen")
                AccessFeature(Icons.Outlined.EnhancedEncryption, "AES-256-GCM")
                AccessFeature(Icons.Outlined.Lock, "Lokal")
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Version ${AppConstants.VERSION} · Vault, Notizen, OpenPGP, " +
                    "Dateien und Exporte sind aktiv.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AccessFeature(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ErrorNotice(error: AppError) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = accessErrorMessage(error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

private fun accessErrorMessage(error: AppError): String = when (error) {
    AppError.WrongPassword -> "Falsches Passwort. Bitte versuche es erneut."
    is AppError.PasswordTooShort ->
        "Das Passwort muss mindestens ${error.minimumLength} Zeichen lang sein."
    is AppError.InvalidParameter -> when (error.name) {
        "password" -> "Bitte gib dein Passwort ein."
        "passwordConfirmation" -> "Die beiden Passwörter stimmen nicht überein."
        "recoveryNotAcknowledged" ->
            "Bitte bestätige, dass das Passwort nicht wiederhergestellt werden kann."
        else -> "Ungültige Eingabe."
    }
    AppError.VaultAlreadyExists -> "Auf diesem Gerät existiert bereits ein Vault."
    AppError.VaultNotInitialized -> "Es wurde kein Vault gefunden."
    AppError.VaultLocked -> "Der Vault ist gesperrt."
    AppError.CryptoFailure -> "Der Vault konnte nicht kryptographisch geöffnet werden."
    AppError.InvalidVaultFormat -> "Die Vault-Datei hat ein unbekanntes Format."
    is AppError.Io -> "Speicherfehler: ${error.message}"
    else -> "Der Vorgang ist fehlgeschlagen."
}
